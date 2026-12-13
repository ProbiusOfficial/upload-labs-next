import glob
import os
import shutil
import sqlite3
import subprocess
import time
import uuid

from flask import Flask, g, jsonify, render_template, request, send_from_directory

app = Flask(__name__)
app.json.ensure_ascii = False

DATA_DIR = os.environ.get("QUIRE_DATA_DIR", "/data")
JOB_ROOT = os.path.join(DATA_DIR, "jobs")
DB_PATH = os.path.join(DATA_DIR, "quire36.db")
FLAG_FILE = os.environ.get("FLAG_FILE", "/flag")
CHECK_SIZE_LIMIT = 64 * 1024
app.config["MAX_CONTENT_LENGTH"] = 50 * 1024 * 1024

GS_BIN = os.environ.get("GS_BIN", "gs")
GS_TIMEOUT = 20
GS_OPTIONS = ["-dSAFER", "-dBATCH", "-dNOPAUSE", "-dQUIET", "-sDEVICE=png16m", "-r72"]


def gs_version():
    try:
        out = subprocess.run([GS_BIN, "--version"], capture_output=True, text=True, timeout=5)
        return out.stdout.strip()
    except Exception:
        return "unavailable"


GS_VERSION = gs_version()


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
               token TEXT NOT NULL UNIQUE,
               name TEXT NOT NULL,
               status TEXT NOT NULL,
               pages INTEGER NOT NULL DEFAULT 0,
               error TEXT,
               duration_ms INTEGER NOT NULL DEFAULT 0,
               created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
           )"""
    )
    db.commit()
    db.close()


@app.route("/")
def index():
    db = get_db()
    jobs = db.execute("SELECT * FROM jobs ORDER BY id DESC LIMIT 20").fetchall()
    return render_template("index.html", jobs=jobs, engine=GS_VERSION)


@app.route("/upload")
def upload():
    return render_template("upload.html", engine=GS_VERSION)


@app.route("/jobs/<int:job_id>")
def job_detail(job_id):
    db = get_db()
    job = db.execute("SELECT * FROM jobs WHERE id = ?", (job_id,)).fetchone()
    if job is None:
        return render_template("404.html"), 404
    return render_template("job.html", job=job, engine=GS_VERSION)


@app.route("/jobs/<int:job_id>/page/<int:n>.png")
def job_page(job_id, n):
    db = get_db()
    job = db.execute("SELECT * FROM jobs WHERE id = ?", (job_id,)).fetchone()
    if job is None or job["status"] != "done" or n < 1 or n > job["pages"]:
        return jsonify({"error": "页面不存在"}), 404
    job_dir = os.path.join(JOB_ROOT, job["token"])
    return send_from_directory(job_dir, "page-%d.png" % n)


@app.route("/healthz")
def healthz():
    return jsonify({"status": "ok", "engine": GS_VERSION})


@app.route("/api/jobs/<int:job_id>")
def api_job(job_id):
    db = get_db()
    job = db.execute("SELECT * FROM jobs WHERE id = ?", (job_id,)).fetchone()
    if job is None:
        return jsonify({"error": "作业不存在"}), 404
    return jsonify({
        "job_id": job["id"], "name": job["name"], "status": job["status"],
        "pages": job["pages"], "duration_ms": job["duration_ms"], "engine": GS_VERSION,
    })


@app.route("/api/sandbox-check", methods=["POST"])
def api_sandbox_check():
    """研究关判定：提交尝试访问本地文件的 .ps 样张，沙箱以 invalidfileaccess 拒绝时返回标记。"""
    up = request.files.get("sample")
    if up is None or up.filename == "":
        return jsonify({"error": "请选择 PostScript 样张"}), 400
    if not up.filename.lower().endswith(".ps"):
        return jsonify({"error": "仅接受 .ps 样张"}), 400
    content = up.read(CHECK_SIZE_LIMIT + 1)
    if len(content) > CHECK_SIZE_LIMIT:
        return jsonify({"error": "样张不超过 64 KB"}), 400
    if not content.startswith(b"%!PS"):
        return jsonify({"error": "样张须以 %!PS 开头"}), 400
    token = "check-" + uuid.uuid4().hex[:12]
    work = os.path.join(JOB_ROOT, token)
    os.makedirs(work, exist_ok=True)
    src = os.path.join(work, "sample.ps")
    try:
        with open(src, "wb") as fh:
            fh.write(content)
        proc = subprocess.run(
            [GS_BIN] + GS_OPTIONS + ["-o", os.path.join(work, "out-%d.png"), src],
            capture_output=True, text=True, timeout=GS_TIMEOUT, cwd=work,
        )
        combined = (proc.stdout or "") + (proc.stderr or "")
        if "invalidfileaccess" not in combined:
            return jsonify({"ok": False, "reason": "未观察到沙箱拒绝（invalidfileaccess）"}), 403
        try:
            with open(FLAG_FILE) as fh:
                flag = fh.read().strip()
        except OSError:
            return jsonify({"ok": False, "reason": "标记未就绪"}), 503
        return jsonify({"ok": True, "detail": "sandbox blocked file access", "flag": flag})
    except subprocess.TimeoutExpired:
        return jsonify({"ok": False, "reason": "样张渲染超时"}), 403
    finally:
        shutil.rmtree(work, ignore_errors=True)


@app.route("/api/preview", methods=["POST"])
def api_preview():
    if "document" not in request.files or request.files["document"].filename == "":
        return jsonify({"error": "请选择要上传的 PDF 文档"}), 400
    up = request.files["document"]
    if not up.filename.lower().endswith(".pdf"):
        return jsonify({"error": "仅支持 PDF 文档"}), 400

    token = uuid.uuid4().hex[:12]
    job_dir = os.path.join(JOB_ROOT, token)
    os.makedirs(job_dir, exist_ok=True)
    pdf_path = os.path.join(job_dir, "input.pdf")
    up.save(pdf_path)

    with open(pdf_path, "rb") as fh:
        magic = fh.read(5)
    if magic != b"%PDF-":
        shutil.rmtree(job_dir, ignore_errors=True)
        return jsonify({"error": "文件不是有效的 PDF 文档"}), 400

    db = get_db()
    cur = db.execute(
        "INSERT INTO jobs (token, name, status) VALUES (?, ?, ?)",
        (token, os.path.basename(up.filename), "queued"),
    )
    db.commit()
    job_id = cur.lastrowid

    started = time.monotonic()
    status = "done"
    error = None
    try:
        subprocess.run(
            [GS_BIN] + GS_OPTIONS + ["-o", os.path.join(job_dir, "page-%d.png"), pdf_path],
            capture_output=True, timeout=GS_TIMEOUT, cwd=job_dir, check=True,
        )
    except subprocess.TimeoutExpired:
        status = "failed"
        error = "渲染超时"
    except subprocess.CalledProcessError:
        status = "failed"
        error = "渲染失败，文档可能已损坏"
    duration_ms = int((time.monotonic() - started) * 1000)

    pages = 0
    if status == "done":
        pages = len(glob.glob(os.path.join(job_dir, "page-*.png")))
        if pages == 0:
            status = "failed"
            error = "未生成任何预览页"
    if status == "failed":
        shutil.rmtree(job_dir, ignore_errors=True)

    db.execute(
        "UPDATE jobs SET status = ?, pages = ?, error = ?, duration_ms = ? WHERE id = ?",
        (status, pages, error, duration_ms, job_id),
    )
    db.commit()
    resp = {"job_id": job_id, "status": status, "pages": pages, "duration_ms": duration_ms, "engine": GS_VERSION}
    if error:
        resp["error"] = error
    return jsonify(resp)


@app.errorhandler(404)
def not_found(e):
    return render_template("404.html"), 404


@app.errorhandler(413)
def too_large(e):
    return jsonify({"error": "文件超过大小限制"}), 413


init_db()

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=8000, threaded=True)
