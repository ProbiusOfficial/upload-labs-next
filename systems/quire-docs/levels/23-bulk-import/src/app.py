import os
import re
import shutil
import sqlite3
import uuid
import zipfile
from datetime import datetime
from pathlib import Path

from flask import Flask, g, jsonify, redirect, render_template, request, send_from_directory, url_for

BASE_DIR = Path(__file__).resolve().parent.parent
DATA_DIR = Path(os.environ.get("QUIRE_DATA_DIR", BASE_DIR / "data"))
UPLOAD_DIR = DATA_DIR / "uploads"
DB_PATH = DATA_DIR / "quire.db"
MAX_IMPORT_SIZE = 50 * 1024 * 1024

app = Flask(__name__)
app.json.ensure_ascii = False
app.config["TEMPLATES_AUTO_RELOAD"] = True
app.config["MAX_CONTENT_LENGTH"] = MAX_IMPORT_SIZE

SAFE_FILENAME = re.compile(r"^[A-Za-z0-9._ -]+$")


def get_db():
    if "db" not in g:
        DATA_DIR.mkdir(parents=True, exist_ok=True)
        g.db = sqlite3.connect(DB_PATH)
        g.db.row_factory = sqlite3.Row
    return g.db


def init_db():
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    UPLOAD_DIR.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(DB_PATH)
    db.executescript("""
        CREATE TABLE IF NOT EXISTS collections (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            description TEXT DEFAULT ''
        );
        CREATE TABLE IF NOT EXISTS documents (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            collection_id INTEGER NOT NULL,
            title TEXT NOT NULL,
            path TEXT NOT NULL,
            size INTEGER DEFAULT 0,
            source TEXT DEFAULT 'manual',
            created_at TEXT DEFAULT CURRENT_TIMESTAMP,
            FOREIGN KEY (collection_id) REFERENCES collections(id)
        );
    """)
    db.commit()
    cur = db.execute("SELECT COUNT(*) FROM collections")
    if cur.fetchone()[0] == 0:
        db.execute("INSERT INTO collections (name, description) VALUES (?, ?)", ("产品文档", "产品使用手册与发布说明"))
        db.execute("INSERT INTO collections (name, description) VALUES (?, ?)", ("研发笔记", "内部技术方案与会议纪要"))
        db.commit()
        seed_dir = DATA_DIR / "seed"
        seed_dir.mkdir(exist_ok=True)
        samples = [
            ("产品文档", "快速上手.md", "# 快速上手\n\n欢迎使用 Quire Docs。\n"),
            ("研发笔记", "架构决策记录.md", "# 架构决策记录\n\nADR-001：选择 SQLite 作为元数据存储。\n"),
        ]
        for coll_name, title, body in samples:
            cur = db.execute("SELECT id FROM collections WHERE name = ?", (coll_name,))
            cid = cur.fetchone()[0]
            fpath = seed_dir / title
            fpath.write_text(body, encoding="utf-8")
            db.execute(
                "INSERT INTO documents (collection_id, title, path, size, source) VALUES (?, ?, ?, ?, ?)",
                (cid, title, str(fpath.relative_to(DATA_DIR)), len(body), "seed"),
            )
        db.commit()
    db.close()


@app.before_request
def before_request():
    get_db()


@app.teardown_appcontext
def close_db(exc):
    db = g.pop("db", None)
    if db is not None:
        db.close()


@app.route("/")
def index():
    db = get_db()
    collections = db.execute("SELECT * FROM collections ORDER BY id").fetchall()
    docs = db.execute(
        "SELECT d.*, c.name AS collection_name FROM documents d JOIN collections c ON d.collection_id = c.id ORDER BY d.created_at DESC LIMIT 20"
    ).fetchall()
    return render_template("index.html", collections=collections, documents=docs)


@app.route("/collections")
def collections_page():
    db = get_db()
    collections = db.execute("SELECT * FROM collections ORDER BY id").fetchall()
    return render_template("collections.html", collections=collections)


