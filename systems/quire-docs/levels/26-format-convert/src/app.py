import json
import os
import shutil
import sqlite3
import uuid
import zipfile

import patoolib
from flask import Flask, g, jsonify, render_template, request

app = Flask(__name__)
app.json.ensure_ascii = False

DATA_DIR = os.environ.get("QUIRE_DATA_DIR", "/data")
JOB_ROOT = os.path.join(DATA_DIR, "jobs")
DB_PATH = os.path.join(DATA_DIR, "quire26.db")
MAX_CONTENT = 50 * 1024 * 1024
app.config["MAX_CONTENT_LENGTH"] = MAX_CONTENT


def get_db():
    if "db" not in g:
        g.db = sqlite3.connect(DB_PATH)
        g.db.row_factory = sqlite3.Row
    return g.db


@app.teardown_appcontext
def close_db(exc):
    db = g.pop("db", None)
    if db is not None:
        db.close()


def init_db():
    os.makedirs(JOB_ROOT, exist_ok=True)
    db = sqlite3.connect(DB_PATH)
    db.execute(
        """CREATE TABLE IF NOT EXISTS jobs (
               id INTEGER PRIMARY KEY AUTOINCREMENT,
               name TEXT NOT NULL,
               integrity TEXT NOT NULL,
               engine TEXT NOT NULL,
               status TEXT NOT NULL,
               files_json TEXT NOT NULL DEFAULT '{}',
               error TEXT,
               created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
           )"""
    )
    db.commit()
    db.close()


@app.route("/")
def index():
    db = get_db()
    jobs = db.execute("SELECT * FROM jobs ORDER BY id DESC LIMIT 20").fetchall()
    return render_template("index.html", jobs=jobs)


@app.route("/convert")
def convert():
    return render_template("convert.html")


@app.route("/jobs/<int:job_id>")
def job_detail(job_id):
    db = get_db()
    job = db.execute("SELECT * FROM jobs WHERE id = ?", (job_id,)).fetchone()
    if job is None:
        return render_template("404.html"), 404
    files = json.loads(job["files_json"] or "{}")
    return render_template("job.html", job=job, files=files)


@app.route("/healthz")
def healthz():
    return jsonify({"status": "ok"})


def read_files(root):
    """读取解包目录中每个文件的内容，返回 {相对路径: 内容}。"""
    out = {}
    for dirpath, _dirs, files in os.walk(root):
        for name in sorted(files):
            full = os.path.join(dirpath, name)
            rel = os.path.relpath(full, root)
            try:
                with open(full, "rb") as fh:
                    data = fh.read(65536)
                out[rel] = data.decode("utf-8", errors="replace")
            except OSError as e:
                out[rel] = "(读取失败: %s)" % e.strerror
    return out


@app.route("/api/extract", methods=["POST"])
def api_extract():
    if "archive" not in request.files or request.files["archive"].filename == "":
        return jsonify({"error": "请选择要上传的转换包"}), 400
    up = request.files["archive"]
    fname = os.path.basename(up.filename)

    job_token = uuid.uuid4().hex[:12]
    job_dir = os.path.join(JOB_ROOT, job_token)
    unpack_dir = os.path.join(job_dir, "out")
    os.makedirs(unpack_dir, exist_ok=True)
    archive_path = os.path.join(job_dir, fname)
    up.save(archive_path)

    # 完整性校验：只接受能通过 ZIP 校验的包
    if not zipfile.is_zipfile(archive_path):
        shutil.rmtree(job_dir, ignore_errors=True)
        return jsonify({"error": "转换包未通过完整性校验，仅支持 ZIP 格式"}), 415

    # 转换引擎按包名识别实际格式
    engine_fmt, _comp = patoolib.get_archive_format(archive_path)

    try:
        if engine_fmt == "zip":
            # 原生解包：zipfile 模块不还原符号链接等特殊条目
            with zipfile.ZipFile(archive_path) as zf:
                zf.extractall(unpack_dir)
        else:
            patoolib.extract_archive(archive_path, outdir=unpack_dir, verbosity=-1, interactive=False)
    except Exception:
        shutil.rmtree(job_dir, ignore_errors=True)
        return jsonify({"error": "转换包解包失败，文件可能已损坏"}), 400

    files = read_files(unpack_dir)
    db = get_db()
    cur = db.execute(
        "INSERT INTO jobs (name, integrity, engine, status, files_json) VALUES (?, ?, ?, ?, ?)",
        (fname, "zip", engine_fmt or "unknown", "done", json.dumps(files, ensure_ascii=False)),
    )
    db.commit()
    return jsonify({
        "job_id": cur.lastrowid,
        "detection": {"integrity_check": "zip", "engine_format": engine_fmt or "unknown"},
        "files": sorted(files.keys()),
    })


@app.route("/api/jobs/<int:job_id>/files")
def api_job_files(job_id):
    db = get_db()
    job = db.execute("SELECT * FROM jobs WHERE id = ?", (job_id,)).fetchone()
    if job is None:
        return jsonify({"error": "作业不存在"}), 404
    return jsonify({
        "job_id": job["id"],
        "detection": {"integrity_check": job["integrity"], "engine_format": job["engine"]},
        "files": json.loads(job["files_json"] or "{}"),
    })


@app.errorhandler(404)
def not_found(e):
    return render_template("404.html"), 404


@app.errorhandler(413)
def too_large(e):
    return jsonify({"error": "文件超过大小限制"}), 413


init_db()

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=8000)
