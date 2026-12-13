# Prism Delivery 37 对外分享 —— 四宿主业务应用（打印队列 / 邮件附件 / Wiki 媒体 / 样例预览）
import json
import os
import re
import subprocess
import threading
import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HOST_TYPE = os.environ.get('HOST_TYPE', 'print')
GS_MODE = os.environ.get('GS_MODE', 'legacy')   # legacy: 历史转换脚本参数；hardened: 收紧参数
DATA = os.environ.get('PRISM_DATA', '/data/prism')
JOBS = os.path.join(DATA, 'jobs')
BASE = os.environ.get('BASE_PATH', '').rstrip('/')

def u(path):
    return BASE + path

HOSTS = {
  'print': {
    'brand': 'Prism Print', 'edition': 'Queue', 'accent': '#5aa3e0', 'accent2': '#4a8cc4',
    'nav_job': '打印队列', 'nav_submit': '提交打印', 'nav_joblog': '打印日志',
    'job_noun': '打印任务', 'file_noun': '打印文件（.ps）',
    'submit_hint': '提交 PostScript 打印文件，渲染节点生成版面预览并记录转换日志。',
    'home_title': '队列概况', 'home_stats': ['今日任务', '渲染完成', '失败'], 'unit': 'Prism Print Node 3',
  },
  'mail': {
    'brand': 'Prism Mail', 'edition': 'Relay', 'accent': '#4fbf8f', 'accent2': '#3da87c',
    'nav_job': '附件队列', 'nav_submit': '登记附件', 'nav_joblog': '检查日志',
    'job_noun': '邮件附件', 'file_noun': '附件文档（.ps）',
    'submit_hint': '登记入站附件，网关转换为版面快照并留存检查日志。',
    'home_title': '网关概况', 'home_stats': ['今日附件', '转换放行', '转换失败'], 'unit': 'Prism Mail Relay 2',
  },
  'wiki': {
    'brand': 'Prism Wiki', 'edition': 'Media', 'accent': '#b48ce0', 'accent2': '#9d75cf',
    'nav_job': '媒体库', 'nav_submit': '上传媒体', 'nav_joblog': '处理日志',
    'job_noun': '媒体文件', 'file_noun': '矢量媒体（.ps）',
    'submit_hint': '上传矢量媒体文件，媒体服务生成缩略快照并记录处理日志。',
    'home_title': '媒体库概况', 'home_stats': ['媒体总数', '处理完成', '处理失败'], 'unit': 'Prism Wiki Media 5',
  },
  'gradio': {
    'brand': 'Prism Lab', 'edition': 'Demo', 'accent': '#e0955a', 'accent2': '#c97f47',
    'nav_job': '运行记录', 'nav_submit': '提交样例', 'nav_joblog': '运行日志',
    'job_noun': '演示样例', 'file_noun': '样例描述（.ps）',
    'submit_hint': '提交样例描述文件，预览服务渲染输出并回显运行日志。',
    'home_title': '演示概况', 'home_stats': ['运行次数', '输出成功', '输出失败'], 'unit': 'Prism Lab Space',
  },
}
CFG = HOSTS[HOST_TYPE]

def esc(s):
    return str(s).replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;').replace('"', '&quot;')

def with_base(html):
    """本站内绝对路径统一加 BASE_PATH 前缀；BASE 为空时原样返回。"""
    if not BASE:
        return html
    return (html.replace('href="/', 'href="%s/' % BASE)
                .replace('src="/', 'src="%s/' % BASE)
                .replace('action="/', 'action="%s/' % BASE))

def now_stamp():
    return datetime.datetime.now().strftime('%Y-%m-%d %H:%M:%S')

# ---------------- 数据 ----------------

def list_jobs():
    out = []
    if not os.path.isdir(JOBS):
        return out
    for d in sorted(os.listdir(JOBS), reverse=True):
        meta = os.path.join(JOBS, d, 'meta.json')
        if os.path.exists(meta):
            with open(meta) as f:
                m = json.load(f)
            m['id'] = d
            out.append(m)
    return out

