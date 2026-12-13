'use strict';

const http = require('http');
const fs = require('fs');
const vm = require('vm');
const crypto = require('crypto');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');
const { parseMultipart } = require('/app/_lantern/multipart');

const PORT = 8080;
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || crypto.randomBytes(16).toString('hex');
const ADMIN_COOKIE = 'lantern_admin=' + ADMIN_TOKEN;
const MAX_BYTES = 2 * 1024 * 1024;
const ALLOWED = new Set(['xml', 'xsd', 'rng', 'rdf', 'owl', 'mathml', 'json', 'yaml', 'yml', 'ini']);
const BLOCKED = new Set(['html', 'htm', 'js', 'mjs', 'svg', 'php', 'phtml', 'asp', 'aspx', 'jsp']);

const state = {
  configs: new Map(),
  collected: new Map(),
  seq: 1000,
  started: new Date().toISOString(),
};

function flag() {
  try { return fs.readFileSync('/flag', 'utf8').trim(); } catch (e) { return ''; }
}

function extOf(name) {
  const i = String(name).lastIndexOf('.');
  return i < 0 ? '' : String(name).slice(i + 1).toLowerCase();
}

function collectData(id, data) {
  if (!state.collected.has(id)) state.collected.set(id, []);
  state.collected.get(id).push(data);
}

function send(res, code, body, headers) {
  res.writeHead(code, Object.assign({ 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' }, headers || {}));
  res.end(body);
}

function sendJson(res, code, obj) {
  send(res, code, JSON.stringify(obj), { 'Content-Type': 'application/json; charset=utf-8' });
}

function redirect(res, location) {
  res.writeHead(302, { Location: location, 'Cache-Control': 'no-store' });
  res.end();
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (c) => {
      size += c.length;
      if (size > MAX_BYTES) { reject(Object.assign(new Error('too large'), { code: 'size' })); req.destroy(); return; }
      chunks.push(c);
    });
    req.on('end', () => resolve(Buffer.concat(chunks)));
    req.on('error', reject);
  });
}

function fetchRaw(url, headers) {
  return new Promise((resolve) => {
    const u = new URL(url);
    const req = http.request({ hostname: u.hostname, port: u.port, path: u.pathname + u.search, method: 'GET', headers: headers || {} }, (res) => {
      const chunks = [];
      res.on('data', (c) => chunks.push(c));
      res.on('end', () => resolve({ status: res.statusCode, body: Buffer.concat(chunks).toString('utf8') }));
    });
    req.on('error', () => resolve({ status: 0, body: '' }));
    req.setTimeout(1200, () => { req.destroy(); resolve({ status: 0, body: '' }); });
    req.end();
  });
}

async function runAdminPreview(id) {
  const cfg = state.configs.get(id);
  if (!cfg) return;
  const base = `http://127.0.0.1:${PORT}/`;
  const preview = await fetchRaw(`${base}preview/${encodeURIComponent(id)}`, { Cookie: ADMIN_COOKIE });
  const scripts = [];
  const re = /<script\b[^>]*>([\s\S]*?)<\/script>/gi;
  let m;
  while ((m = re.exec(preview.body))) scripts.push(m[1]);
  const shim = {
    fetch: (target) => {
      const abs = new URL(String(target), base);
      return fetchRaw(abs.toString(), { Cookie: ADMIN_COOKIE }).then((r) => ({
        ok: r.status >= 200 && r.status < 400,
        status: r.status,
        text: async () => r.body,
        json: async () => { try { return JSON.parse(r.body); } catch (e) { return null; } },
      }));
    },
    encodeURIComponent, decodeURIComponent, console,
    setTimeout, clearTimeout, JSON, String, Number, Boolean, Object, Array, Math, Date,
  };
  const ctx = vm.createContext(shim);
  for (const s of scripts) {
    try { vm.runInContext(s, ctx, { timeout: 1000 }); } catch (e) { /* 预览失败按业务错误记录 */ }
  }
  await new Promise((r) => setTimeout(r, 450));
  cfg.status = '已审核';
  cfg.reviewedAt = new Date().toISOString();
  cfg.reviewLog = state.collected.get(id) || [];
}

