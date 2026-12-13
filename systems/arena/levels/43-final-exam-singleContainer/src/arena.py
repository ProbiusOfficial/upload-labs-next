# Arena 43 综合考核 —— 多组件维护控制台（文件分享 / 仓库入库 / 转换队列 / 容器健康）
import json
import os
import re
import subprocess
import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DATA = os.environ.get('ARENA_DATA', '/data/arena')
SHARE = os.path.join(DATA, 'share')
REPO = os.path.join(DATA, 'repo')
BLOBS = os.path.join(REPO, 'blobs')
ARCHIVES = os.path.join(REPO, 'archives')
CONVERT = os.path.join(DATA, 'convert')
FILTERS = os.path.join(DATA, 'filters.json')
SHARE_TYPES = {'.txt', '.png', '.jpg', '.jpeg', '.md'}

def esc(s):
    return str(s).replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;').replace('"', '&quot;')

def now_stamp():
    return datetime.datetime.now().strftime('%Y-%m-%d %H:%M:%S')

def bytes_fmt(n):
    if n < 1024:
        return '%d B' % n
    if n < 1048576:
        return '%.1f KB' % (n / 1024.0)
    return '%.1f MB' % (n / 1048576.0)

def safe_name(name):
    base = os.path.basename(name or '')
    if not base or base.startswith('.') or '..' in base:
        return None
    return base

# ---------------- 检查点 1：文件分享（解析分歧） ----------------
# 网关解析取首个 filename 字段，存储解析取末个（两组件语义差异）

def gate_filename(head):
    m = re.search(rb'filename="([^"]*)"', head)
    return m.group(1).decode('utf-8', 'replace') if m else None

def store_filename(head):
    ms = re.findall(rb'filename="([^"]*)"', head)
    return ms[-1].decode('utf-8', 'replace') if ms else None

def share_list():
    out = []
    if not os.path.isdir(SHARE):
        return out
    for f in sorted(os.listdir(SHARE)):
        if f.endswith('.meta'):
            with open(os.path.join(SHARE, f)) as fh:
                m = json.load(fh)
            m['id'] = f[:-5]
            out.append(m)
    return sorted(out, key=lambda x: x['time'], reverse=True)

def share_load(sid):
    sid = os.path.basename(sid or '')
    p = os.path.join(SHARE, sid + '.meta')
    if not os.path.exists(p):
        return None
    with open(p) as fh:
        m = json.load(fh)
    m['id'] = sid
    return m

# ---------------- 检查点 2：仓库入库（PAX 双视图） ----------------

def gnu_precheck(archive):
    try:
        p = subprocess.run(['tar', '-tvf', archive], capture_output=True, timeout=10)
    except Exception:
        return False, []
    if p.returncode != 0:
        return False, []
    recs = []
    ok = True
    for line in p.stdout.decode('utf-8', 'replace').splitlines():
        if len(line) < 12:
            continue
        flag = line[0]
        if flag == '-':
            kind, allowed = '常规文件', True
        elif flag == 'd':
            kind, allowed = '目录', True
        else:
            kind, allowed = ('符号链接', False) if flag == 'l' else ('其他', False)
        if not allowed:
            ok = False
        parts = line.split()
        size = int(parts[2]) if len(parts) > 2 and parts[2].isdigit() else 0
        name = ' '.join(parts[5:])
        recs.append((kind, size, name))
    if not recs:
        ok = False
    return ok, recs