def load_job(jid):
    jid = os.path.basename(jid or '')
    meta = os.path.join(JOBS, jid, 'meta.json')
    if not os.path.exists(meta):
        return None
    with open(meta) as f:
        m = json.load(f)
    m['id'] = jid
    return m

# ---------------- 渲染内核 ----------------

def run_kernel(jid, src):
    out_png = os.path.join(JOBS, jid, 'preview.png')
    log_txt = os.path.join(JOBS, jid, 'convert.log')
    args = ['gs']
    args.append('-dNOSAFER' if GS_MODE == 'legacy' else '-dSAFER')
    args += ['-dBATCH', '-dNOPAUSE', '-sDEVICE=png16m', '-r72', '-sOutputFile=' + out_png, src]
    try:
        p = subprocess.run(args, capture_output=True, timeout=20)
        log = (p.stdout + p.stderr).decode('utf-8', 'replace')
        code = p.returncode
    except Exception as e:
        log = 'kernel invoke failed: %s' % type(e).__name__
        code = 127
    with open(log_txt, 'w') as f:
        f.write(log)
    return code == 0 and os.path.exists(out_png)

# ---------------- 页面 ----------------

def layout(title, crumbs, body):
    tpl = '''<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>%s - %s</title>
<style>:root{--accent:%s;--accent2:%s}</style>
<link rel="stylesheet" href="/_shell/prism.css"><script src="/_shell/prism.js" defer></script></head>
<body>
<div class="topbar">
  <a class="brand" href="/"><span class="mark"></span>%s<span class="edition">%s</span></a>
  <div class="spacer"></div>
  <input class="search" placeholder="搜索" oninput="filterRows()" id="q">
  <span class="user">operator</span>
</div>
<div class="frame">
  <nav class="side">
    <h3>业务</h3>
    <a class="tree-item current" href="/"><span class="ico">&#9635;</span>%s</a>
    <a class="tree-item" href="/submit"><span class="ico">&#8682;</span>%s</a>
    <h3>记录</h3>
    <a class="tree-item" href="/jobs"><span class="ico">&#128203;</span>%s</a>
  </nav>
  <div class="main">
    <div class="crumbbar"><span class="crumbs">%s</span></div>
    <div class="content">%s</div>
    <div class="footer">%s · 渲染内核 GPL Ghostscript 10.05</div>
  </div>
</div>
</body></html>'''
    return tpl % (esc(title), CFG['brand'], CFG['accent'], CFG['accent2'], CFG['brand'], CFG['edition'],
                  CFG['nav_job'], CFG['nav_submit'], CFG['nav_joblog'], crumbs, body, CFG['unit'])

def page_home():
    jobs = list_jobs()
    done = sum(1 for j in jobs if j.get('ok'))
    failed = sum(1 for j in jobs if not j.get('ok'))
    rows = ''
    for j in jobs[:8]:
        state = '<span class="pill ok">完成</span>' if j.get('ok') else '<span class="pill bad">失败</span>'
        rows += '<tr><td>%s</td><td>%s</td><td>%s</td><td><a href="/job?id=%s">详情</a></td></tr>' % (esc(j['name']), esc(j['time']), state, j['id'])
    if not rows:
        rows = '<tr><td colspan="4"><div class="empty">暂无记录。</div></td></tr>'
    body = '''
<div class="card"><h2>%s</h2><div class="stats">
  <div class="stat"><div class="num">%d</div><div class="lbl">%s</div></div>
  <div class="stat"><div class="num">%d</div><div class="lbl">%s</div></div>
  <div class="stat"><div class="num">%d</div><div class="lbl">%s</div></div>
</div></div>
<div class="card"><h2>最近%s</h2>
<table class="grid"><thead><tr><th>名称</th><th>时间</th><th>状态</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % (CFG['home_title'], len(jobs), CFG['home_stats'][0], done, CFG['home_stats'][1], failed, CFG['home_stats'][2], CFG['job_noun'], rows)
    return layout(CFG['home_title'], '<a href="/">首页</a>', body)

def page_submit():
    body = '''
