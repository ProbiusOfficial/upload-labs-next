import os
import re
import shutil
import sqlite3
import tarfile
import uuid

from flask import Flask, g, jsonify, render_template, render_template_string, request

app = Flask(__name__)
app.json.ensure_ascii = False

DATA_DIR = os.environ.get("QUIRE_DATA_DIR", "/data")
SHARE_ROOT = os.path.join(DATA_DIR, "shares")
DB_PATH = os.path.join(DATA_DIR, "quire30.db")
app.config["MAX_CONTENT_LENGTH"] = 50 * 1024 * 1024

HEX_RE = re.compile(r"^[0-9a-f]{16,64}$")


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
    os.makedirs(SHARE_ROOT, exist_ok=True)
    db = sqlite3.connect(DB_PATH)
    db.execute(
        """CREATE TABLE IF NOT EXISTS shares (
               id INTEGER PRIMARY KEY AUTOINCREMENT,
               token TEXT NOT NULL UNIQUE,
               uploader TEXT NOT NULL,
               views INTEGER NOT NULL DEFAULT 0,
               created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
           )"""
    )
    db.commit()
    db.close()


@app.route("/")
def index():
    db = get_db()
    shares = db.execute("SELECT * FROM shares ORDER BY id DESC LIMIT 20").fetchall()
    return render_template("index.html", shares=shares)


@app.route("/share")
def share():
    return render_template("share.html")


@app.route("/search")
def search():
    q = request.args.get("q", "")
    db = get_db()
    rows = db.execute(
        "SELECT * FROM shares WHERE uploader LIKE ? ORDER BY id DESC LIMIT 20",
        ("%" + q + "%",),
    ).fetchall()
    return render_template("search.html", q=q, shares=rows)


@app.route("/healthz")
def healthz():
    return jsonify({"status": "ok"})


@app.route("/api/share", methods=["POST"])
def api_share():
    if "archive" not in request.files or request.files["archive"].filename == "":
        return jsonify({"error": "请选择要上传的归档"}), 400
    up = request.files["archive"]
    if not up.filename.endswith(".tar"):
        return jsonify({"error": "目前只支持 .tar 归档"}), 400
    uploader = (request.form.get("uploader") or "匿名").strip()[:32] or "匿名"

    token = uuid.uuid4().hex
    share_dir = os.path.join(SHARE_ROOT, token)
    os.makedirs(share_dir, exist_ok=True)
    tar_path = os.path.join(share_dir, token + ".tar")
    up.save(tar_path)
    try:
        with tarfile.TarFile(tar_path) as tf:
            tf.extractall(path=share_dir)
    except Exception:
        shutil.rmtree(share_dir, ignore_errors=True)
        return jsonify({"error": "归档解包失败，文件可能已损坏"}), 400

    db = get_db()
    db.execute("INSERT INTO shares (token, uploader) VALUES (?, ?)", (token, uploader))
    db.commit()
    return jsonify({"share_token": token, "view_url": "/view/" + token})


@app.route("/view/<token>")
def view_share(token):
    if not HEX_RE.match(token):
        return render_template("404.html"), 404
    share_dir = os.path.join(SHARE_ROOT, token)
    if not os.path.isdir(share_dir):
        return render_template("404.html"), 404
    db = get_db()
    db.execute("UPDATE shares SET views = views + 1 WHERE token = ?", (token,))
    db.commit()
    row = db.execute("SELECT * FROM shares WHERE token = ?", (token,)).fetchone()

    files = sorted(os.listdir(share_dir))
    if token + ".tar" in files:
        files.remove(token + ".tar")
    out = '<!doctype html><html lang="zh-CN"><head><meta charset="utf-8">'
    out += '<link rel="stylesheet" href="/static/quire.css"><title>共享文件 · Quire Docs</title></head><body>'
    out += '<div class="qd-content" style="padding:24px"><div class="qd-card">'
    out += "<h3>共享文件</h3>"
    out += "<p style=\"color:var(--text-secondary)\">分享者：" + row["uploader"] + " · 浏览 " + str(row["views"]) + " 次</p>"
    for name in files:
        out += '<div class="qd-field"><a href="/read/' + token + "/" + name + '">' + name + "</a></div>"
    out += "</div></div></body></html>"
    return render_template_string(out)


@app.route("/read/<token>/<path:fname>")
def read_file(token, fname):
    if not HEX_RE.match(token):
        return jsonify({"error": "分享不存在"}), 404
    if ".." in fname:
        return jsonify({"error": "文件名不合法"}), 400
    share_dir = os.path.join(SHARE_ROOT, token)
    full = os.path.join(share_dir, fname)
    if not os.path.isfile(full):
        return jsonify({"error": "文件不存在"}), 404
    with open(full, "rb") as fh:
        data = fh.read(65536)
    return data.decode("utf-8", errors="replace")


@app.errorhandler(404)
def not_found(e):
    return render_template("404.html"), 404


@app.errorhandler(413)
def too_large(e):
    return jsonify({"error": "文件超过大小限制"}), 413


init_db()

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=8000)