def parse_tar_buggy(data):
    # 按历史索引组件语义：PAX 声明的 size 不覆盖基头 size，读指针只按基头推进
    entries = []
    off = 0
    while off + 512 <= len(data):
        block = data[off:off + 512]
        if block == b'\x00' * 512:
            break
        name = block[0:100].split(b'\x00')[0].decode('utf-8', 'replace')
        raw = block[124:136].split(b'\x00')[0].strip()
        size = int(raw, 8) if raw else 0
        typeflag = block[156:157]
        off += 512
        if typeflag == b'x':
            off += ((size + 511) // 512) * 512
            continue
        entries.append((name, size, typeflag, off))
        off += ((size + 511) // 512) * 512
    return entries

def repo_list():
    out = []
    if not os.path.isdir(REPO):
        return out
    for d in sorted(os.listdir(REPO), reverse=True):
        meta = os.path.join(REPO, d, 'meta.json')
        if os.path.exists(meta):
            with open(meta) as f:
                m = json.load(f)
            m['id'] = d
            out.append(m)
    return out

def repo_load(rid):
    rid = os.path.basename(rid or '')
    p = os.path.join(REPO, rid, 'meta.json')
    if not os.path.exists(p):
        return None
    with open(p) as fh:
        m = json.load(fh)
    m['id'] = rid
    return m

def repo_save(rid, m):
    d = os.path.join(REPO, rid)
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, 'meta.json'), 'w') as f:
        json.dump(m, f)

# ---------------- 检查点 3：转换队列（渲染内核） ----------------

def convert_run(src_name):
    src = os.path.join(SHARE, src_name)
    jid = datetime.datetime.now().strftime('%Y%m%d%H%M%S') + '-%04d' % (os.getpid() % 10000) + '-%d' % len(os.listdir(CONVERT))
    jdir = os.path.join(CONVERT, jid)
    os.makedirs(jdir, exist_ok=True)
    out_png = os.path.join(jdir, 'preview.png')
    log_txt = os.path.join(jdir, 'convert.log')
    args = ['gs', '-dNOSAFER', '-dBATCH', '-dNOPAUSE', '-sDEVICE=png16m', '-r72', '-sOutputFile=' + out_png, src]
    try:
        p = subprocess.run(args, capture_output=True, timeout=20)
        log = (p.stdout + p.stderr).decode('utf-8', 'replace')
        code = p.returncode
    except Exception:
        log = 'kernel invoke failed'
        code = 127
    with open(log_txt, 'w') as f:
        f.write(log)
    ok = code == 0 and os.path.exists(out_png)
    with open(os.path.join(jdir, 'meta.json'), 'w') as f:
        json.dump({'file': src_name, 'time': now_stamp(), 'ok': ok}, f)
    return jid, ok

def convert_list():
    out = []
    if not os.path.isdir(CONVERT):
        return out
    for d in sorted(os.listdir(CONVERT), reverse=True):
        meta = os.path.join(CONVERT, d, 'meta.json')
        if os.path.exists(meta):
            with open(meta) as f:
                m = json.load(f)
            m['id'] = d
            out.append(m)
    return out

# ---------------- 检查点 4：容器健康（请求过滤器） ----------------

def filters_load():
    if not os.path.exists(FILTERS):
        return []
    with open(FILTERS) as f:
        return json.load(f)

def filters_save(items):
    with open(FILTERS, 'w') as f:
        json.dump(items, f)

# ---------------- 页面 ----------------

def layout(title, crumbs, body):
    tpl = '''<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>%s - Arena</title>
<link rel="stylesheet" href="/_shell/arena.css"><script src="/_shell/arena.js" defer></script></head>
<body>
<div class="topbar">
  <a class="brand" href="/"><span class="mark"></span>Arena<span class="edition">Ops Console</span></a>
  <div class="spacer"></div>
  <input class="search" placeholder="搜索" oninput="filterRows()" id="q">
  <span class="user">operator</span>
</div>
<div class="frame">
  <nav class="side">
    <h3>站点</h3>
    <a class="tree-item current" href="/"><span class="ico">&#9635;</span>控制台</a>
    <a class="tree-item" href="/share"><span class="ico">&#128279;</span>文件分享</a>
    <a class="tree-item" href="/repo"><span class="ico">&#128230;</span>仓库入库</a>
    <a class="tree-item" href="/convert"><span class="ico">&#9881;</span>转换队列</a>
    <a class="tree-item" href="/health"><span class="ico">&#10084;</span>容器健康</a>
  </nav>
  <div class="main">
    <div class="crumbbar"><span class="crumbs">%s</span></div>
    <div class="content">%s</div>
    <div class="footer">Arena Ops Console · v1.6</div>
  </div>
</div>
</body></html>'''
    return tpl % (esc(title), crumbs, body)

