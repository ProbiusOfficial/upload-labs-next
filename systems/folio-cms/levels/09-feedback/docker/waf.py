#!/usr/bin/env python3
"""Folio 站点前置检查服务：按提交规范过滤反馈附件。"""
import http.client
import os
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

BACKEND_HOST = os.environ.get("BACKEND_HOST", "app")
BACKEND_PORT = int(os.environ.get("BACKEND_PORT", "80"))
BLOCKED = {"php", "php3", "php4", "php5", "phtml", "pht", "phar", "cgi", "pl", "py", "sh"}


def filename_of(body: bytes) -> str:
    m = re.search(rb'filename="([^"]*)"', body)
    if not m:
        return ""
    return m.group(1).decode("utf-8", "replace")


def blocked(name: str) -> bool:
    ext = name.rsplit(".", 1)[-1].lower() if "." in name else ""
    return ext in BLOCKED


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass

    def _proxy(self, method: str):
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length else b""
        if method == "POST" and self.path.startswith("/feedback.php"):
            name = filename_of(body)
            if name and blocked(name):
                msg = "提交内容不符合站点规范，请调整后重试。".encode()
                self.send_response(403)
                self.send_header("Content-Type", "text/plain; charset=utf-8")
                self.send_header("Content-Length", str(len(msg)))
                self.end_headers()
                self.wfile.write(msg)
                return
        conn = http.client.HTTPConnection(BACKEND_HOST, BACKEND_PORT, timeout=10)
        headers = {k: v for k, v in self.headers.items() if k.lower() not in ("host", "connection")}
        conn.request(method, self.path, body=body, headers=headers)
        resp = conn.getresponse()
        data = resp.read()
        self.send_response(resp.status)
        for k, v in resp.getheaders():
            if k.lower() in ("transfer-encoding", "connection", "content-length"):
                continue
            self.send_header(k, v)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        self._proxy("GET")

    def do_POST(self):
        self._proxy("POST")


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8000), Handler).serve_forever()