function shell(res, opts) {
  send(res, opts.code || 200, page(opts));
}

function navFor(active) { return active; }

function dashboard(res) {
  const configs = [...state.configs.values()].sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  const rows = configs.slice(0, 6).map((c) => [
    `<span class="ln-mono">${esc(c.id)}</span>`,
    esc(c.name),
    esc(c.className),
    badge(c.status, c.status === '已审核' ? 'ok' : 'warn'),
    esc(c.createdAt.slice(11, 19)),
  ]);
  const content = `
  <h1 class="ln-title">应用概览</h1>
  <p class="ln-sub">ledger-prod · 数据、文件与配置的集中管理</p>
  <div class="ln-grid">
    ${statCard('12', '数据类 (Class)', 'Product / Order / Asset')}
    ${statCard(String(configs.length), '配置导入', 'XML / XSD / JSON')}
    ${statCard('3', '存储桶', '公开读取 1 · 私有 2')}
    ${statCard('正常', 'API 状态', '最近 24 小时无错误')}
  </div>
  <div class="ln-cols">
    <div class="ln-card">
      <h2>最近导入的配置</h2>
      ${table(['对象 ID', '文件名', 'Class', '状态', '时间'], rows, '还没有导入配置。')}
      <p style="margin-top:12px"><a class="ln-btn primary" href="/config">导入配置</a></p>
    </div>
    <div class="ln-card">
      <h2>应用信息</h2>
      <dl class="ln-kv">
        <dt>App ID</dt><dd class="ln-mono">lantern-ledger-prod</dd>
        <dt>API 域名</dt><dd class="ln-mono">api.lantern.example</dd>
        <dt>区域</dt><dd>ap-east-1</dd>
        <dt>存储</dt><dd>2.4 GB / 10 GB</dd>
      </dl>
      <p class="ln-hint" style="margin-top:14px">配置导入用于同步数据类定义、字段校验和文件类型规则。提交后进入审核队列。</p>
    </div>
  </div>`;
  shell(res, { title: '概览', active: '/', content });
}

function configPage(res, uploaded) {
  const configs = [...state.configs.values()].sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  const rows = configs.map((c) => [
    `<span class="ln-mono">${esc(c.id)}</span>`,
    esc(c.name),
    esc(c.className),
    `${Math.max(1, Math.round(c.size / 1024))} KB`,
    badge(c.status, c.status === '已审核' ? 'ok' : 'warn'),
    `<span class="ln-actions"><a class="ln-btn small" href="/preview/${esc(c.id)}">预览</a><a class="ln-btn small" href="/review/${esc(c.id)}">审核结果</a><form method="post" action="/review/${esc(c.id)}" style="display:inline"><button class="ln-btn small primary" type="submit">提交审核</button></form></span>`,
  ]);
  const notice = uploaded
    ? { type: 'ok', text: '配置已导入并进入审核队列。' }
    : null;
  const content = `
  <h1 class="ln-title">配置导入</h1>
  <p class="ln-sub">同步数据类、字段校验与文件规则；支持 XML、XSD、RNG、JSON 与 INI。</p>
  <div class="ln-card">
    <h2>上传配置文件</h2>
    <form method="post" action="/api/config" enctype="multipart/form-data">
      <div class="ln-form-row">
        <div class="ln-field"><label for="app">目标应用</label><select id="app" name="app"><option>ledger-prod</option><option>ledger-stage</option></select></div>
        <div class="ln-field"><label for="class">数据类</label><input id="class" type="text" name="class" value="Product" required></div>
        <div class="ln-field"><label for="config">配置文件</label><input id="config" type="file" name="config" required></div>
        <div class="ln-field"><label>&nbsp;</label><button class="ln-btn primary" type="submit">导入并提交审核</button></div>
      </div>
      <p class="ln-hint">文件会保存为该应用的配置对象，并立即进入审核队列。单个文件不超过 2 MB。</p>
    </form>
  </div>
  <div class="ln-card">
    <h2>配置对象</h2>
    ${table(['对象 ID', '文件名', 'Class', '大小', '状态', '操作'], rows, '还没有导入配置。')}
  </div>`;
  shell(res, { title: '配置', active: '/config', content, notice });
}