def page_home():
    shares = len(share_list())
    repos = len(repo_list())
    converts = len(convert_list())
    filters = len(filters_load())
    body = '''
<div class="card"><h2>维护站点</h2><div class="stations">
  <div class="station"><h3>文件分享</h3><div class="desc">对外分享文档与图片，网关按登记类型放行。</div>
    <div class="foot"><span class="pill ok">运行中</span><span class="hint">%d 份文件</span></div></div>
  <div class="station"><h3>仓库入库</h3><div class="desc">制品包预检与索引登记，通过仓库地址取件。</div>
    <div class="foot"><span class="pill ok">运行中</span><span class="hint">%d 个版本</span></div></div>
  <div class="station"><h3>转换队列</h3><div class="desc">分享文件转版式预览，处理日志留档。</div>
    <div class="foot"><span class="pill ok">运行中</span><span class="hint">%d 条任务</span></div></div>
  <div class="station"><h3>容器健康</h3><div class="desc">节点健康探针与请求过滤器维护。</div>
    <div class="foot"><span class="pill ok">运行中</span><span class="hint">%d 个过滤器</span></div></div>
</div></div>
''' % (shares, repos, converts, filters)
    return layout('控制台', '<a href="/">控制台</a>', body)

def page_share():
    rows = ''
    for s in share_list():
        rows += '<tr><td>%s</td><td>%d B</td><td>%s</td><td><a href="/share/detail?id=%s">详情</a></td></tr>' % (esc(s['store']), s['size'], esc(s['time']), s['id'])
    if not rows:
        rows = '<tr><td colspan="4"><div class="empty">暂无分享文件。</div></td></tr>'
    body = '''
<div class="toolbar" style="margin-bottom:14px"><a class="btn primary" href="/share/upload">分享文件</a></div>
<div class="card"><h2>分享文件</h2>
<table class="grid"><thead><tr><th>登记名</th><th>大小</th><th>分享时间</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % rows
    return layout('文件分享', '<a href="/">控制台</a><span class="sep">/</span>文件分享', body)

def page_share_upload():
    body = '''
<div class="card"><h2>分享文件</h2><div class="pad">
<form method="post" action="/share/upload" enctype="multipart/form-data">
  <div class="form-row"><label>分享文件（txt / md / png / jpg）</label>
    <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
    <span id="fname" class="hint">未选择文件</span>
    <input id="file" name="file" type="file" style="display:none" onchange="fileChosen()"></div>
  </div>
  <p class="hint">网关按登记文件名校验类型；仅文档与图片允许对外分享。</p>
  <button class="btn primary" type="submit">提交分享</button>
</form></div></div>
'''
    return layout('分享文件', '<a href="/">控制台</a><span class="sep">/</span><a href="/share">文件分享</a><span class="sep">/</span>上传', body)

def page_share_detail(s):
    body = '''
<div class="card"><h2>分享详情 · %s</h2><div class="pad">
<dl class="meta">
  <dt>网关校验名</dt><dd class="mono">%s</dd>
  <dt>存储登记名</dt><dd class="mono">%s</dd>
  <dt>大小</dt><dd>%d B</dd>
  <dt>分享时间</dt><dd>%s</dd>
  <dt>下载地址</dt><dd class="mono"><a href="/share/files/%s">/share/files/%s</a></dd>
