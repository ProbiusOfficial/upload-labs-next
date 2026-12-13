import os
import re
import shutil
import sqlite3
import tarfile
import uuid
from datetime import datetime
from pathlib import Path

from flask import Flask, g, jsonify, redirect, render_template, request, send_file, url_for

BASE_DIR = Path(__file__).resolve().parent.parent
DATA_DIR = Path(os.environ.get("QUIRE_DATA_DIR", BASE_DIR / "data"))
BACKUP_DIR = DATA_DIR / "backups"
RESTORE_DIR = DATA_DIR / "restore"
DB_PATH = DATA_DIR / "quire.db"
MAX_BACKUP_SIZE = 100 * 1024 * 1024

app = Flask(__name__)
app.json.ensure_ascii = False
app.config["MAX_CONTENT_LENGTH"] = MAX_BACKUP_SIZE


def get_db():
    if "db" not in g:
        DATA_DIR.mkdir(parents=True, exist_ok=True)
        g.db = sqlite3.connect(DB_PATH)
        g.db.row_factory = sqlite3.Row
    return g.db


def init_db():
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    BACKUP_DIR.mkdir(parents=True, exist_ok=True)
    RESTORE_DIR.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(DB_PATH)
    db.executescript("""
        CREATE TABLE IF NOT EXISTS documents (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            path TEXT NOT NULL,
            size INTEGER DEFAULT 0,
            created_at TEXT DEFAULT CURRENT_TIMESTAMP
        );
        CREATE TABLE IF NOT EXISTS backups (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            path TEXT NOT NULL,
            size INTEGER DEFAULT 0,
            status TEXT DEFAULT 'done',
            created_at TEXT DEFAULT CURRENT_TIMESTAMP
        );
    """)
    db.commit()
    cur = db.execute("SELECT COUNT(*) FROM documents")
    if cur.fetchone()[0] == 0:
        seed_dir = DATA_DIR / "seed"
        seed_dir.mkdir(exist_ok=True)
        samples = [
            ("发布说明.md", "# 发布说明\n\nQuire Docs v1.0 已发布。\n"),
            ("会议纪要.md", "# 会议纪要\n\n2026-12-08 产品周会记录。\n"),
        ]
        for title, body in samples:
            fpath = seed_dir / title
            fpath.write_text(body, encoding="utf-8")
            db.execute(
                "INSERT INTO documents (title, path, size) VALUES (?, ?, ?)",
                (title, str(fpath.relative_to(DATA_DIR)), len(body)),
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
    docs = db.execute("SELECT * FROM documents ORDER BY created_at DESC").fetchall()
    backups = db.execute("SELECT * FROM backups ORDER BY created_at DESC").fetchall()
    return render_template("index.html", documents=docs, backups=backups)


@app.route("/backup")
def backup_page():
    db = get_db()
    docs = db.execute("SELECT * FROM documents ORDER BY created_at DESC").fetchall()
    return render_template("backup.html", documents=docs)


@app.route("/api/backup", methods=["POST"])
def api_backup():
    db = get_db()
    docs = db.execute("SELECT * FROM documents").fetchall()
    if not docs:
        return jsonify({"error": "当前没有可备份的文档"}), 400
    backup_id = uuid.uuid4().hex[:8]
    name = f"backup-{datetime.now().strftime('%Y%m%d-%H%M%S')}-{backup_id}.tar"
    dest = BACKUP_DIR / name
    try:
        # 打包时跟随符号链接，写入链接目标的真实内容
        with tarfile.open(dest, "w", dereference=True) as tf:
            for d in docs:
                src = DATA_DIR / d["path"]
                if os.path.lexists(src):
                    try:
                        tf.add(src, arcname=d["path"], recursive=False)
                    except (OSError, FileNotFoundError):
                        continue
        size = dest.stat().st_size
        db.execute("INSERT INTO backups (name, path, size) VALUES (?, ?, ?)", (name, str(dest.relative_to(DATA_DIR)), size))
        db.commit()
        return jsonify({"name": name, "size": size})
    except Exception as e:
        return jsonify({"error": str(e)}), 500


@app.route("/api/restore", methods=["POST"])
def api_restore():
    if "backup" not in request.files:
        return jsonify({"error": "请选择备份文件"}), 400
    f = request.files["backup"]
    if not f or f.filename == "":
        return jsonify({"error": "请选择备份文件"}), 400
    if not f.filename.lower().endswith(".tar"):
        return jsonify({"error": "仅支持 .tar 格式的备份文件"}), 400

    job_id = uuid.uuid4().hex[:12]
    tmp_dir = RESTORE_DIR / job_id
    tmp_dir.mkdir(parents=True, exist_ok=True)
    tar_path = tmp_dir / "backup.tar"
    f.save(tar_path)

    restored = []
    errors = []
    try:
        with tarfile.open(tar_path, "r") as tf:
            for member in tf.getmembers():
                name = member.name
                # 历史遗留实现：未过滤 ..、绝对路径，且按归档原样保留符号链接
                dest = DATA_DIR / name
                dest.parent.mkdir(parents=True, exist_ok=True)
                try:
                    if member.issym() or member.islnk():
                        if os.path.lexists(dest):
                            os.unlink(dest)
                        os.symlink(member.linkname, dest)
                        restored.append({"name": name, "size": 0, "type": "link"})
                    elif member.isfile():
                        src = tf.extractfile(member)
                        if src is None:
                            errors.append({"name": name, "error": "无法读取成员"})
                            continue
                        with open(dest, "wb") as out:
                            shutil.copyfileobj(src, out)
                        restored.append({"name": name, "size": member.size, "type": "file"})
                    else:
                        continue
                except Exception as e:
                    errors.append({"name": name, "error": str(e)})
    except tarfile.TarError:
        return jsonify({"error": "文件损坏或不是有效的 tar 归档"}), 400
    finally:
        shutil.rmtree(tmp_dir, ignore_errors=True)

    db = get_db()
    for item in restored:
        db.execute(
            "INSERT INTO documents (title, path, size) VALUES (?, ?, ?)",
            (Path(item["name"]).name, item["name"], item["size"]),
        )
    db.commit()

    return jsonify({"job_id": job_id, "restored": restored, "errors": errors})


@app.route("/download/<int:backup_id>")
def download_backup(backup_id):
    db = get_db()
    b = db.execute("SELECT * FROM backups WHERE id = ?", (backup_id,)).fetchone()
    if b is None:
        return "Not found", 404
    path = DATA_DIR / b["path"]
    if not path.exists():
        return "Not found", 404
    return send_file(path, as_attachment=True, download_name=b["name"])


@app.route("/healthz")
def healthz():
    return jsonify({"status": "ok"})


if __name__ == "__main__":
    init_db()
    app.run(host="0.0.0.0", port=8000)
