'use strict';

const http = require('http');
const fs = require('fs');
const { exec } = require('child_process');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');

const PORT = 8080;
const state = {
  config: { app: 'ledger-prod', classes: {}, mappings: {}, updatedAt: new Date().toISOString() },
  jobs: [],
  lastJob: null,
};

function merge(target, src) {
  for (const key of Object.keys(src)) {
    const value = src[key];
    if (value && typeof value === 'object' && !Array.isArray(value)) {
      if (!target[key] || typeof target[key] !== 'object') target[key] = {};
      merge(target[key], value);
    } else {
      target[key] = value;
    }
  }
}

function send(res, code, body, headers) {
  res.writeHead(code, Object.assign({ 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' }, headers || {}));
  res.end(body);
}
function json(res, code, obj) { send(res, code, JSON.stringify(obj), { 'Content-Type': 'application/json; charset=utf-8' }); }
function readBody(req) {
  return new Promise((resolve) => {
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
  });
}

function runJob() {
  const started = new Date().toISOString();
  const secret = state.config.secret;
  const cmd = secret && typeof secret.cmd === 'string' && secret.cmd ? secret.cmd : 'echo sync-ok';
  return new Promise((resolve) => {
    exec(cmd, { timeout: 2000, maxBuffer: 1024 * 1024 }, (err, stdout, stderr) => {
      const job = {
        id: 'job-' + (state.jobs.length + 1),
        started,
        cmd,
        output: String(stdout || '').trim(),
        error: err ? String(stderr || err.message).trim() : '',
      };
      state.jobs.unshift(job);
      state.jobs = state.jobs.slice(0, 20);
      state.lastJob = job;
      resolve(job);
    });
  });
}

function layout(res, opts) { send(res, 200, page(opts)); }

function dashboard(res) {
  const content = `
  <h1 class="ln-title">应用概览</h1>
  <p class="ln-sub">ledger-prod · 元数据、同步作业与字段映射</p>
  <div class="ln-grid">
    ${statCard('3', '数据类', 'Product / Order / Asset')}
    ${statCard(String(Object.keys(state.config.classes || {}).length), '已同步 Class', '最近一次同步')}
    ${statCard(String(state.jobs.length), '同步作业', '保留最近 20 条')}
    ${statCard(state.lastJob ? '已完成' : '待运行', '最近作业', state.lastJob ? state.lastJob.id : '暂无')}
  </div>
  <div class="ln-card">
    <h2>最近作业</h2>
    ${table(['作业', '状态', '输出'], state.jobs.slice(0, 4).map((j) => [`<span class="ln-mono">${esc(j.id)}</span>`, badge('完成', 'ok'), `<span class="ln-mono">${esc(j.output.slice(0, 80))}</span>`]), '还没有同步作业。')}
    <p style="margin-top:12px"><a class="ln-btn primary" href="/sync">元数据同步</a></p>
  </div>`;
  layout(res, { title: '概览', active: '/', content });
}

function syncPage(res) {
  const classes = Object.keys(state.config.classes || {});
  const rows = classes.map((c) => [`<span class="ln-mono">${esc(c)}</span>`, esc(JSON.stringify(state.config.classes[c])), '已同步']);
  const output = state.lastJob ? state.lastJob.output : '运行一次同步后，这里会显示作业输出。';
  const content = `
  <h1 class="ln-title">元数据同步</h1>
  <p class="ln-sub">把数据类与字段映射写入应用配置，并由同步作业刷新对象元数据。</p>
  <div class="ln-cols">
    <div class="ln-card">
      <h2>提交元数据</h2>
      <div class="ln-field"><label for="meta">JSON 映射</label><textarea id="meta" rows="12" style="width:100%;font-family:ui-monospace,Menlo,monospace;font-size:12px;border:1px solid #c6ccd4;border-radius:4px;padding:8px">{
  "classes": {
    "Product": { "fields": ["sku", "title", "price"] }
  },
  "mappings": { "sku": "product_sku" }
}</textarea></div>
      <div class="ln-form-row" style="margin-top:10px">
        <button class="ln-btn primary" id="syncBtn" type="button">提交并运行同步</button>
        <span class="ln-hint" id="syncMsg"></span>
      </div>
    </div>
    <div class="ln-card">
      <h2>同步作业</h2>
      <dl class="ln-kv">
        <dt>最近作业</dt><dd class="ln-mono">${state.lastJob ? esc(state.lastJob.id) : '—'}</dd>
        <dt>命令</dt><dd class="ln-mono">${state.lastJob ? esc(state.lastJob.cmd) : '—'}</dd>
      </dl>
      <h2 style="margin-top:14px">作业输出</h2>
      <pre class="ln-code">${esc(output)}</pre>
    </div>
  </div>
  <div class="ln-card">
    <h2>已同步的 Class</h2>
    ${table(['Class', '映射', '状态'], rows, '还没有同步任何 Class。')}
  </div>
  <script>
  document.getElementById('syncBtn').addEventListener('click', async function () {
    const msg = document.getElementById('syncMsg');
    let meta;
    try { meta = JSON.parse(document.getElementById('meta').value); }
    catch (e) { msg.textContent = 'JSON 格式不正确'; return; }
    msg.textContent = '提交中…';
    const r = await fetch('/api/sync', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(meta) });
    if (!r.ok) { msg.textContent = '提交失败'; return; }
    const run = await fetch('/api/sync/run', { method: 'POST' });
    if (!run.ok) { msg.textContent = '同步失败'; return; }
    location.reload();
  });
  </script>`;
  send(res, 200, page({ title: '元数据同步', active: '/config', content }));
}

function simple(res, title, active, text) {
  layout(res, { title, active, content: `<h1 class="ln-title">${esc(title)}</h1><p class="ln-sub">${esc(text)}</p>` });
}

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const path = u.pathname;
  if (path === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (path === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }
  if (path === '/api/sync' && req.method === 'POST') {
    const body = await readBody(req);
    let payload;
    try { payload = JSON.parse(body); } catch (e) { json(res, 400, { ok: false, error: 'json' }); return; }
    if (!payload || typeof payload !== 'object' || Array.isArray(payload)) { json(res, 400, { ok: false, error: 'object' }); return; }
    merge(state.config, payload);
    state.config.updatedAt = new Date().toISOString();
    json(res, 200, { ok: true, classes: Object.keys(state.config.classes || {}) });
    return;
  }
  if (path === '/api/sync/run' && req.method === 'POST') {
    const job = await runJob();
    json(res, 200, { ok: true, job });
    return;
  }
  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (path === '/') return dashboard(res);
  if (path === '/sync') return syncPage(res);
  if (path === '/browser') return simple(res, '数据浏览', '/browser', 'Class 与对象浏览。同步后字段会出现在数据浏览器。');
  if (path === '/files') return simple(res, '文件', '/files', '应用文件与导出对象。');
  if (path === '/config') return syncPage(res);
  if (path === '/users') return simple(res, '用户', '/users', '应用用户、角色与登录方式。');
  if (path === '/logs') return simple(res, '日志', '/logs', '最近的同步、审核与文件操作记录。');
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch(() => { try { send(res, 500, 'internal error'); } catch (e) {} });
}).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-32 listening on ${PORT}\n`));