<div class="card"><h2>%s</h2><div class="pad">
<form method="post" action="/submit" enctype="multipart/form-data">
  <div class="form-row"><label>%s</label>
    <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
    <span id="fname" class="hint">未选择文件</span>
    <input id="file" name="file" type="file" accept=".ps" style="display:none" onchange="fileChosen()"></div>
  </div>
  <p class="hint">%s 单文件不超过 2 MB，须以 %%!PS 开头。</p>
  <button class="btn primary" type="submit">提交</button>
</form></div></div>
''' % (CFG['nav_submit'], CFG['file_noun'], CFG['submit_hint'])
    return layout(CFG['nav_submit'], '<a href="/">首页</a><span class="sep">/</span>提交', body)

def page_jobs():
    rows = ''
    for j in list_jobs():
        state = '<span class="pill ok">完成</span>' if j.get('ok') else '<span class="pill bad">失败</span>'
        rows += '<tr><td>%s</td><td>%s</td><td>%s</td><td>%d B</td><td><a href="/job?id=%s">详情</a></td></tr>' % (esc(j['name']), esc(j['time']), state, j.get('size', 0), j['id'])
    if not rows:
        rows = '<tr><td colspan="5"><div class="empty">暂无记录。</div></td></tr>'
    body = '''
<div class="card"><h2>%s</h2>
<table class="grid"><thead><tr><th>名称</th><th>提交时间</th><th>状态</th><th>大小</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % (CFG['nav_joblog'], rows)
    return layout(CFG['nav_joblog'], '<a href="/">首页</a><span class="sep">/</span>记录', body)

def page_job(j):
    state = '<span class="pill ok">完成</span>' if j.get('ok') else '<span class="pill bad">失败</span>'
    preview = ''
    if j.get('ok'):
        preview = '<div class="viewbox"><img src="/previews/%s.png" alt=""></div>' % j['id']
    log_html = ''
    log_path = os.path.join(JOBS, j['id'], 'convert.log')
    if os.path.exists(log_path):
        with open(log_path, errors='replace') as f:
            log_html = f.read()
    body = '''
<div class="card"><h2>%s详情 · %s</h2><div class="pad">
<dl class="meta">
  <dt>提交时间</dt><dd>%s</dd>
  <dt>文件大小</dt><dd>%d B</dd>
  <dt>处理状态</dt><dd>%s</dd>
  <dt>处理节点</dt><dd>%s</dd>
</dl>
%s
<h3 style="margin-top:16px;font-size:13px">%s</h3>
<div class="logbox">%s</div>
<div style="margin-top:14px"><a class="btn" href="/jobs">返回记录</a> <a class="btn" href="/logs/%s.log">下载日志</a></div>
</div></div>
''' % (CFG['job_noun'], esc(j['name']), esc(j['time']), j.get('size', 0), state, CFG['unit'],
           preview, CFG['nav_joblog'], esc(log_html), j['id'])
    return layout('详情', '<a href="/">首页</a><span class="sep">/</span><a href="/jobs">记录</a><span class="sep">/</span>详情', body)

def err_page(status, title, msg):
    body = '<div class="card"><h2>%s</h2><div class="pad"><div class="notice err">%s</div><a class="btn" href="/">返回首页</a></div></div>' % (title, msg)
    return status, layout(title, '<a href="/">首页</a>', body), 'text/html; charset=utf-8', None

# ---------------- 处理 ----------------

def parse_multipart(body, ctype):
    m = re.search(r'boundary=([^;]+)', ctype or '')
    if not m:
        return None
    marker = ('--' + m.group(1).strip()).encode()
    for part in body.split(marker):
        if not part or part.startswith(b'--'):
            continue
        if b'\r\n\r\n' not in part:
            continue
        head, content = part.split(b'\r\n\r\n', 1)
        if b'name="file"' not in head:
            continue
        mm = re.search(rb'filename="([^"]*)"', head)
        if not mm:
            return None
        if content.endswith(b'\r\n'):
            content = content[:-2]
        return mm.group(1).decode('utf-8', 'replace'), content
    return None

