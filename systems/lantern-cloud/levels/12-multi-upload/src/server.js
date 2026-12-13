'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const { URL } = require('url');
const Busboy = require('busboy');
const content = require('@hapi/content');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');

const PORT = 8080;
const EDGE = (process.env.EDGE_PUBLIC_URL || 'http://127.0.0.1:9112').replace(/\/$/, '');
const SITES = '/srv/sites';
const MAX = 12 * 1024 * 1024;
const BLOCKED = new Set([
  '.php', '.php3', '.php4', '.php5', '.phtml', '.phar', '.jsp', '.jspx',
  '.asp', '.aspx', '.exe', '.sh', '.cgi', '.pl', '.py', '.rb', '.war',
]);

const state = { batches: new Map(), seq: 0, events: [] };
fs.mkdirSync(SITES, { recursive: true });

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
  return m ? (m[1] || m[2]).trim() : null;
}

function rawParts(body, boundary) {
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

function headerLine(head, name) {
  const prefix = name.toLowerCase() + ':';
  const line = head.split('\r\n').find((l) => l.toLowerCase().startsWith(prefix));
  return line ? line.slice(line.indexOf(':') + 1).trim() : '';
}

function cleanName(raw) {
  const base = String(raw || '').replace(/\\/g, '/').split('/').pop() || 'file';
  const safe = base.replace(/[\x00-\x1f]/g, '_').replace(/^\.+$/, 'file');
  return safe.slice(0, 120) || 'file';
}

// 面板预检固定为 busboy 1.6.0 语义：重复 filename 取第一个。
function frontCheck(body, boundary) {
  return new Promise((resolve) => {
    const bb = Busboy({
      headers: { 'content-type': `multipart/form-data; boundary=${boundary}` },
      limits: { fileSize: MAX, files: 20, fields: 10 },
    });
    const seen = [];
    let blocked = null;
    bb.on('file', (field, stream, info) => {
      const name = info.filename || '';
      seen.push({ field, filename: name });
      if (BLOCKED.has(path.extname(name).toLowerCase())) blocked = name;
      stream.resume();
    });
    bb.on('close', () => resolve({ ok: !blocked, seen, blocked }));
    bb.on('error', (e) => resolve({ ok: false, seen, blocked: null, error: e.message }));
    bb.end(body);
  });
}

// 入库固定为 @hapi/content 6.0.0 disposition 语义：重复 filename 取最后一个。
function ingestBatch(body, boundary) {
  const collected = [];
  for (const part of rawParts(body, boundary)) {
    const header = headerLine(part.head, 'content-disposition');
    if (!header) continue;
    let d;
    try { d = content.disposition(header); } catch (e) { continue; }
    const raw = d.filename || '';
    if (!raw) continue;
    const name = cleanName(raw);
    const typeM = /^content-type\s*:\s*([^\r\n]+)/im.exec(part.head);
    collected.push({ name, data: part.data, type: typeM ? typeM[1].trim() : 'application/octet-stream' });
  }
  if (!collected.length) return null;
  state.seq += 1;
  const id = `b-${state.seq}`;
  const dir = path.join(SITES, id);
  fs.mkdirSync(dir, { recursive: true, mode: 0o755 });
  fs.chmodSync(dir, 0o755);
  const files = [];
  for (const f of collected) {
    const target = path.join(dir, f.name);
    fs.writeFileSync(target, f.data, { mode: 0o644 });
    fs.chmodSync(target, 0o644);
    files.push({ name: f.name, size: f.data.length, type: f.type, url: `${EDGE}/${id}/${encodeURIComponent(f.name)}` });
    console.log(`[ingest] hapi filename=${f.name} stored=${f.name} bytes=${f.data.length}`);
  }
  const batch = { id, files, at: new Date().toISOString(), total: files.reduce((n, f) => n + f.size, 0) };
  state.batches.set(id, batch);
  logEvent(`批次 ${id} 已发布 · ${files.length} 个文件`);
  return batch;
}

function fileTable(files, withUrl) {
  const rows = files.map((f) => [
    `<span class="ln-mono">${esc(f.name)}</span>`,
    esc(f.type || 'application/octet-stream'),
    `${(f.size / 1024).toFixed(1)} KB`,
    withUrl ? `<a class="ln-btn" href="${esc(f.url)}" target="_blank">打开</a>` : badge('已发布', 'ok'),
  ]);
  return table(['文件名', '声明类型', '大小', withUrl ? '地址' : '状态'], rows, '批次为空。');
}

function layout(res, opts) { send(res, opts.code || 200, page(opts)); }

function dashboard(res) {
  const files = [...state.batches.values()].reduce((n, b) => n + b.files.length, 0);
  const rows = [...state.batches.values()].slice(-8).reverse().map((b) => [
    `<a href="/deployments/${esc(b.id)}" class="ln-mono">${esc(b.id)}</a>`,
    String(b.files.length),
    `${(b.total / 1024).toFixed(1)} KB`,
    esc(b.at.replace('T', ' ').slice(0, 19)),
  ]);
  const content = `
  <h1 class="ln-title">概览</h1>
  <p class="ln-sub">批量上传交付站点的素材文件，每个批次发布为一个独立目录。</p>
  <div class="ln-grid">
    ${statCard(String(state.batches.size), '批次', '按上传时间编号')}
    ${statCard(String(files), '文件', '已发布到站点')}
    ${statCard('PHP 8.3', '站点运行时', '交付节点已启用')}
    ${statCard('12 MB', '单批上限', '最多 20 个文件')}
  </div>
  <div class="ln-card">
    <h2>最近批次</h2>
    ${table(['批次', '文件数', '总大小', '发布时间'], rows, '还没有批次，先到「批量上传」页提交。')}
  </div>`;
  layout(res, { title: '概览', active: '/', content });
}

function batchPage(res, notice) {
  const options = '';
  const content = `
  <h1 class="ln-title">批量上传</h1>
  <p class="ln-sub">一次选择多个文件，提交后整批发布到交付站点。支持图片、文档与压缩包，单批不超过 12 MB。</p>
  <div class="ln-card">
    <h2>选择文件</h2>
    <form id="batch-form" method="post" action="/api/batch" enctype="multipart/form-data">
      <div class="ln-field"><label for="files">文件（可多选）</label><input id="files" type="file" name="files" multiple required></div>
      ${options}
      <button class="ln-btn primary" type="submit" style="margin-top:12px">上传并发布</button>
    </form>
    <p class="ln-hint">站点运行时：PHP 8.3。文件按原文件名发布到批次目录。</p>
    <div id="batch-result" class="ln-code" style="margin-top:12px">等待上传。</div>
  </div>
  <div class="ln-card" style="margin-top:14px">
    <h2>批次记录</h2>
    ${table(['批次', '文件数', '总大小', '发布时间'], [...state.batches.values()].slice(-6).reverse().map((b) => [
      `<a href="/deployments/${esc(b.id)}" class="ln-mono">${esc(b.id)}</a>`,
      String(b.files.length), `${(b.total / 1024).toFixed(1)} KB`,
      esc(b.at.replace('T', ' ').slice(0, 16)),
    ]), '还没有批次。')}
  </div>
  <script>
  (function () {
    function text(v) { return String(v == null ? '' : v); }
    function cell(tag, v) { var el = document.createElement(tag); el.textContent = text(v); return el; }
    var form = document.getElementById('batch-form');
    var out = document.getElementById('batch-result');
    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var box = new FormData(form);
      out.textContent = '正在上传并发布…';
      fetch('/api/batch', { method: 'POST', body: box }).then(function (r) {
        return r.json().then(function (data) { return { ok: r.ok, data: data }; });
      }).then(function (res) {
        if (!res.ok) { out.textContent = res.data.error || '上传失败，请重试。'; return; }
        out.textContent = '';
        var p = document.createElement('p');
        p.textContent = '批次 ' + res.data.batch + ' 已发布，共 ' + res.data.files.length + ' 个文件。';
        out.appendChild(p);
        var tbl = document.createElement('table');
        tbl.className = 'ln-table';
        var thead = document.createElement('thead');
        var hr = document.createElement('tr');
        ['文件名', '大小', '地址'].forEach(function (h) { hr.appendChild(cell('th', h)); });
        thead.appendChild(hr); tbl.appendChild(thead);
        var tbody = document.createElement('tbody');
        res.data.files.forEach(function (f) {
          var tr = document.createElement('tr');
          tr.appendChild(cell('td', f.name));
          tr.appendChild(cell('td', (f.size / 1024).toFixed(1) + ' KB'));
          var td = document.createElement('td');
          var a = document.createElement('a'); a.href = f.url; a.target = '_blank'; a.textContent = '打开';
          td.appendChild(a); tr.appendChild(td); tbody.appendChild(tr);
        });
        tbl.appendChild(tbody); out.appendChild(tbl);
      }).catch(function () { out.textContent = '网络错误，请稍后重试。'; });
    });
  })();
  </script>`;
  layout(res, { title: '批量上传', active: '/files', content, notice });
}

function deploymentPage(res, batch) {
  const content = `
  <h1 class="ln-title">批次 ${esc(batch.id)}</h1>
  <p class="ln-sub">发布于 ${esc(batch.at.replace('T', ' ').slice(0, 19))} · ${batch.files.length} 个文件 · ${(batch.total / 1024).toFixed(1)} KB</p>
  <div class="ln-card">
    <h2>文件</h2>
    ${fileTable(batch.files, true)}
  </div>
  <p><a class="ln-btn" href="/batch">返回批量上传</a></p>`;
  layout(res, { title: batch.id, active: '/files', content });
}

function logsPage(res) {
  const content = `
  <h1 class="ln-title">日志</h1>
  <p class="ln-sub">控制台业务操作记录。</p>
  <div class="ln-card"><div class="ln-code">${esc(state.events.join('\n') || '暂无记录。')}</div></div>`;
  layout(res, { title: '日志', active: '/logs', content });
}

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const p = u.pathname;
  if (p === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (p === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }

  if (p === '/api/batch' && req.method === 'POST') {
    let body;
    try { body = await readBody(req, MAX); } catch (e) { json(res, 413, { error: '本批文件超过 12 MB，请拆分后重试。' }); return; }
    const boundary = boundaryOf(req.headers['content-type']);
    if (!boundary) { json(res, 400, { error: '请求格式不正确。' }); return; }
    const front = await frontCheck(body, boundary);
    for (const s of front.seen) console.log(`[panel] busboy field=${s.field} filename=${s.filename}`);
    if (!front.ok) {
      console.log(`[panel] busboy decision=deny filename=${front.blocked || ''}`);
      logEvent('批次被拒绝 · 文件类型不符合发布要求');
      json(res, 403, { error: '文件类型不在允许范围内，请上传图片、文档或压缩包。' });
      return;
    }
    const batch = ingestBatch(body, boundary);
    if (!batch) { json(res, 400, { error: '没有可发布的文件。' }); return; }
    json(res, 200, { batch: batch.id, files: batch.files.map((f) => ({ name: f.name, size: f.size, url: f.url })) });
    return;
  }

  const dm = /^\/deployments\/([^/]+)$/.exec(p);
  if (dm) {
    const batch = state.batches.get(dm[1]);
    if (!batch) { send(res, 404, 'not found'); return; }
    deploymentPage(res, batch);
    return;
  }

  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (p === '/') return dashboard(res);
  if (p === '/batch') return batchPage(res);
  if (p === '/logs') return logsPage(res);
  if (p === '/files') return batchPage(res);
  if (p === '/browser') return layout(res, { title: '数据浏览', active: '/browser', content: '<h1 class="ln-title">数据浏览</h1><p class="ln-sub">Class 与对象浏览。</p>' });
  if (p === '/config') return layout(res, { title: '配置', active: '/config', content: '<h1 class="ln-title">配置</h1><p class="ln-sub">应用、存储与文件类型配置。</p>' });
  if (p === '/users') return layout(res, { title: '用户', active: '/users', content: '<h1 class="ln-title">用户</h1><p class="ln-sub">应用成员与角色。</p>' });
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch(() => { try { send(res, 500, 'internal error'); } catch (e) {} });
}).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-12 listening on ${PORT}\n`));
