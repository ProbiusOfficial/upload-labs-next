import os
import shutil
import sqlite3
import tarfile
import time
import uuid

from flask import Flask, g, jsonify, render_template, request, send_from_directory

app = Flask(__name__)
app.json.ensure_ascii = False

DATA_DIR = os.environ.get("QUIRE_DATA_DIR", "/data")
EXTRACT_ROOT = "/extract"  # 隔离作业区；compose 挂 96 MB tmpfs，应用内另有软配额兜底
EXTRACT_QUOTA = 96 * 1024 * 1024
PACK_DIR = os.path.join(DATA_DIR, "packs")
DB_PATH = os.path.join(DATA_DIR, "quire29.db")
UPLOAD_GATE = 10 * 1024 * 1024       # 上传门：只看压缩包大小 10 MB
EXTRACT_DEADLINE = 20                # 单作业解包时限（秒）
CHECK_MIN_WRITTEN = 64 * 1024 * 1024 # 判定：解包写入量至少 64 MB
CHECK_MIN_RATIO = 100                # 判定：展开/压缩比至少 100 倍
FLAG_FILE = os.environ.get("FLAG_FILE", "/flag")
app.config["MAX_CONTENT_LENGTH"] = 50 * 1024 * 1024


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
    os.makedirs(PACK_DIR, exist_ok=True)
    os.makedirs(EXTRACT_ROOT, exist_ok=True)
    db = sqlite3.connect(DB_PATH)
    db.execute(
        """CREATE TABLE IF NOT EXISTS jobs (
               id INTEGER PRIMARY KEY AUTOINCREMENT,
               name TEXT NOT NULL,
               compressed_size INTEGER NOT NULL,
               declared_size INTEGER NOT NULL DEFAULT 0,
               written_size INTEGER NOT NULL DEFAULT 0,
               file_count INTEGER NOT NULL DEFAULT 0,
               status TEXT NOT NULL,
               error TEXT,
               duration_ms INTEGER NOT NULL DEFAULT 0,
               pack_name TEXT,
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


@app.route("/pack")
def pack():
    return render_template("pack.html")


@app.route("/healthz")
def healthz():
    return jsonify({"status": "ok"})


@app.route("/api/quota")
def api_quota():
    st = os.statvfs(EXTRACT_ROOT)
    db = get_db()
    row = db.execute(
        "SELECT COUNT(*) AS n, COALESCE(SUM(compressed_size),0) AS c, COALESCE(SUM(written_size),0) AS w FROM jobs"
    ).fetchone()
    return jsonify({
        "workspace_total": st.f_blocks * st.f_frsize,
        "workspace_free": st.f_bavail * st.f_frsize,
        "upload_gate": UPLOAD_GATE,
        "job_count": row["n"],
        "total_compressed": row["c"],
        "total_extracted": row["w"],
    })


@app.route("/api/check")
def api_check():
    """本关判定：出现过作业区资源耗尽（写入量/压缩比同时越线）即发放标记。"""
    db = get_db()
    row = db.execute(
        "SELECT id, compressed_size, written_size FROM jobs"
        " WHERE status = 'failed' AND compressed_size > 0 AND written_size >= ?"
        " AND written_size * 1.0 / compressed_size >= ?"
        " ORDER BY id DESC LIMIT 1",
        (CHECK_MIN_WRITTEN, CHECK_MIN_RATIO),
    ).fetchone()
    if row is None:
        return jsonify({"ok": False, "reason": "尚未观察到作业区资源耗尽事件"}), 403
    try:
        with open(FLAG_FILE) as fh:
            flag = fh.read().strip()
    except OSError:
        return jsonify({"ok": False, "reason": "标记未就绪"}), 503
    return jsonify({"ok": True, "job_id": row["id"], "flag": flag})


class QuotaExceeded(Exception):
    pass


def safe_member_path(root, name):
    norm = os.path.normpath(name)
    if norm.startswith("..") or os.path.isabs(norm):
        return None
    return os.path.join(root, norm)


@app.route("/api/pack", methods=["POST"])
def api_pack():
    if "archive" not in request.files or request.files["archive"].filename == "":
        return jsonify({"error": "请选择要上传的素材包"}), 400
    up = request.files["archive"]
    if not (up.filename.endswith(".tar.gz") or up.filename.endswith(".tgz")):
        return jsonify({"error": "仅支持 .tar.gz 素材包"}), 400

    token = uuid.uuid4().hex[:12]
    job_dir = os.path.join(EXTRACT_ROOT, token)
    os.makedirs(job_dir, exist_ok=True)
    archive_path = os.path.join(job_dir, "upload.tar.gz")
    up.save(archive_path)
    compressed_size = os.path.getsize(archive_path)
    # 配额门：按上传的压缩包大小放行（脆弱点：未估计展开体积）
    if compressed_size > UPLOAD_GATE:
        shutil.rmtree(job_dir, ignore_errors=True)
        return jsonify({"error": "素材包超过 10 MB 上传上限"}), 400

    started = time.monotonic()
    declared = 0
    written = 0
    count = 0
    status = "done"
    error = None
    deadline = started + EXTRACT_DEADLINE
    try:
        with tarfile.open(archive_path, "r:gz") as tf:
            for member in tf:
                if time.monotonic() > deadline:
                    raise QuotaExceeded("解包超时")
                dest = safe_member_path(job_dir, member.name)
                if dest is None:
                    continue
                if member.isdir():
                    os.makedirs(dest, exist_ok=True)
                    continue
                if not member.isfile():
                    continue
                declared += member.size
                os.makedirs(os.path.dirname(dest), exist_ok=True)
                src = tf.extractfile(member)
                if src is None:
                    continue
                with open(dest, "wb") as out:
                    while True:
                        chunk = src.read(65536)
                        if not chunk:
                            break
                        out.write(chunk)
                        written += len(chunk)
                        if written >= EXTRACT_QUOTA:
                            raise QuotaExceeded("作业区配额超限或归档损坏")
                        if time.monotonic() > deadline:
                            raise QuotaExceeded("解包超时")
                count += 1
    except QuotaExceeded as e:
        status = "failed"
        error = str(e)
    except (OSError, tarfile.TarError):
        status = "failed"
        error = "作业区配额超限或归档损坏"

    duration_ms = int((time.monotonic() - started) * 1000)

    pack_name = None
    if status == "done":
        os.makedirs(PACK_DIR, exist_ok=True)
        pack_name = "pack-" + token + ".tar.gz"
        with tarfile.open(os.path.join(PACK_DIR, pack_name), "w:gz") as tf:
            for dirpath, _dirs, files in os.walk(job_dir):
                for fn in files:
                    if fn == "upload.tar.gz":
                        continue
                    full = os.path.join(dirpath, fn)
                    tf.add(full, arcname=os.path.relpath(full, job_dir))
    shutil.rmtree(job_dir, ignore_errors=True)

    db = get_db()
    cur = db.execute(
        "INSERT INTO jobs (name, compressed_size, declared_size, written_size, file_count, status, error, duration_ms, pack_name)"
        " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        (up.filename, compressed_size, declared, written, count, status, error, duration_ms, pack_name),
    )
    db.commit()
    resp = {"job_id": cur.lastrowid, "status": status, "declared_size": declared, "written_size": written,
            "file_count": count, "duration_ms": duration_ms}
    if error:
        resp["error"] = error
    if pack_name:
        resp["pack_url"] = "/download/" + str(cur.lastrowid)
    if status != "done":
        return jsonify(resp), 200
    return jsonify(resp)


@app.route("/download/<int:job_id>")
def download(job_id):
    db = get_db()
    job = db.execute("SELECT * FROM jobs WHERE id = ?", (job_id,)).fetchone()
    if job is None or job["status"] != "done":
        return jsonify({"error": "作业不存在或未成功"}), 404
    return send_from_directory(PACK_DIR, job["pack_name"], as_attachment=True)


@app.errorhandler(404)
def not_found(e):
    return render_template("404.html"), 404


@app.errorhandler(413)
def too_large(e):
    return jsonify({"error": "文件超过大小限制"}), 413


init_db()

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=8000, threaded=True)