@app.route("/import", methods=["GET"])
def import_page():
    db = get_db()
    collections = db.execute("SELECT * FROM collections ORDER BY id").fetchall()
    return render_template("import.html", collections=collections)


@app.route("/api/import", methods=["POST"])
def api_import():
    if "archive" not in request.files:
        return jsonify({"error": "请选择要导入的 ZIP 文件"}), 400
    f = request.files["archive"]
    collection_id = request.form.get("collection_id", type=int)
    if not f or f.filename == "":
        return jsonify({"error": "请选择要导入的 ZIP 文件"}), 400
    if not collection_id:
        return jsonify({"error": "请选择目标知识库"}), 400
    if not f.filename.lower().endswith(".zip"):
        return jsonify({"error": "仅支持 ZIP 格式的归档文件"}), 400

    db = get_db()
    coll = db.execute("SELECT * FROM collections WHERE id = ?", (collection_id,)).fetchone()
    if coll is None:
        return jsonify({"error": "目标知识库不存在"}), 404

    job_id = uuid.uuid4().hex[:12]
    tmp_dir = DATA_DIR / "import_tmp" / job_id
    tmp_dir.mkdir(parents=True, exist_ok=True)
    zip_path = tmp_dir / "upload.zip"
    f.save(zip_path)

    imported = []
    errors = []
    try:
        with zipfile.ZipFile(zip_path, "r") as zf:
            for info in zf.infolist():
                if info.is_dir():
                    continue
                name = info.filename
                if not name or name.startswith("/"):
                    errors.append({"name": name, "error": "文件名不合法"})
                    continue
                # 历史遗留实现：直接拼接路径，未过滤 ..
                dest = UPLOAD_DIR / name
                dest.parent.mkdir(parents=True, exist_ok=True)
                try:
                    with zf.open(info, "r") as src, open(dest, "wb") as out:
                        shutil.copyfileobj(src, out)
                    title = Path(name).name
                    rel = str(dest.relative_to(DATA_DIR))
                    db.execute(
                        "INSERT INTO documents (collection_id, title, path, size, source) VALUES (?, ?, ?, ?, ?)",
                        (collection_id, title, rel, info.file_size, "import"),
                    )
                    imported.append({"name": name, "size": info.file_size})
                except Exception as e:
                    errors.append({"name": name, "error": str(e)})
        db.commit()
    except zipfile.BadZipFile:
        return jsonify({"error": "文件损坏或不是有效的 ZIP 归档"}), 400
    finally:
        shutil.rmtree(tmp_dir, ignore_errors=True)

    return jsonify({"job_id": job_id, "imported": imported, "errors": errors})


@app.route("/documents/<int:doc_id>")
def document_page(doc_id):
    db = get_db()
    doc = db.execute(
        "SELECT d.*, c.name AS collection_name FROM documents d JOIN collections c ON d.collection_id = c.id WHERE d.id = ?",
        (doc_id,),
    ).fetchone()
    if doc is None:
        return render_template("404.html"), 404
    content = ""
    try:
        content = (DATA_DIR / doc["path"]).read_text(encoding="utf-8")
    except Exception:
        content = ""
    return render_template("document.html", doc=doc, content=content)


@app.route("/raw/<path:filename>")
def raw_file(filename):
    # 提供已导入文档的原始下载，仅允许 uploads 目录
    safe_root = UPLOAD_DIR.resolve()
    target = (safe_root / filename).resolve()
    if not str(target).startswith(str(safe_root)):
        return "Not found", 404
    if not target.exists() or not target.is_file():
        return "Not found", 404
    return send_from_directory(safe_root, filename)


@app.route("/healthz")
def healthz():
    return jsonify({"status": "ok"})


if __name__ == "__main__":
    init_db()
    app.run(host="0.0.0.0", port=8000)
