'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');

const PORT = 8080;
const EDGE = (process.env.EDGE_PUBLIC_URL || 'http://127.0.0.1:9113').replace(/\/$/, '');
const SITES = '/srv/sites';
const CHUNKS = '/data/chunks';
const MAX = 4 * 1024 * 1024;
const BLOCKED = new Set([
  '.php', '.php3', '.php4', '.php5', '.phtml', '.phar', '.jsp', '.jspx',
  '.asp', '.aspx', '.exe', '.sh', '.cgi', '.pl', '.py', '.rb', '.war',
]);

const state = { tasks: new Map(), seq: 0, events: [] };
fs.mkdirSync(SITES, { recursive: true });
fs.mkdirSync(CHUNKS, { recursive: true });

function logEvent(text) {
  const line = `[${new Date().toISOString().replace('T', ' ').slice(0, 19)}] ${text}`;
  state.events.unshift(line);
  if (state.events.length > 40) state.events.pop();
}

function send(res, code, body, headers) {
  res.writeHead(code, Object.assign({ 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' }, headers || {}));
  res.end(body);
}
function json(res, code, obj) {
  send(res, code, JSON.stringify(obj), { 'Content-Type': 'application/json; charset=utf-8' });
}
function redirect(res, loc) { res.writeHead(303, { Location: loc, 'Cache-Control': 'no-store' }); res.end(); }

function readBody(req, limit) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (c) => {
      size += c.length;
      if (size > limit) {
        reject(Object.assign(new Error('too large'), { code: 'size' }));
        req.destroy();
        return;
      }
      chunks.push(c);
    });
    req.on('end', () => resolve(Buffer.concat(chunks)));
    req.on('error', reject);
  });
}

function boundaryOf(ct) {
  const m = /boundary=(?:"([^"]+)"|([^;]+))/i.exec(ct || '');
  return m ? (m[1] || m[2]).trim() : '';
}

function rawParts(body, boundary) {
  if (!boundary) return [];
  const text = body.toString('latin1');
  const marker = '--' + boundary;
  const out = [];
  for (const part of text.split(marker).slice(1, -1)) {
    if (part.startsWith('--')) continue;
    const idx = part.indexOf('\r\n\r\n');
    if (idx < 0) continue;
    let data = part.slice(idx + 4);
    if (data.endsWith('\r\n')) data = data.slice(0, -2);
    out.push({ head: part.slice(0, idx), data: Buffer.from(data, 'latin1') });
  }
  return out;
}

function dispositionOf(head) {
  const line = head.split('\r\n').find((l) => /^content-disposition\s*:/i.test(l)) || '';
  const out = { name: '', filename: null };
  const nameM = /;\s*name\s*=\s*(?:"([^"]*)"|([^;]*))/i.exec(line);
  if (nameM) out.name = (nameM[1] != null ? nameM[1] : nameM[2] || '').trim();
  const fileM = /;\s*filename\s*=\s*(?:"([^"]*)"|([^;]*))/i.exec(line);
  if (fileM) out.filename = (fileM[1] != null ? fileM[1] : fileM[2] || '').trim();
  return out;
}

function cleanName(raw) {
  const base = String(raw || '').replace(/\\/g, '/').split('/').pop() || 'file';
  const safe = base.replace(/[\x00-\x1f]/g, '_').replace(/^\.+$/, 'file');
  return safe.slice(0, 120) || 'file';
}

function taskById(id) { return state.tasks.get(id); }

