# Prism Delivery 单容器入口：四站点路径前缀网关（/print /mail /wiki /lab）
import http.client
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROUTES = {'/print': 8081, '/mail': 8082, '/wiki': 8083, '/lab': 8084}
MAX_BODY = 8 * 1024 * 1024

LANDING = '''<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>Prism Delivery</title>
<style>
  :root{color-scheme:light}
  body{margin:0;background:#f2f4f8;font:14px/1.6 -apple-system,"Segoe UI","Noto Sans SC",sans-serif;color:#28303c}
  .wrap{max-width:860px;margin:0 auto;padding:56px 24px}
  h1{font-size:24px;margin:0 0 6px}
  .sub{color:#6b7686;margin:0 0 28px}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:14px}
  .site{display:block;background:#fff;border:1px solid #dfe4ec;border-radius:10px;
        padding:18px;text-decoration:none;color:inherit;transition:.15s}
  .site:hover{border-color:#9fb4d0;box-shadow:0 4px 14px rgba(40,48,60,.08)}
  .mark{display:block;width:26px;height:26px;border-radius:7px;margin-bottom:12px}
  .name{font-weight:600;font-size:15px}
  .desc{color:#6b7686;font-size:12px;margin-top:4px}
  .p1{background:#5aa3e0}.p2{background:#4fbf8f}.p3{background:#b48ce0}.p4{background:#e0955a}
</style></head>
<body><div class="wrap">
  <h1>Prism Delivery</h1>
  <p class="sub">对外文件分享平台 · 四个独立站点共用同一渲染节点</p>
  <div class="grid">
    <a class="site" href="/print/"><span class="mark p1"></span><span class="name">Prism Print</span><div class="desc">打印队列与版面预览</div></a>
    <a class="site" href="/mail/"><span class="mark p2"></span><span class="name">Prism Mail</span><div class="desc">邮件附件转换网关</div></a>
    <a class="site" href="/wiki/"><span class="mark p3"></span><span class="name">Prism Wiki</span><div class="desc">媒体库与缩略快照</div></a>
    <a class="site" href="/lab/"><span class="mark p4"></span><span class="name">Prism Lab</span><div class="desc">样例预览与运行日志</div></a>
  </div>
</div></body></html>
'''


def split_prefix(raw):
    path = raw.split('?', 1)[0]
    stripped = path.strip('/')
    if not stripped:
        return None
    return '/' + stripped.split('/', 1)[0]


class Handler(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    server_version = 'PrismGateway'
    sys_version = ''

    def log_message(self, *a):
        pass

    def _send(self, status, body=b'', ctype='text/html; charset=utf-8', extra=None):
        if isinstance(body, str):
            body = body.encode('utf-8')
        self.send_response(status)
        self.send_header('Content-Type', ctype)
        self.send_header('Content-Length', str(len(body)))
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        if self.command != 'HEAD':
            self.wfile.write(body)

    def _read_body(self):
        try:
            length = int(self.headers.get('Content-Length', '0'))
        except ValueError:
            return None
        if length < 0 or length > MAX_BODY:
            return None
        return self.rfile.read(length) if length else b''

    def _proxy(self, prefix, port):
        body = self._read_body()
        if body is None:
            self._send(413, 'payload too large', 'text/plain; charset=utf-8')
            return
        rest = self.path[len(prefix):] or '/'
        if not rest.startswith('/') and not rest.startswith('?'):
            rest = '/' + rest
        headers = {}
        for k, v in self.headers.items():
            if k.lower() in ('host', 'connection', 'content-length', 'transfer-encoding'):
                continue
            headers[k] = v
        conn = http.client.HTTPConnection('127.0.0.1', port, timeout=30)
        try:
            conn.request(self.command, rest, body=body, headers=headers)
            resp = conn.getresponse()
            data = resp.read()
            extra = {}
            location = resp.getheader('Location')
            if location:
                extra['Location'] = location
            for h in ('Cache-Control', 'Set-Cookie'):
                v = resp.getheader(h)
                if v:
                    extra[h] = v
            self._send(resp.status, data, resp.getheader('Content-Type', 'application/octet-stream'), extra)
        except Exception:
            self._send(502, 'backend unavailable', 'text/plain; charset=utf-8')
        finally:
            conn.close()

    def do_GET(self):
        if self.path == '/healthz':
            self._send(200, 'ok', 'text/plain; charset=utf-8')
            return
        prefix = split_prefix(self.path)
        if prefix is None:
            self._send(200, LANDING)
            return
        port = ROUTES.get(prefix)
        if not port:
            self._send(404, 'not found', 'text/plain; charset=utf-8')
            return
        self._proxy(prefix, port)

    def do_POST(self):
        prefix = split_prefix(self.path)
        port = ROUTES.get(prefix) if prefix else None
        if not port:
            self._send(404, 'not found', 'text/plain; charset=utf-8')
            return
        self._proxy(prefix, port)

    do_HEAD = do_GET


if __name__ == '__main__':
    srv = ThreadingHTTPServer(('0.0.0.0', 8080), Handler)
    print('prism gateway listening on 8080', flush=True)
    srv.serve_forever()