</dl>
<div style="margin-top:14px"><a class="btn" href="/share">返回列表</a></div>
</div></div>
    ''' % (esc(s['store']), esc(s['gate']), esc(s['store']), s['size'], esc(s['time']), esc(s['store']), esc(s['store']))
    return layout('分享详情', '<a href="/">控制台</a><span class="sep">/</span><a href="/share">文件分享</a><span class="sep">/</span>详情', body)

def entries_table(recs):
    rows = ''
    for kind, size, name in recs:
        rows += '<tr><td class="mono">%s</td><td>%s</td><td>%s</td></tr>' % (esc(name), kind, bytes_fmt(size))
    return '<table class="grid"><thead><tr><th>条目</th><th>类型</th><th>大小</th></tr></thead><tbody>%s</tbody></table>' % rows

def page_repo():
    rows = ''
    for r in repo_list():
        pre = '<span class="pill ok">通过</span>' if r.get('precheck_ok') else '<span class="pill bad">未通过</span>'
        idx = '<a href="/repo/index?id=%s">已登记</a>' % r['id'] if r.get('indexed') else '<span class="pill mute">未登记</span>'
        rows += '<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td><a href="/repo/precheck?id=%s">预检报告</a></td></tr>' % (esc(r['name']), bytes_fmt(r['size']), pre, idx, r['id'])
    if not rows:
        rows = '<tr><td colspan="5"><div class="empty">暂无制品，上传 .tar 制品包入库。</div></td></tr>'
    body = '''
<div class="toolbar" style="margin-bottom:14px"><a class="btn primary" href="/repo/upload">上传制品包</a></div>
<div class="card"><h2>制品版本</h2>
<table class="grid"><thead><tr><th>名称</th><th>大小</th><th>预检</th><th>索引</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % rows
    return layout('仓库入库', '<a href="/">控制台</a><span class="sep">/</span>仓库入库', body)

def page_repo_upload():
    body = '''
<div class="card"><h2>上传制品包</h2><div class="pad">
<form method="post" action="/repo/upload" enctype="multipart/form-data">
  <div class="form-row"><label>制品包（.tar）</label>
    <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
    <span id="fname" class="hint">未选择文件</span>
    <input id="file" name="file" type="file" accept=".tar" style="display:none" onchange="fileChosen()"></div>
  </div>
  <p class="hint">入库流程：上传 → 预检（归档完整性校验）→ 确认入库（索引登记并写入存储）。仅允许常规文件与目录，不接受可执行脚本类条目。</p>
  <button class="btn primary" type="submit">上传并预检</button>
</form></div></div>
'''
    return layout('上传制品包', '<a href="/">控制台</a><span class="sep">/</span><a href="/repo">仓库入库</a><span class="sep">/</span>上传', body)

def page_precheck(r, recs):
    if r.get('precheck_ok'):
        verdict = '<div class="notice ok">预检通过：归档完整，条目均为常规文件或目录，可确认入库。</div>'
        action = '<form method="post" action="/repo/ingest?id=%s"><button class="btn primary" type="submit">确认入库</button></form>' % r['id']
    else:
        verdict = '<div class="notice err">预检未通过：归档包含策略不允许的条目，无法入库。</div>'
        action = '<button class="btn primary" style="opacity:.45" disabled>确认入库</button>'
    body = '''
<div class="card"><h2>预检报告 · %s</h2><div class="pad">
<dl class="meta"><dt>预检引擎</dt><dd>GNU tar</dd><dt>归档大小</dt><dd>%s</dd><dt>入库策略</dt><dd>仅常规文件与目录</dd></dl>
%s
%s
<div style="margin-top:14px">%s <a class="btn" href="/repo">返回列表</a></div>
</div></div>
    ''' % (esc(r['name']), bytes_fmt(r['size']), verdict, entries_table(recs), action)
    return layout('预检报告', '<a href="/">控制台</a><span class="sep">/</span><a href="/repo">仓库入库</a><span class="sep">/</span>预检', body)