function taskPage(res, task, notice) {
  const done = task.chunks.size;
  const pct = Math.min(100, Math.round((done / task.total) * 100));
  const rows = [...task.chunks.values()].sort((a, b) => a.index - b.index).map((c) => [
    `<span class="ln-mono">${c.index}</span>`,
    `<span class="ln-mono">${esc(c.name)}</span>`,
    `${(c.size / 1024).toFixed(1)} KB`,
    `<span class="ln-mono">${esc(c.etag)}</span>`,
    esc(c.at.replace('T', ' ').slice(0, 19)),
  ]);
  const complete = done === task.total;
  const merged = task.merged;
  const content = `
  <h1 class="ln-title">分片任务 ${esc(task.id)}</h1>
  <p class="ln-sub">${esc(task.filename)} · ${task.total} 个分片 · 状态 ${esc(task.status)}</p>
  <div class="ln-card">
    <h2>进度</h2>
    <div style="height:10px;background:#eef1f4;border-radius:5px;overflow:hidden;margin:8px 0 6px">
      <div style="height:10px;width:${pct}%;background:#0c5582"></div>
    </div>
    <p class="ln-hint">已上传 ${done}/${task.total} 个分片（${pct}%）。分片按块号顺序合并，合并名以第 1 片的文件名为准。</p>
    ${complete && !merged ? `<form method="post" action="/api/tasks/${esc(task.id)}/merge" style="margin-top:10px"><button class="ln-btn primary" type="submit">合并并发布</button></form>` : ''}
    ${merged ? `<div class="ln-notice ok">已合并：<span class="ln-mono">${esc(merged.name)}</span> · <a href="${esc(merged.url)}" target="_blank">打开发布地址</a></div>` : ''}
  </div>
  <div class="ln-card" style="margin-top:14px">
    <h2>分片</h2>
    ${table(['块号', '文件名', '大小', 'ETag', '上传时间'], rows, '还没有分片。')}
  </div>
  <div class="ln-card" style="margin-top:14px">
    <h2>继续上传</h2>
    <form id="chunk-form" method="post" action="/api/tasks/${esc(task.id)}/chunks/0" enctype="multipart/form-data">
      <div class="ln-field"><label for="chunkfile">选择本地文件</label><input id="chunkfile" type="file" name="chunk" required></div>
      <p class="ln-hint">浏览器会按 1 MB 自动分片上传，已上传的块号会覆盖原内容。</p>
      <button class="ln-btn primary" type="submit" style="margin-top:10px">上传剩余分片</button>
      <div id="chunk-progress" class="ln-code" style="margin-top:10px">等待开始。</div>
    </form>
  </div>
  <p><a class="ln-btn" href="/tasks">返回任务列表</a></p>
  <script>
  (function () {
    var form = document.getElementById('chunk-form');
    var out = document.getElementById('chunk-progress');
    var total = ${task.total};
    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var input = document.getElementById('chunkfile');
      if (!input.files.length) { out.textContent = '请选择文件。'; return; }
      var file = input.files[0];
      var size = 1024 * 1024;
      var count = Math.max(1, Math.ceil(file.size / size));
      var n = 0;
      out.textContent = '准备上传 ' + count + ' 个分片…';
      function next() {
        if (n >= count || n >= total) { out.textContent = '分片上传完成，请刷新页面查看进度。'; return; }
        var blob = file.slice(n * size, Math.min((n + 1) * size, file.size));
        var fd = new FormData();
        fd.append('chunk', blob, file.name);
        fetch('/api/tasks/${esc(task.id)}/chunks/' + n, { method: 'POST', body: fd }).then(function (r) {
          if (!r.ok) { out.textContent = '第 ' + n + ' 片上传失败。'; return; }
          n += 1;
          out.textContent = '已上传 ' + n + '/' + Math.min(count, total) + ' 片…';
          next();
        }).catch(function () { out.textContent = '网络错误，已停止。'; });
      }
      next();
    });
  })();
  </script>`;
  layout(res, { title: '分片任务', active: '/files', content, notice });
}

function layout(res, opts) { send(res, opts.code || 200, page(opts)); }