function previewPage(res, cfg) {
  const raw = cfg.data.toString('utf8');
  const content = `
  <h1 class="ln-title">配置预览</h1>
  <p class="ln-sub"><span class="ln-mono">${esc(cfg.id)}</span> · ${esc(cfg.name)} · ${esc(cfg.className)}</p>
  <div class="ln-card">
    <h2>原始配置</h2>
    <div class="ln-preview">${raw}</div>
  </div>
  <p><a class="ln-btn" href="/config">返回配置列表</a></p>`;
  send(res, 200, page({ title: '配置预览', active: '/config', content }));
}

function reviewPage(res, cfg) {
  const logs = cfg.reviewLog || [];
  const content = `
  <h1 class="ln-title">审核结果</h1>
  <p class="ln-sub"><span class="ln-mono">${esc(cfg.id)}</span> · ${esc(cfg.name)}</p>
  <div class="ln-card">
    <h2>状态</h2>
    <dl class="ln-kv">
      <dt>配置对象</dt><dd class="ln-mono">${esc(cfg.id)}</dd>
      <dt>提交时间</dt><dd>${esc(cfg.createdAt.replace('T', ' ').slice(0, 19))}</dd>
      <dt>审核状态</dt><dd>${badge(cfg.status, cfg.status === '已审核' ? 'ok' : 'warn')}</dd>
      <dt>审核记录</dt><dd>${logs.length ? esc(logs.join('\n')) : '暂无记录'}</dd>
    </dl>
  </div>
  <div class="ln-card">
    <h2>审核备注</h2>
    <div class="ln-code">${logs.length ? esc(logs.join('\n')) : '审核完成后，这里会显示配置检查的输出。'}</div>
  </div>
  <p><a class="ln-btn" href="/config">返回配置列表</a></p>`;
  send(res, 200, page({ title: '审核结果', active: '/config', content }));
}

function browserPage(res) {
  const content = `
  <h1 class="ln-title">数据浏览</h1>
  <p class="ln-sub">浏览 Class、对象与字段；文件类对象可在“文件”页打开。</p>
  <div class="ln-card">
    <h2>Class 列表</h2>
    ${table(['Class', '对象数', '最近更新', '权限'], [
      ['<span class="ln-mono">Product</span>', '128', '刚刚', badge('公开读取', 'ok')],
      ['<span class="ln-mono">Order</span>', '64', '3 分钟前', badge('受保护', 'warn')],
      ['<span class="ln-mono">Asset</span>', String(state.configs.size + 3), '刚刚', badge('公开读取', 'ok')],
    ])}
  </div>`;
  shell(res, { title: '数据浏览', active: '/browser', content });
}

function filesPage(res) {
  const rows = [...state.configs.values()].map((c) => [
    `<span class="ln-mono">${esc(c.id)}</span>`, esc(c.name), `${c.size} B`,
    `<a href="/files/${esc(c.id)}/${encodeURIComponent(c.name)}">下载</a>`,
  ]);
  const content = `
  <h1 class="ln-title">文件</h1>
  <p class="ln-sub">应用文件与配置对象的存储视图。</p>
  <div class="ln-card">${table(['对象 ID', '文件名', '大小', '操作'], rows, '还没有文件。')}</div>`;
  shell(res, { title: '文件', active: '/files', content });
}