def page_index(r, recs):
    rows = ''
    for name, size, link in recs:
        rows += '<tr><td class="mono">%s</td><td>%s</td><td><a href="/repo/files/%s">下载</a></td></tr>' % (esc(name), bytes_fmt(size), esc(name))
    body = '''
<div class="card"><h2>索引登记 · %s</h2><div class="pad">
<dl class="meta"><dt>索引组件</dt><dd>arena-indexer（历史解析组件）</dd><dt>登记条目</dt><dd>%d 条</dd></dl>
<div class="notice ok">入库完成：条目已登记并写入存储。</div>
<table class="grid"><thead><tr><th>条目</th><th>大小</th><th>操作</th></tr></thead><tbody>%s</tbody></table>
<div style="margin-top:14px"><a class="btn" href="/repo">返回列表</a></div>
</div></div>
    ''' % (esc(r['name']), len(recs), rows)
    return layout('索引登记', '<a href="/">控制台</a><span class="sep">/</span><a href="/repo">仓库入库</a><span class="sep">/</span>索引', body)

def page_convert():
    ps_files = [s['store'] for s in share_list() if s['store'].endswith('.ps')]
    opts = ''.join('<option value="%s">%s</option>' % (esc(f), esc(f)) for f in ['sample.ps'] + ps_files)
    rows = ''
    for j in convert_list():
        state = '<span class="pill ok">完成</span>' if j.get('ok') else '<span class="pill bad">失败</span>'
        rows += '<tr><td>%s</td><td>%s</td><td>%s</td><td><a href="/convert/job?id=%s">详情</a></td></tr>' % (esc(j['file']), esc(j['time']), state, j['id'])
    if not rows:
        rows = '<tr><td colspan="4"><div class="empty">暂无转换任务。</div></td></tr>'
    body = '''
<div class="card"><h2>发起转换</h2><div class="pad">
<form method="post" action="/convert/run" class="toolbar">
  <select name="file" style="background:var(--panel2);color:var(--text);border:1px solid var(--line);border-radius:6px;padding:6px 10px">%s</select>
  <button class="btn primary" type="submit">生成预览</button>
</form>
<p class="hint">转换来源为分享存储中的版式文件与内置样例。</p>
</div></div>
<div class="card"><h2>转换任务</h2>
<table class="grid"><thead><tr><th>文件</th><th>时间</th><th>状态</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
    ''' % (opts, rows)
    return layout('转换队列', '<a href="/">控制台</a><span class="sep">/</span>转换队列', body)

def page_convert_job(j):
    state = '<span class="pill ok">完成</span>' if j.get('ok') else '<span class="pill bad">失败</span>'
    preview = '<div class="viewbox"><img src="/convert/previews/%s.png" alt=""></div>' % j['id'] if j.get('ok') else ''
    log_html = ''
    lp = os.path.join(CONVERT, j['id'], 'convert.log')
    if os.path.exists(lp):
        with open(lp, errors='replace') as f:
            log_html = f.read()
    body = '''
<div class="card"><h2>转换详情 · %s</h2><div class="pad">
<dl class="meta"><dt>来源文件</dt><dd class="mono">%s</dd><dt>时间</dt><dd>%s</dd><dt>状态</dt><dd>%s</dd></dl>
%s
<h3 style="margin-top:16px;font-size:13px">处理日志</h3>
<div class="logbox">%s</div>
<div style="margin-top:14px"><a class="btn" href="/convert">返回队列</a> <a class="btn" href="/convert/logs/%s.log">下载日志</a></div>
</div></div>
    ''' % (esc(j['id']), esc(j['file']), esc(j['time']), state, preview, esc(log_html), j['id'])
    return layout('转换详情', '<a href="/">控制台</a><span class="sep">/</span><a href="/convert">转换队列</a><span class="sep">/</span>详情', body)