function dashboard(res) {
  const tasks = [...state.tasks.values()];
  const chunks = tasks.reduce((n, t) => n + t.chunks.size, 0);
  const rows = tasks.slice(-8).reverse().map((t) => [
    `<a href="/tasks/${esc(t.id)}" class="ln-mono">${esc(t.id)}</a>`,
    esc(t.filename),
    `${t.chunks.size}/${t.total}`,
    badge(t.status, t.merged ? 'ok' : 'warn'),
    esc(t.at.replace('T', ' ').slice(0, 16)),
  ]);
  const content = `
  <h1 class="ln-title">大文件分片</h1>
  <p class="ln-sub">按 1 MB 分片上传大文件，断点续传后合并发布到交付站点。</p>
  <div class="ln-grid">
    ${statCard(String(tasks.length), '分片任务', '上传中与已合并')}
    ${statCard(String(chunks), '已上传分片', '含重传覆盖')}
    ${statCard('1 MB', '分片大小', '按块号顺序合并')}
    ${statCard('PHP 8.3', '站点运行时', '交付节点已启用')}
  </div>
  <div class="ln-card">
    <h2>任务</h2>
    ${table(['任务', '文件名', '分片', '状态', '创建时间'], rows, '还没有任务。')}
    <form method="post" action="/api/tasks" style="margin-top:14px">
      <div class="ln-form-row">
        <div class="ln-field"><label for="tname">文件名</label><input id="tname" name="filename" placeholder="例如：产品手册.pdf" required></div>
        <div class="ln-field"><label for="tnum">分片数</label><input id="tnum" name="total" type="number" min="1" max="20" value="1" required></div>
        <div class="ln-field"><label>&nbsp;</label><button class="ln-btn primary" type="submit">创建任务</button></div>
      </div>
    </form>
  </div>`;
  layout(res, { title: '概览', active: '/', content });
}

function tasksPage(res) {
  const rows = [...state.tasks.values()].slice().reverse().map((t) => [
    `<a href="/tasks/${esc(t.id)}" class="ln-mono">${esc(t.id)}</a>`,
    esc(t.filename),
    `${t.chunks.size}/${t.total}`,
    badge(t.status, t.merged ? 'ok' : 'warn'),
  ]);
  const content = `
  <h1 class="ln-title">任务</h1>
  <p class="ln-sub">所有分片任务与合并状态。</p>
  <div class="ln-card">${table(['任务', '文件名', '分片', '状态'], rows, '还没有任务。')}</div>`;
  layout(res, { title: '任务', active: '/files', content });
}

function logsPage(res) {
  const content = `
  <h1 class="ln-title">日志</h1>
  <p class="ln-sub">控制台业务操作记录。</p>
  <div class="ln-card"><div class="ln-code">${esc(state.events.join('\n') || '暂无记录。')}</div></div>`;
  layout(res, { title: '日志', active: '/logs', content });
}

function createTask(filename, total) {
  state.seq += 1;
  const id = `t-${state.seq}`;
  fs.mkdirSync(path.join(CHUNKS, id), { recursive: true });
  const task = {
    id, filename, total, chunks: new Map(), status: '上传中',
    merged: null, at: new Date().toISOString(),
  };
  state.tasks.set(id, task);
  logEvent(`创建分片任务 ${id} · ${filename} · ${total} 片`);
  return task;
}

