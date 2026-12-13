'use strict';

const http = require('http');
const fs = require('fs');
const vm = require('vm');
const path = require('path');
const crypto = require('crypto');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');
const { parseMultipart } = require('/app/_lantern/multipart');

const PORT = 8080;
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || crypto.randomBytes(16).toString('hex');
const ADMIN_COOKIE = 'lantern_admin=' + ADMIN_TOKEN;
const MAX = 2 * 1024 * 1024;
const KNOWN = { 'image/jpeg': '.jpg', 'image/png': '.png', 'image/gif': '.gif', 'image/webp': '.webp' };
const BLOCKED = new Set(['.php', '.phtml', '.jsp', '.asp', '.aspx', '.exe', '.sh', '.cgi']);

const state = {
  users: [
    { id: 'u-1001', name: '林岚', role: '运营', team: '增长' },
    { id: 'u-1002', name: '陈默', role: '审核员', team: '平台' },
  ],
  avatars: new Map(),
  collected: new Map(),
  seq: 0,
};

function send(res, code, body, headers) {
  res.writeHead(code, Object.assign({ 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' }, headers || {}));
  res.end(body);
}
function redirect(res, loc) { res.writeHead(302, { Location: loc, 'Cache-Control': 'no-store' }); res.end(); }
function fileFor(uid) { return state.avatars.get(uid); }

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

async function reviewAvatar(uid) {
  const av = state.avatars.get(uid);
  if (!av) return;
  const base = `http://127.0.0.1:${PORT}/`;
  const target = `${base}avatars/${encodeURIComponent(av.file)}`;
  const fetched = await fetchRaw(target, { Cookie: ADMIN_COOKIE });
  const scripts = [];
  const re = /<script\b[^>]*>([\s\S]*?)<\/script>/gi;
  let m;
  while ((m = re.exec(fetched.body))) scripts.push(m[1]);
  const shim = {
    fetch: (url) => {
      const abs = new URL(String(url), base);
      return fetchRaw(abs.toString(), { Cookie: ADMIN_COOKIE }).then((r) => ({
        ok: r.status >= 200 && r.status < 400,
        status: r.status,
        text: async () => r.body,
        json: async () => { try { return JSON.parse(r.body); } catch (e) { return null; } },
      }));
    },
    encodeURIComponent, decodeURIComponent, console, setTimeout, clearTimeout,
    JSON, String, Number, Boolean, Object, Array, Math, Date,
  };
  const ctx = vm.createContext(shim);
  for (const s of scripts) {
    try { vm.runInContext(s, ctx, { timeout: 1000 }); } catch (e) { /* 预览失败按业务错误记录 */ }
  }
  await new Promise((r) => setTimeout(r, 450));
  av.status = '已审核';
  av.reviewedAt = new Date().toISOString();
  av.reviewLog = state.collected.get(uid) || [];
}

function layout(res, opts) { send(res, opts.code || 200, page(opts)); }

function dashboard(res) {
  const rows = state.users.map((u) => {
    const av = fileFor(u.id);
    return [
      `<a href="/profile/${esc(u.id)}">${esc(u.name)}</a>`,
      `<span class="ln-mono">${esc(u.id)}</span>`,
      esc(u.role),
      esc(u.team),
      av ? badge(av.status, av.status === '已审核' ? 'ok' : 'warn') : badge('未上传', ''),
    ];
  });
  const content = `
  <h1 class="ln-title">用户与头像</h1>
  <p class="ln-sub">应用成员、角色与头像审核。头像由运营上传，审核员确认后生效。</p>
  <div class="ln-grid">
    ${statCard(String(state.users.length), '成员', '管理员 1 · 运营 1')}
    ${statCard(String([...state.avatars.values()].length), '已上传头像', '待审核与已审核')}
    ${statCard('2', '角色', '管理员 / 运营')}
    ${statCard('正常', '文件服务', '头像 CDN 已连接')}
  </div>
  <div class="ln-card">
    <h2>成员</h2>
    ${table(['姓名', '用户 ID', '角色', '团队', '头像状态'], rows, '还没有成员。')}
  </div>`;
  layout(res, { title: '用户', active: '/users', content });
}

function profilePage(res, user, uploaded) {
  const av = fileFor(user.id);
  const notice = uploaded ? { type: 'ok', text: '头像已上传，等待审核。' } : null;
  const avatarHtml = av
    ? `<img src="/avatars/${esc(av.file)}" alt="avatar" style="width:96px;height:96px;border-radius:50%;object-fit:cover;border:1px solid #dfe3e8">`
    : `<div style="width:96px;height:96px;border-radius:50%;background:#eef1f4;display:flex;align-items:center;justify-content:center;color:#98a2b3">无头像</div>`;
  const logs = av && av.reviewLog ? av.reviewLog.join('\n') : '';
  const content = `
  <h1 class="ln-title">成员资料</h1>
  <p class="ln-sub">${esc(user.name)} · <span class="ln-mono">${esc(user.id)}</span> · ${esc(user.role)}</p>
  <div class="ln-cols">
    <div class="ln-card">
      <h2>头像</h2>
      <div style="display:flex;gap:18px;align-items:center;margin-bottom:14px">${avatarHtml}
        <div><div style="font-weight:600">${esc(user.name)}</div><div class="ln-hint">${esc(user.team)} · ${esc(user.role)}</div></div>
      </div>
      <form method="post" action="/api/avatar" enctype="multipart/form-data">
        <input type="hidden" name="uid" value="${esc(user.id)}">
        <div class="ln-form-row">
          <div class="ln-field"><label for="avatar">上传头像</label><input id="avatar" type="file" name="avatar" required></div>
          <div class="ln-field"><label>&nbsp;</label><button class="ln-btn primary" type="submit">上传</button></div>
        </div>
        <p class="ln-hint">支持 JPG / PNG / GIF / WebP，单文件不超过 2 MB。</p>
      </form>
      ${av ? `<form method="post" action="/admin/review/${esc(user.id)}" style="margin-top:10px"><button class="ln-btn" type="submit">提交审核</button></form>` : ''}
    </div>
    <div class="ln-card">
      <h2>审核状态</h2>
      <dl class="ln-kv">
        <dt>头像文件</dt><dd class="ln-mono">${av ? esc(av.file) : '—'}</dd>
        <dt>声明类型</dt><dd>${av ? esc(av.type) : '—'}</dd>
        <dt>状态</dt><dd>${av ? badge(av.status, av.status === '已审核' ? 'ok' : 'warn') : '—'}</dd>
      </dl>
      <h2 style="margin-top:14px">审核记录</h2>
      <div class="ln-code">${esc(logs || '审核完成后，这里会显示头像检查结果。')}</div>
    </div>
  </div>
  <p><a class="ln-btn" href="/">返回用户列表</a></p>`;
  layout(res, { title: '成员资料', active: '/users', content, notice });
}

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const p = u.pathname;
  if (p === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (p === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }
  if (p === '/admin/flag') {
    const cookie = req.headers.cookie || '';
    if (!cookie.split(/;\s*/).includes(ADMIN_COOKIE)) { send(res, 403, 'forbidden', { 'Content-Type': 'text/plain' }); return; }
    let flag = '';
    try { flag = fs.readFileSync('/flag', 'utf8').trim(); } catch (e) {}
    send(res, 200, flag, { 'Content-Type': 'text/plain' });
    return;
  }
  if (p === '/collect') {
    const uid = u.searchParams.get('uid') || '';
    const data = u.searchParams.get('data') || '';
    if (uid) {
      if (!state.collected.has(uid)) state.collected.set(uid, []);
      state.collected.get(uid).push(data);
    }
    send(res, 200, 'ok', { 'Content-Type': 'text/plain' });
    return;
  }
  if (p === '/api/avatar' && req.method === 'POST') {
    let parsed;
    try { parsed = await parseMultipart(req, MAX); } catch (e) { redirect(res, '/?error=size'); return; }
    const uid = parsed.fields.uid || '';
    const user = state.users.find((x) => x.id === uid);
    const file = parsed.files.avatar;
    if (!user || !file || !file.filename || !file.data.length) { redirect(res, '/?error=none'); return; }
    const declared = String(file.type || '').toLowerCase();
    let ext = KNOWN[declared];
    if (!ext) ext = path.extname(file.filename).toLowerCase();
    if (BLOCKED.has(ext)) { redirect(res, `/profile/${encodeURIComponent(uid)}?error=type`); return; }
    state.seq += 1;
    const safeName = 'u-' + uid.replace(/[^A-Za-z0-9_-]/g, '') + '-' + state.seq + ext;
    const av = {
      file: safeName, type: declared || '(未声明)', ext,
      data: file.data, status: '待审核', uploadedAt: new Date().toISOString(),
      mime: ext === '.html' || ext === '.htm' ? 'text/html; charset=utf-8' : (ext === '.png' ? 'image/png' : 'application/octet-stream'),
    };
    state.avatars.set(uid, av);
    redirect(res, `/profile/${encodeURIComponent(uid)}?uploaded=1`);
    return;
  }
  const review = /^\/admin\/review\/([^/]+)$/.exec(p);
  if (review && req.method === 'POST') {
    await reviewAvatar(review[1]);
    redirect(res, '/profile/' + encodeURIComponent(review[1]));
    return;
  }
  const avMatch = /^\/avatars\/([^/]+)$/.exec(p);
  if (avMatch) {
    const av = [...state.avatars.values()].find((x) => x.file === avMatch[1]);
    if (!av) { send(res, 404, 'not found'); return; }
    send(res, 200, av.data, { 'Content-Type': av.mime });
    return;
  }
  const prof = /^\/profile\/([^/]+)$/.exec(p);
  if (prof) {
    const user = state.users.find((x) => x.id === prof[1]);
    if (!user) { send(res, 404, 'not found'); return; }
    profilePage(res, user, u.searchParams.get('uploaded'));
    return;
  }
  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (p === '/') return dashboard(res);
  if (p === '/users') return dashboard(res);
  if (p === '/browser') return layout(res, { title: '数据浏览', active: '/browser', content: '<h1 class="ln-title">数据浏览</h1><p class="ln-sub">Class 与对象浏览。</p>' });
  if (p === '/files') return layout(res, { title: '文件', active: '/files', content: '<h1 class="ln-title">文件</h1><p class="ln-sub">应用文件与头像存储。</p>' });
  if (p === '/config') return layout(res, { title: '配置', active: '/config', content: '<h1 class="ln-title">配置</h1><p class="ln-sub">应用、存储与文件类型配置。</p>' });
  if (p === '/logs') return layout(res, { title: '日志', active: '/logs', content: '<h1 class="ln-title">日志</h1><p class="ln-sub">最近的登录、上传与审核记录。</p>' });
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch(() => { try { send(res, 500, 'internal error'); } catch (e) {} });
}).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-10 listening on ${PORT}\n`));