def page_health():
    rows = ''
    for flt in filters_load():
        rows += '<tr><td>%s</td><td class="mono">%s</td><td>%s</td><td><form method="post" action="/health/filters/delete" style="display:inline"><input type="hidden" name="id" value="%s"><button class="btn" type="submit">注销</button></form></td></tr>' % (esc(flt['name']), esc(flt['path']), esc(flt['time']), esc(flt['id']))
    if not rows:
        rows = '<tr><td colspan="4"><div class="empty">暂无请求过滤器。</div></td></tr>'
    body = '''
<div class="card"><h2>注册请求过滤器</h2><div class="pad">
<form method="post" action="/health/filters">
  <div class="form-row"><label>过滤器名</label><input type="text" name="name" placeholder="node7-probe"></div>
  <div class="form-row"><label>探针路径（/probe- 开头）</label><input type="text" name="path" placeholder="/probe-node7"></div>
  <div class="form-row"><label>探针响应内容</label><input type="text" name="body" placeholder="ok"></div>
  <p class="hint">注册后过滤器驻留于请求链路，探针路径直接返回登记内容；注销后立即移除。</p>
  <button class="btn primary" type="submit">注册过滤器</button>
</form></div></div>
<div class="card"><h2>请求过滤器</h2>
<table class="grid"><thead><tr><th>名称</th><th>探针路径</th><th>注册时间</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
    ''' % rows
    return layout('容器健康', '<a href="/">控制台</a><span class="sep">/</span>容器健康', body)

def err_page(status, title, msg):
    body = '<div class="card"><h2>%s</h2><div class="pad"><div class="notice err">%s</div><a class="btn" href="/">返回控制台</a></div></div>' % (title, msg)
    return status, layout(title, '<a href="/">控制台</a>', body), 'text/html; charset=utf-8', None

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
        if content.endswith(b'\r\n'):
            content = content[:-2]
        return head, content
    return None