function simplePage(res, title, active, body) {
  shell(res, { title, active, content: `<h1 class="ln-title">${esc(title)}</h1><p class="ln-sub">${esc(body)}</p>` });
}

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const pathname = decodeURIComponent(u.pathname);

  if (pathname === '/_lantern/assets/lantern.css') {
    try { send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' }); } catch (e) { send(res, 404, 'not found'); }
    return;
  }
  if (pathname === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }
  if (pathname === '/admin/flag') {
    const cookie = req.headers.cookie || '';
    if (!cookie.split(/;\s*/).includes(ADMIN_COOKIE)) { send(res, 403, 'forbidden', { 'Content-Type': 'text/plain' }); return; }
    send(res, 200, flag(), { 'Content-Type': 'text/plain' });
    return;
  }
  if (pathname === '/collect') {
    const id = u.searchParams.get('id') || '';
    const data = u.searchParams.get('data') || '';
    if (id) collectData(id, data);
    send(res, 200, 'ok', { 'Content-Type': 'text/plain' });
    return;
  }
  if (pathname === '/api/config' && req.method === 'POST') {
    let parsed;
    try { parsed = await parseMultipart(req, MAX_BYTES); } catch (e) { redirect(res, '/config?error=size'); return; }
    const file = parsed.files.config;
    if (!file || !file.filename) { redirect(res, '/config?error=none'); return; }
    const ext = extOf(file.filename);
    if (BLOCKED.has(ext) || (!ALLOWED.has(ext) && ext !== '')) { redirect(res, '/config?error=type'); return; }
    if (!file.data.length) { redirect(res, '/config?error=empty'); return; }
    state.seq += 1;
    const id = 'cfg-' + state.seq;
    const className = (parsed.fields.class || 'Config').replace(/[^A-Za-z0-9_-]/g, '').slice(0, 40) || 'Config';
    const cfg = {
      id, name: file.filename, className,
      size: file.data.length, data: file.data,
      status: '待审核', createdAt: new Date().toISOString(),
    };
    state.configs.set(id, cfg);
    redirect(res, '/config?uploaded=' + encodeURIComponent(id));
    return;
  }
  const reviewMatch = /^\/review\/([^/]+)$/.exec(pathname);
  if (reviewMatch && req.method === 'POST') {
    const id = reviewMatch[1];
    if (state.configs.has(id)) await runAdminPreview(id);
    redirect(res, '/review/' + encodeURIComponent(id));
    return;
  }
  if (reviewMatch) {
    const cfg = state.configs.get(reviewMatch[1]);
    if (!cfg) { send(res, 404, 'not found'); return; }
    reviewPage(res, cfg);
    return;
  }
  const previewMatch = /^\/preview\/([^/]+)$/.exec(pathname);
  if (previewMatch) {
    const cfg = state.configs.get(previewMatch[1]);
    if (!cfg) { send(res, 404, 'not found'); return; }
    previewPage(res, cfg);
    return;
  }
  const fileMatch = /^\/files\/([^/]+)\/(.+)$/.exec(pathname);
  if (fileMatch) {
    const cfg = state.configs.get(fileMatch[1]);
    if (!cfg) { send(res, 404, 'not found'); return; }
    send(res, 200, cfg.data, { 'Content-Type': 'application/octet-stream', 'Content-Disposition': `attachment; filename="${encodeURIComponent(cfg.name)}"` });
    return;
  }
  if (req.method !== 'GET' && req.method !== 'HEAD') { send(res, 405, 'method not allowed'); return; }
  if (pathname === '/') return dashboard(res);
  if (pathname === '/config') return configPage(res, u.searchParams.get('uploaded'));
  if (pathname === '/browser') return browserPage(res);
  if (pathname === '/files') return filesPage(res);
  if (pathname === '/users') return simplePage(res, '用户', '/users', '应用用户、角色与登录方式。当前应用有 3 个管理员、1 个只读账号。');
  if (pathname === '/logs') return simplePage(res, '日志', '/logs', '最近 24 小时的 API 请求、文件操作与配置审核记录。');
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch((e) => {
    try { send(res, 500, 'internal error'); } catch (err) { /* ignore */ }
  });
}).listen(PORT, '0.0.0.0', () => {
  process.stdout.write(`lantern-08 listening on ${PORT}\n`);
});