class Handler(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def _send(self, status, body, ctype='text/html; charset=utf-8', location=None):
        if isinstance(body, str) and ctype.startswith('text/html'):
            body = with_base(body)
        data = body.encode('utf-8') if isinstance(body, str) else body
        self.send_response(status)
        self.send_header('Content-Type', ctype)
        self.send_header('Content-Length', str(len(data)))
        if location:
            self.send_header('Location', location)
        self.end_headers()
        self.wfile.write(data)

    def _query(self):
        from urllib.parse import urlparse, parse_qs
        u = urlparse(self.path)
        return u.path, {k: v[0] for k, v in parse_qs(u.query).items()}

    def _multipart(self):
        length = int(self.headers.get('Content-Length', 0))
        if length > 4 * 1024 * 1024:
            return None
        body = self.rfile.read(length)
        return parse_multipart(body, self.headers.get('Content-Type', ''))

    def do_GET(self):
        path, q = self._query()
        if path == '/':
            self._send(200, page_home())
        elif path == '/submit':
            self._send(200, page_submit())
        elif path == '/jobs':
            self._send(200, page_jobs())
        elif path == '/job':
            j = load_job(q.get('id'))
            if j:
                self._send(200, page_job(j))
            else:
                self._send(*err_page(404, '记录不存在', '该记录不存在或已被清理。'))
        elif path.startswith('/previews/'):
            name = os.path.basename(path[len('/previews/'):])
            fp = os.path.join(JOBS, name[:-4], 'preview.png') if name.endswith('.png') else ''
            if fp and os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'image/png')
            else:
                self._send(*err_page(404, '预览不存在', '该预览不存在或尚未生成。'))
        elif path.startswith('/logs/'):
            name = os.path.basename(path[len('/logs/'):])
            fp = os.path.join(JOBS, name[:-4], 'convert.log') if name.endswith('.log') else ''
            if fp and os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'text/plain; charset=utf-8')
            else:
                self._send(*err_page(404, '日志不存在', '该日志不存在。'))
        elif path == '/_shell/prism.css':
            self._static('/app/_shell/prism.css', 'text/css')
        elif path == '/_shell/prism.js':
            self._static('/app/_shell/prism.js', 'text/javascript')
        else:
            self._send(*err_page(404, '页面不存在', '请求的地址不存在。'))

    def _static(self, fp, ctype):
        try:
            with open(fp, 'rb') as f:
                self._send(200, f.read(), ctype)
        except OSError:
            self._send(404, b'', 'text/plain')

    def do_POST(self):
        path, q = self._query()
        if path != '/submit':
            self._send(*err_page(404, '页面不存在', '请求的地址不存在。'))
            return
        pair = self._multipart()
        if not pair:
            self._send(*err_page(400, '提交失败', '未接收到文件。'))
            return
        fname, content = pair
        base = os.path.basename(fname)
        if not base.endswith('.ps'):
            self._send(*err_page(400, '格式不支持', '仅接受 .ps 文件。'))
            return
        if len(content) > 2 * 1024 * 1024:
            self._send(*err_page(413, '文件过大', '单文件不超过 2 MB。'))
            return
        if not content.startswith(b'%!PS'):
            self._send(*err_page(400, '格式不支持', '文件须以 %!PS 开头。'))
            return
        jid = HOST_TYPE + '-' + datetime.datetime.now().strftime('%Y%m%d%H%M%S') + '-%04d' % (os.getpid() % 10000) + '-%d' % len(list_jobs())
        jdir = os.path.join(JOBS, jid)
        os.makedirs(jdir, exist_ok=True)
        src = os.path.join(jdir, 'input.ps')
        with open(src, 'wb') as f:
            f.write(content)
        ok = run_kernel(jid, src)
        with open(os.path.join(jdir, 'meta.json'), 'w') as f:
            json.dump({'name': base, 'time': now_stamp(), 'size': len(content), 'ok': ok}, f)
        self._send(303, '', location=u('/job?id=%s' % jid))

if __name__ == '__main__':
    os.makedirs(JOBS, exist_ok=True)
    host = os.environ.get('PRISM_HOST', '0.0.0.0')
    port = int(os.environ.get('PRISM_PORT', '8080'))
    srv = ThreadingHTTPServer((host, port), Handler)
    print('prism %s listening on %s:%d' % (HOST_TYPE, host, port), flush=True)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    srv.serve_forever()