class Handler(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def _send(self, status, body, ctype='text/html; charset=utf-8', location=None):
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

    def _form(self):
        length = int(self.headers.get('Content-Length', 0))
        body = self.rfile.read(length)
        from urllib.parse import parse_qs
        return {k: v[0] for k, v in parse_qs(body.decode('utf-8', 'replace')).items()}

    def _multipart(self):
        length = int(self.headers.get('Content-Length', 0))
        if length > 16 * 1024 * 1024:
            return None
        body = self.rfile.read(length)
        return parse_multipart(body, self.headers.get('Content-Type', ''))

    def _static(self, fp, ctype):
        try:
            with open(fp, 'rb') as f:
                self._send(200, f.read(), ctype)
        except OSError:
            self._send(404, b'', 'text/plain')

    def do_GET(self):
        path, q = self._query()
        # 请求过滤器（容器健康站注册）：命中探针路径直接返回登记内容
        for flt in filters_load():
            if path == flt['path']:
                self._send(200, flt['body'], 'text/plain; charset=utf-8')
                return
        if path == '/':
            self._send(200, page_home())
        elif path == '/share':
            self._send(200, page_share())
        elif path == '/share/upload':
            self._send(200, page_share_upload())
        elif path == '/share/detail':
            s = share_load(q.get('id'))
            if s:
                self._send(200, page_share_detail(s))
            else:
                self._send(*err_page(404, '分享不存在', '该分享不存在或已被移除。'))
        elif path.startswith('/share/files/'):
            name = safe_name(path[len('/share/files/'):])
            fp = os.path.join(SHARE, name) if name else ''
            if fp and os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'application/octet-stream')
            else:
                self._send(*err_page(404, '文件不存在', '该分享文件不存在。'))
        elif path == '/repo':
            self._send(200, page_repo())
        elif path == '/repo/upload':
            self._send(200, page_repo_upload())
        elif path == '/repo/precheck':
            r = repo_load(q.get('id'))
            if not r:
                self._send(*err_page(404, '版本不存在', '该制品版本不存在。'))
                return
            self._send(200, page_precheck(r, [tuple(x) for x in r.get('precheck', [])]))
        elif path == '/repo/index':
            r = repo_load(q.get('id'))
            if not r or not r.get('indexed'):
                self._send(*err_page(404, '索引不存在', '该版本尚未登记索引。'))
                return
            self._send(200, page_index(r, [tuple(x) for x in r.get('index', [])]))
        elif path.startswith('/repo/files/'):
            rel = path[len('/repo/files/'):]
            fp = os.path.normpath(os.path.join(BLOBS, rel))
            if fp.startswith(BLOBS) and os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'application/octet-stream')
            else:
                self._send(*err_page(404, '制品不存在', '该制品路径不存在。'))
        elif path == '/convert':
            self._send(200, page_convert())
        elif path == '/convert/job':
            jid = os.path.basename(q.get('id') or '')
            meta = os.path.join(CONVERT, jid, 'meta.json')
            if not os.path.exists(meta):
                self._send(*err_page(404, '任务不存在', '该转换任务不存在。'))
                return
            with open(meta) as f:
                j = json.load(f)
            j['id'] = jid
            self._send(200, page_convert_job(j))
        elif path.startswith('/convert/previews/'):
            name = os.path.basename(path[len('/convert/previews/'):])
            fp = os.path.join(CONVERT, name[:-4], 'preview.png') if name.endswith('.png') else ''
            if fp and os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'image/png')
            else:
                self._send(*err_page(404, '预览不存在', '该预览不存在。'))
        elif path.startswith('/convert/logs/'):
            name = os.path.basename(path[len('/convert/logs/'):])
            fp = os.path.join(CONVERT, name[:-4], 'convert.log') if name.endswith('.log') else ''
            if fp and os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'text/plain; charset=utf-8')
            else:
                self._send(*err_page(404, '日志不存在', '该日志不存在。'))
        elif path == '/health':
            self._send(200, page_health())
        elif path == '/_shell/arena.css':
            self._static('/app/_shell/arena.css', 'text/css')
        elif path == '/_shell/arena.js':
            self._static('/app/_shell/arena.js', 'text/javascript')
        else:
            self._send(*err_page(404, '页面不存在', '请求的地址不存在。'))

    def do_POST(self):
        path, q = self._query()
        if path == '/share/upload':
            pair = self._multipart()
            if not pair:
                self._send(*err_page(400, '提交失败', '未接收到文件。'))
                return
            head, content = pair
            gate = gate_filename(head)
            store = store_filename(head)
            gate_base = safe_name(gate)
            store_base = safe_name(store)
            if not gate_base or not store_base:
                self._send(*err_page(400, '提交失败', '文件名不合法。'))
                return
            ext = os.path.splitext(gate_base)[1].lower()
            if ext not in SHARE_TYPES:
                self._send(*err_page(400, '类型不允许', '仅允许分享文档与图片类型。'))
                return
            if len(content) > 8 * 1024 * 1024:
                self._send(*err_page(413, '文件过大', '单文件不超过 8 MB。'))
                return
            sid = datetime.datetime.now().strftime('%Y%m%d%H%M%S') + '-%04d' % (os.getpid() % 10000)
            with open(os.path.join(SHARE, store_base), 'wb') as f:
                f.write(content)
            with open(os.path.join(SHARE, sid + '.meta'), 'w') as f:
                json.dump({'gate': gate_base, 'store': store_base, 'size': len(content), 'time': now_stamp()}, f)
            self._send(303, '', location='/share/detail?id=%s' % sid)
        elif path == '/repo/upload':
            pair = self._multipart()
            if not pair:
                self._send(*err_page(400, '上传失败', '未接收到制品包。'))
                return
            head, content = pair
            name = store_filename(head)
            base = safe_name(name)
            if not base or not base.endswith('.tar'):
                self._send(*err_page(400, '格式不支持', '仅接受 .tar 归档格式的制品包。'))
                return
            if len(content) > 16 * 1024 * 1024:
                self._send(*err_page(413, '制品包过大', '单个制品包不超过 16 MB。'))
                return
            if len(content) < 1024 or content[257:262] != b'ustar':
                self._send(*err_page(400, '格式不支持', '归档不完整或不是有效的 tar 格式。'))
                return
            rid = datetime.datetime.now().strftime('%Y%m%d%H%M%S') + '-%04d' % (os.getpid() % 10000)
            apath = os.path.join(ARCHIVES, rid + '.tar')
            os.makedirs(ARCHIVES, exist_ok=True)
            with open(apath, 'wb') as f:
                f.write(content)
            ok, recs = gnu_precheck(apath)
            repo_save(rid, {'name': base, 'size': len(content), 'time': now_stamp(), 'precheck_ok': ok,
                            'precheck': [list(x) for x in recs], 'indexed': False})
            self._send(303, '', location='/repo/precheck?id=%s' % rid)
        elif path == '/repo/ingest':
            rid = os.path.basename(q.get('id') or '')
            r = repo_load(rid)
            if not r:
                self._send(*err_page(404, '版本不存在', '该制品版本不存在。'))
                return
            if not r.get('precheck_ok'):
                self._send(*err_page(409, '无法入库', '该制品预检未通过，已禁止入库。'))
                return
            with open(os.path.join(ARCHIVES, rid + '.tar'), 'rb') as f:
                data = f.read()
            index = []
            for name, size, typeflag, off in parse_tar_buggy(data):
                if typeflag not in (b'0', b'\x00'):
                    continue
                rel = os.path.normpath('/' + name).lstrip('/')
                if '..' in rel.split('/'):
                    continue
                dst = os.path.join(BLOBS, rel)
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                with open(dst, 'wb') as f:
                    f.write(data[off:off + size])
                index.append((name, size, ''))
            r['indexed'] = True
            r['index'] = [list(x) for x in index]
            repo_save(rid, r)
            self._send(303, '', location='/repo/index?id=%s' % rid)
        elif path == '/convert/run':
            form = self._form()
            fname = form.get('file', '')
            if fname == 'sample.ps':
                tmp_src = os.path.join(SHARE, 'sample.ps')
                if not os.path.exists(tmp_src):
                    import shutil
                    shutil.copy('/app/sample.ps', tmp_src)
            elif not (safe_name(fname) and fname.endswith('.ps') and os.path.isfile(os.path.join(SHARE, fname))):
                self._send(*err_page(404, '来源不存在', '该来源文件不在转换队列的取材范围。'))
                return
            jid, ok = convert_run(fname)
            self._send(303, '', location='/convert/job?id=%s' % jid)
        elif path == '/health/filters':
            form = self._form()
            name = form.get('name', '').strip()
            fpath = form.get('path', '').strip()
            body = form.get('body', '')
            if not re.match(r'^[a-z0-9][a-z0-9-]{1,31}$', name):
                self._send(*err_page(400, '参数无效', '过滤器名只能包含小写字母、数字与连字符。'))
                return
            if not re.match(r'^/probe-[a-z0-9-]{1,40}$', fpath):
                self._send(*err_page(400, '参数无效', '探针路径须以 /probe- 开头。'))
                return
            if len(body) > 200:
                self._send(*err_page(400, '参数无效', '探针响应不超过 200 字节。'))
                return
            items = filters_load()
            if any(x['name'] == name or x['path'] == fpath for x in items):
                self._send(*err_page(409, '无法注册', '同名过滤器或同路径探针已存在。'))
                return
            items.append({'id': '%04d' % (len(items) + 1), 'name': name, 'path': fpath, 'body': body, 'time': now_stamp()})
            filters_save(items)
            self._send(303, '', location='/health')
        elif path == '/health/filters/delete':
            form = self._form()
            items = filters_load()
            items = [x for x in items if x['id'] != form.get('id')]
            filters_save(items)
            self._send(303, '', location='/health')
        else:
            self._send(*err_page(404, '页面不存在', '请求的地址不存在。'))

if __name__ == '__main__':
    for d in (SHARE, REPO, BLOBS, ARCHIVES, CONVERT):
        os.makedirs(d, exist_ok=True)
    host = os.environ.get('ARENA_HOST', '0.0.0.0')
    port = int(os.environ.get('ARENA_PORT', '8080'))
    srv = ThreadingHTTPServer((host, port), Handler)
    print('arena console listening on %s:%d' % (host, port), flush=True)
    srv.serve_forever()

