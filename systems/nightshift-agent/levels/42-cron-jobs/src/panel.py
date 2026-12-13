# Nightshift Agent 42 定时任务 —— 主机巡检任务面板业务应用
import json
import os
import re
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DATA = os.environ.get('NIGHTSHIFT_DATA', '/data/nightshift')
TASKS = os.path.join(DATA, 'tasks')
REPORTS = os.path.join(DATA, 'reports')
AUDIT = os.path.join(DATA, 'audit.log')
DAEMON = 'cron（cronie）'

NAME_RE = re.compile(r'^[a-z0-9][a-z0-9-]{1,31}$')
FIELD_RE = re.compile(r'^[\d*/,\-]+$')


def esc(s):
    return (str(s).replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;').replace('"', '&quot;'))


def now_stamp():
    import datetime
    return datetime.datetime.now().strftime('%Y-%m-%d %H:%M')


def audit(action, detail):
    with open(AUDIT, 'a') as f:
        f.write('%s\t%s\t%s\n' % (now_stamp(), action, detail))


# ---------------- 数据 ----------------

def list_tasks():
    out = []
    if not os.path.isdir(TASKS):
        return out
    for f in sorted(os.listdir(TASKS), reverse=True):
        if f.endswith('.meta'):
            with open(os.path.join(TASKS, f)) as fh:
                m = json.load(fh)
            m['id'] = f[:-5]
            m['installed'] = os.path.exists(os.path.join(TASKS, m['id'] + '.cron'))
            out.append(m)
    return out


def load_task(tid):
    tid = os.path.basename(tid or '')
    p = os.path.join(TASKS, tid + '.meta')
    if not os.path.exists(p):
        return None
    with open(p) as fh:
        m = json.load(fh)
    m['id'] = tid
    m['installed'] = os.path.exists(os.path.join(TASKS, tid + '.cron'))
    return m


def save_task(m):
    with open(os.path.join(TASKS, m['id'] + '.meta'), 'w') as fh:
        json.dump({k: m[k] for k in ('name', 'schedule', 'command', 'created', 'enabled')}, fh)
    if m['enabled']:
        with open(os.path.join(TASKS, m['id'] + '.cron'), 'w') as fh:
            fh.write('SHELL=/bin/sh\n')
            fh.write('%s root %s\n' % (m['schedule'], m['command']))
    else:
        try:
            os.remove(os.path.join(TASKS, m['id'] + '.cron'))
        except FileNotFoundError:
            pass


def list_reports():
    if not os.path.isdir(REPORTS):
        return []
    out = []
    for f in sorted(os.listdir(REPORTS), reverse=True):
        p = os.path.join(REPORTS, f)
        out.append({'name': f, 'mtime': int(os.path.getmtime(p)), 'size': os.path.getsize(p)})
    return out


def validate(name, schedule, command):
    if not NAME_RE.match(name or ''):
        return '任务名只能包含小写字母、数字与连字符（2–32 位）。'
    fields = (schedule or '').split()
    if len(fields) != 5 or not all(FIELD_RE.match(f) and len(f) <= 12 for f in fields):
        return '触发周期需为五段式周期表达式（分 时 日 月 周）。'
    if not command or len(command) > 200 or '\n' in command or '\r' in command:
        return '巡检命令需为单行命令，不超过 200 字节。'
    return None


# ---------------- 页面 ----------------

def layout(title, crumbs, body):
    return '''<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>%s - Nightshift Agent</title>
<link rel="stylesheet" href="/_shell/nightshift.css"><script src="/_shell/nightshift.js" defer></script></head>
<body>
<div class="topbar">
  <a class="brand" href="/"><span class="mark"></span>Nightshift Agent<span class="edition">Node 7</span></a>
  <div class="spacer"></div>
  <input class="search" placeholder="搜索任务" oninput="filterRows()" id="q">
  <span class="user">ops</span>
</div>
<div class="frame">
  <nav class="side">
    <h3>调度</h3>
    <a class="tree-item current" href="/"><span class="ico">&#9200;</span>调度总览</a>
    <a class="tree-item" href="/tasks"><span class="ico">&#128203;</span>任务管理</a>
    <a class="tree-item" href="/tasks/upload"><span class="ico">&#8682;</span>导入任务配置</a>
    <h3>运行</h3>
    <a class="tree-item" href="/reports"><span class="ico">&#128196;</span>巡检报告</a>
    <a class="tree-item" href="/logs"><span class="ico">&#128221;</span>审计日志</a>
  </nav>
  <div class="main">
    <div class="crumbbar"><span class="crumbs">%s</span></div>
    <div class="content">%s</div>
    <div class="footer">Nightshift Agent Node 7 · 调度守护 %s</div>
  </div>
</div>
</body></html>''' % (esc(title), crumbs, body, DAEMON)


def page_index():
    tasks = list_tasks()
    reports = list_reports()
    enabled = sum(1 for t in tasks if t['enabled'])
    last = reports[0]['name'] if reports else '暂无'
    body = '''
<div class="card"><h2>节点概况</h2><div class="stats">
  <div class="stat"><div class="num">%d</div><div class="lbl">已登记任务</div></div>
  <div class="stat"><div class="num">%d</div><div class="lbl">启用中</div></div>
  <div class="stat"><div class="num">%d</div><div class="lbl">巡检报告</div></div>
  <div class="stat"><div class="num">&#10003;</div><div class="lbl">调度守护运行中</div></div>
</div></div>
<div class="card"><h2>调度说明</h2><div class="pad">任务由调度代理安装到节点调度守护，按周期触发执行；巡检输出写入报告目录，可在「巡检报告」下载。最新报告：<span class="mono">%s</span></div></div>
''' % (len(tasks), enabled, len(reports), esc(last))
    return layout('调度总览', '<a href="/">调度</a>', body)


def page_tasks():
    rows = ''
    for t in list_tasks():
        state = '<span class="pill ok">启用</span>' if t['enabled'] else '<span class="pill mute">停用</span>'
        installed = '<span class="pill ok">已安装</span>' if t['installed'] else '<span class="pill mute">未安装</span>'
        rows += ('<tr><td>%s</td><td class="mono">%s</td><td>%s</td><td>%s</td><td>%s</td>'
                 '<td><a href="/tasks/detail?id=%s">详情</a></td></tr>'
                 % (esc(t['name']), esc(t['schedule']), state, installed, esc(t['created']), t['id']))
    if not rows:
        rows = '<tr><td colspan="6"><div class="empty">暂无任务，新建或导入任务配置。</div></td></tr>'
    body = '''
<div class="toolbar" style="margin-bottom:14px">
  <a class="btn primary" href="/tasks/new">新建任务</a>
  <a class="btn" href="/tasks/upload">导入任务配置</a>
</div>
<div class="card"><h2>任务管理</h2>
<table class="grid"><thead><tr><th>任务名</th><th>触发周期</th><th>状态</th><th>调度安装</th><th>创建时间</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % rows
    return layout('任务管理', '<a href="/">调度</a><span class="sep">/</span>任务', body)


def page_task_new():
    body = '''
<div class="card"><h2>新建巡检任务</h2><div class="pad">
<form method="post" action="/tasks/new">
  <div class="form-row"><label>任务名</label><input type="text" name="name" placeholder="disk-patrol"></div>
  <div class="form-row"><label>触发周期（分 时 日 月 周）</label><input type="text" name="schedule" placeholder="* * * * *"></div>
  <div class="form-row"><label>巡检命令</label><input type="text" name="command" placeholder="/bin/sh -c 'echo ok > /data/nightshift/reports/disk-patrol.log'"></div>
  <p class="hint">任务保存后由调度代理安装到节点调度守护（以 root 身份执行），巡检输出请写入 <span class="mono">/data/nightshift/reports/&lt;任务名&gt;.log</span> 以便面板收录。</p>
  <button class="btn primary" type="submit">创建并安装</button>
</form></div></div>
'''
    return layout('新建任务', '<a href="/">调度</a><span class="sep">/</span><a href="/tasks">任务</a><span class="sep">/</span>新建', body)


def page_task_upload():
    body = '''
<div class="card"><h2>导入任务配置</h2><div class="pad">
<form method="post" action="/tasks/upload" enctype="multipart/form-data">
  <div class="form-row"><label>任务配置文件（.cron）</label>
    <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
    <span id="fname" class="hint">未选择文件</span>
    <input id="file" name="file" type="file" accept=".cron" style="display:none" onchange="fileChosen()"></div>
  </div>
  <p class="hint">配置文件为键值文本：<span class="mono">NAME=任务名</span>、<span class="mono">SCHEDULE=五段式周期</span>、<span class="mono">COMMAND=巡检命令</span>。导入即安装到节点调度守护。</p>
  <button class="btn primary" type="submit">导入并安装</button>
</form></div></div>
'''
    return layout('导入任务配置', '<a href="/">调度</a><span class="sep">/</span><a href="/tasks">任务</a><span class="sep">/</span>导入', body)


def page_task_detail(t):
    state = '启用' if t['enabled'] else '停用'
    btn = '停用任务' if t['enabled'] else '启用任务'
    body = '''
<div class="card"><h2>任务详情 · %s</h2><div class="pad">
<dl class="meta">
  <dt>触发周期</dt><dd class="mono">%s</dd>
  <dt>巡检命令</dt><dd class="mono">%s</dd>
  <dt>状态</dt><dd>%s</dd>
  <dt>创建时间</dt><dd>%s</dd>
  <dt>报告地址</dt><dd class="mono">/reports/%s.log</dd>
</dl>
<form method="post" action="/tasks/toggle" class="toolbar">
  <input type="hidden" name="id" value="%s">
  <button class="btn" type="submit">%s</button>
  <a class="btn" href="/tasks">返回列表</a>
</form>
</div></div>
''' % (esc(t['name']), esc(t['schedule']), esc(t['command']), state, esc(t['created']), esc(t['name']), t['id'], btn)
    return layout('任务详情', '<a href="/">调度</a><span class="sep">/</span><a href="/tasks">任务</a><span class="sep">/</span>详情', body)


def page_reports():
    rows = ''
    import datetime
    for r in list_reports():
        ts = datetime.datetime.fromtimestamp(r['mtime']).strftime('%Y-%m-%d %H:%M:%S')
        rows += ('<tr><td class="mono">%s</td><td>%s</td><td>%d B</td><td><a href="/reports/%s">下载</a></td></tr>'
                 % (esc(r['name']), ts, r['size'], esc(r['name'])))
    if not rows:
        rows = '<tr><td colspan="4"><div class="empty">暂无巡检报告，任务按周期执行后生成。</div></td></tr>'
    body = '''
<div class="card"><h2>巡检报告</h2>
<table class="grid"><thead><tr><th>报告</th><th>更新时间</th><th>大小</th><th>操作</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % rows
    return layout('巡检报告', '<a href="/">调度</a><span class="sep">/</span>报告', body)


def page_logs():
    rows = ''
    if os.path.exists(AUDIT):
        with open(AUDIT) as f:
            lines = f.read().strip().split('\n')
        for l in reversed(lines[-200:]):
            cols = l.split('\t')
            if len(cols) >= 3:
                rows += '<tr><td>%s</td><td>%s</td><td>%s</td></tr>' % (esc(cols[0]), esc(cols[1]), esc(cols[2]))
    if not rows:
        rows = '<tr><td colspan="3"><div class="empty">暂无审计记录。</div></td></tr>'
    body = '''
<div class="card"><h2>审计日志</h2>
<table class="grid"><thead><tr><th>时间</th><th>动作</th><th>详情</th></tr></thead>
<tbody>%s</tbody></table></div>
''' % rows
    return layout('审计日志', '<a href="/">调度</a><span class="sep">/</span>审计', body)


def err_page(status, title, msg):
    body = '<div class="card"><h2>%s</h2><div class="pad"><div class="notice err">%s</div><a class="btn" href="/">返回总览</a></div></div>' % (title, msg)
    return status, layout(title, '<a href="/">调度</a>', body), 'text/html; charset=utf-8', None


# ---------------- 处理 ----------------

def make_task(name, schedule, command):
    err = validate(name, schedule, command)
    if err:
        return None, err
    tid = re.sub(r'[^a-z0-9-]', '', name)
    if load_task(tid):
        return None, '同名任务已存在，请先停用或更换任务名。'
    m = {'id': tid, 'name': name, 'schedule': schedule, 'command': command,
         'created': now_stamp(), 'enabled': True}
    save_task(m)
    audit('安装任务', '%s（%s）' % (name, schedule))
    return m, None


def parse_kv_config(content):
    out = {}
    for line in content.split('\n'):
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        if '=' not in line:
            continue
        k, v = line.split('=', 1)
        out[k.strip().upper()] = v.strip()
    return out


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
        if length > 1024 * 1024:
            return None
        body = self.rfile.read(length)
        return parse_multipart(body, self.headers.get('Content-Type', ''))

    def do_GET(self):
        path, q = self._query()
        if path == '/':
            self._send(200, page_index())
        elif path == '/tasks':
            self._send(200, page_tasks())
        elif path == '/tasks/new':
            self._send(200, page_task_new())
        elif path == '/tasks/upload':
            self._send(200, page_task_upload())
        elif path == '/tasks/detail':
            t = load_task(q.get('id'))
            if t:
                self._send(200, page_task_detail(t))
            else:
                self._send(*err_page(404, '未找到任务', '该任务不存在或已被移除。'))
        elif path == '/reports':
            self._send(200, page_reports())
        elif path.startswith('/reports/'):
            name = os.path.basename(path[len('/reports/'):])
            fp = os.path.join(REPORTS, name)
            if os.path.isfile(fp):
                with open(fp, 'rb') as f:
                    self._send(200, f.read(), 'application/octet-stream')
            else:
                self._send(*err_page(404, '报告不存在', '该巡检报告不存在或尚未生成。'))
        elif path == '/logs':
            self._send(200, page_logs())
        elif path == '/_shell/nightshift.css':
            self._static('/app/_shell/nightshift.css', 'text/css')
        elif path == '/_shell/nightshift.js':
            self._static('/app/_shell/nightshift.js', 'text/javascript')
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
        if path == '/tasks/new':
            form = self._form()
            m, err = make_task(form.get('name', '').strip(), form.get('schedule', '').strip(), form.get('command', '').strip())
            if err:
                self._send(*err_page(400, '无法创建任务', esc(err)))
            else:
                self._send(303, '', location='/tasks/detail?id=%s' % m['id'])
        elif path == '/tasks/upload':
            pair = self._multipart()
            if not pair:
                self._send(*err_page(400, '导入失败', '未接收到任务配置文件。'))
                return
            fname, content = pair
            if not fname.endswith('.cron'):
                self._send(*err_page(400, '格式不支持', '仅接受 .cron 任务配置文件。'))
                return
            cfg = parse_kv_config(content.decode('utf-8', 'replace'))
            if not all(k in cfg for k in ('NAME', 'SCHEDULE', 'COMMAND')):
                self._send(*err_page(400, '配置无效', '配置文件需包含 NAME / SCHEDULE /COMMAND 三项。'))
                return
            m, err = make_task(cfg['NAME'], cfg['SCHEDULE'], cfg['COMMAND'])
            if err:
                self._send(*err_page(400, '无法创建任务', esc(err)))
            else:
                self._send(303, '', location='/tasks/detail?id=%s' % m['id'])
        elif path == '/tasks/toggle':
            form = self._form()
            t = load_task(form.get('id'))
            if not t:
                self._send(*err_page(404, '未找到任务', '该任务不存在或已被移除。'))
                return
            t['enabled'] = not t['enabled']
            save_task(t)
            audit('停用任务' if not t['enabled'] else '启用任务', t['name'])
            self._send(303, '', location='/tasks/detail?id=%s' % t['id'])
        else:
            self._send(*err_page(404, '页面不存在', '请求的地址不存在。'))


if __name__ == '__main__':
    os.makedirs(TASKS, exist_ok=True)
    os.makedirs(REPORTS, exist_ok=True)
    host = os.environ.get('NIGHTSHIFT_HOST', '0.0.0.0')
    port = int(os.environ.get('NIGHTSHIFT_PORT', '8080'))
    srv = ThreadingHTTPServer((host, port), Handler)
    print('nightshift-agent listening on %s:%d' % (host, port), flush=True)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    srv.serve_forever()