function mergeTask(task) {
  const parts = [];
  for (let i = 0; i < task.total; i += 1) {
    const meta = task.chunks.get(i);
    if (!meta) return { error: '还有分片未上传。' };
    parts.push(fs.readFileSync(path.join(CHUNKS, task.id, String(i))));
  }
  const first = task.chunks.get(0);
  const name = cleanName((first && first.name) || task.filename);
  const dir = path.join(SITES, task.id);
  fs.mkdirSync(dir, { recursive: true, mode: 0o755 });
  fs.chmodSync(dir, 0o755);
  const target = path.join(dir, name);
  fs.writeFileSync(target, Buffer.concat(parts), { mode: 0o644 });
  fs.chmodSync(target, 0o644);
  const size = parts.reduce((n, b) => n + b.length, 0);
  task.status = '已合并';
  task.merged = { name, size, url: `${EDGE}/${task.id}/${encodeURIComponent(name)}` };
  logEvent(`合并任务 ${task.id} · ${name} · ${size} 字节`);
  console.log(`[merge] task=${task.id} name=${name} bytes=${size}`);
  return task;
}

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const p = u.pathname;

  if (p === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (p === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }

  if (p === '/api/tasks' && req.method === 'POST') {
    const body = await readBody(req, 64 * 1024).catch(() => Buffer.alloc(0));
    const form = new URLSearchParams(body.toString('utf8'));
    const filename = cleanName(form.get('filename') || '');
    const total = Number(form.get('total') || '0');
    if (!filename || BLOCKED.has(path.extname(filename).toLowerCase()) || !Number.isInteger(total) || total < 1 || total > 20) {
      send(res, 400, '请填写有效的文件名与分片数（1–20）。');
      return;
    }
    const task = createTask(filename, total);
    redirect(res, `/tasks/${task.id}`);
    return;
  }

  const chunkM = /^\/api\/tasks\/([^/]+)\/chunks\/(\d+)$/.exec(p);
  if (chunkM && req.method === 'POST') {
    const task = taskById(chunkM[1]);
    const n = Number(chunkM[2]);
    if (!task || !Number.isInteger(n) || n < 0 || n >= task.total) { json(res, 404, { error: '任务或块号不存在。' }); return; }
    let body;
    try { body = await readBody(req, MAX); } catch (e) { json(res, 413, { error: '分片超过 4 MB。' }); return; }
    const boundary = boundaryOf(req.headers['content-type']);
    const parts = rawParts(body, boundary);
    const names = [];
    let file = null;
    for (const part of parts) {
      const d = dispositionOf(part.head);
      if (!d.filename) continue;
      names.push(d.filename);
      if (d.name === 'chunk' && !file) file = { name: cleanName(d.filename), data: part.data };
    }
    console.log(`[ingest] gate-chunks=${req.headers['x-gate-parts'] || '?'} boundary=${boundary} parts=${parts.length} names=${names.join('|')} chunk=${n} name=${file ? file.name : ''}`);
    if (!file) { json(res, 400, { error: '没有找到分片内容。' }); return; }
    fs.writeFileSync(path.join(CHUNKS, task.id, String(n)), file.data, { mode: 0o644 });
    const etag = crypto.createHash('md5').update(file.data).digest('hex').slice(0, 16);
    task.chunks.set(n, { index: n, name: file.name, size: file.data.length, etag, at: new Date().toISOString() });
    if (task.status === '已合并') { task.status = '上传中'; task.merged = null; }
    logEvent(`任务 ${task.id} 上传第 ${n} 片 · ${file.name} · ${file.data.length} 字节`);
    json(res, 200, { chunk: n, name: file.name, size: file.data.length, etag });
    return;
  }

  const mergeM = /^\/api\/tasks\/([^/]+)\/merge$/.exec(p);
  if (mergeM && req.method === 'POST') {
    const task = taskById(mergeM[1]);
    if (!task) { send(res, 404, 'not found'); return; }
    const result = mergeTask(task);
    if (result.error) { send(res, 400, result.error); return; }
    redirect(res, `/tasks/${task.id}?merged=1`);
    return;
  }

  const dl = /^\/download\/([^/]+)\/(.+)$/.exec(p);
  if (dl) {
    let name;
    try { name = decodeURIComponent(dl[2]); } catch (e) { name = ''; }
    const task = taskById(dl[1]);
    const merged = task && task.merged;
    if (!merged || merged.name !== name) { send(res, 404, 'not found', { 'Content-Type': 'text/plain' }); return; }
    const buf = fs.readFileSync(path.join(SITES, task.id, merged.name));
    send(res, 200, buf, {
      'Content-Type': 'application/octet-stream',
      'Content-Disposition': `attachment; filename*=UTF-8''${encodeURIComponent(merged.name)}`,
    });
    return;
  }

  const tm = /^\/tasks\/([^/]+)$/.exec(p);
  if (tm) {
    const task = taskById(tm[1]);
    if (!task) { send(res, 404, 'not found'); return; }
    const notice = u.searchParams.get('merged') ? { type: 'ok', text: '分片已合并并发布。' } : null;
    taskPage(res, task, notice);
    return;
  }

  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (p === '/') return dashboard(res);
  if (p === '/tasks') return tasksPage(res);
  if (p === '/files') return tasksPage(res);
  if (p === '/logs') return logsPage(res);
  if (p === '/browser') return layout(res, { title: '数据浏览', active: '/browser', content: '<h1 class="ln-title">数据浏览</h1><p class="ln-sub">Class 与对象浏览。</p>' });
  if (p === '/config') return layout(res, { title: '配置', active: '/config', content: '<h1 class="ln-title">配置</h1><p class="ln-sub">应用、存储与文件类型配置。</p>' });
  if (p === '/users') return layout(res, { title: '用户', active: '/users', content: '<h1 class="ln-title">用户</h1><p class="ln-sub">应用成员与角色。</p>' });
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch(() => { try { send(res, 500, 'internal error'); } catch (e) {} });
}).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-13 listening on ${PORT}\n`));
