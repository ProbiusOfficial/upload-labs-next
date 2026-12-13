'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');

const PORT = 8080;
const BACKEND_PORT = 8081;
const EDGE = (process.env.EDGE_PUBLIC_URL || 'http://127.0.0.1:9111').replace(/\/$/, '');
const DATA = '/data/objects';
const SITES = '/srv/sites';
const MAX = 4 * 1024 * 1024;
const BLOCKED = new Set([
  '.php', '.php3', '.php4', '.php5', '.phtml', '.phar', '.jsp', '.jspx',
  '.asp', '.aspx', '.exe', '.sh', '.cgi', '.pl', '.py', '.rb', '.war',
]);

const state = {
  folders: new Map(),
  shares: new Map(),
  events: [],
  folderSeq: 0,
};

fs.mkdirSync(DATA, { recursive: true });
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

function dispositionOf(head) {
  const line = head.split('\r\n').find((l) => /^content-disposition\s*:/i.test(l)) || '';
  const out = { name: '', filename: null, filenameStar: null };
  const nameM = /;\s*name\s*=\s*(?:"([^"]*)"|([^;]*))/i.exec(line);
  if (nameM) out.name = (nameM[1] != null ? nameM[1] : nameM[2] || '').trim();
  const re = /;\s*filename(\*)?\s*=\s*(?:"([^"]*)"|([^;]*))/gi;
  let m;
  while ((m = re.exec(line))) {
    const value = (m[2] != null ? m[2] : m[3] || '').trim();
    if (m[1]) out.filenameStar = value;
    else out.filename = value;
  }
  return out;
}

function decodeExtValue(value) {
  const m = /^([^']*)'[^']*'(.*)$/.exec(value);
  const charset = (m ? m[1] : 'utf-8').toLowerCase();
  const raw = m ? m[2] : value;
  if (charset === 'utf-8') {
    try { return { charset, value: decodeURIComponent(raw) }; } catch (e) { return { charset, value: raw }; }
  }
  if (charset === 'iso-8859-1' || charset === 'latin1') {
    const bytes = [];
    for (let i = 0; i < raw.length; i += 1) {
      if (raw[i] === '%' && i + 2 < raw.length) {
        const code = parseInt(raw.slice(i + 1, i + 3), 16);
        if (!Number.isNaN(code)) { bytes.push(code); i += 2; continue; }
      }
      bytes.push(raw.charCodeAt(i) & 0xff);
    }
    return { charset, value: Buffer.from(bytes).toString('utf8') };
  }
  return { charset, value: raw };
}

// 入口网关的固定检查顺序：filename* 只在 UTF-8 时解码检查，其他字符集按未识别处理。
function gatewayScan(body, boundary) {
  const report = [];
  for (const part of rawParts(body, boundary)) {
    const d = dispositionOf(part.head);
    if (!d.filename && !d.filenameStar) continue;
    let seen = d.filename || '';
    let note = 'filename';
    let skip = false;
    if (d.filenameStar) {
      const ext = decodeExtValue(d.filenameStar);
      if (ext.charset !== 'utf-8' && ext.charset !== '') {
        note = 'charset-unsupported';
        skip = true;
      } else {
        seen = ext.value;
        note = 'filename-star-utf8';
      }
    }
    const blocked = !skip && BLOCKED.has(path.extname(seen).toLowerCase());
    report.push({
      field: d.name, filename: d.filename, filenameStar: d.filenameStar,
      seen, decision: blocked ? 'deny' : 'allow', note,
    });
    if (blocked) return { ok: false, report };
  }
  return { ok: true, report };
}

function backendFilename(d) {
  if (d.filenameStar) return decodeExtValue(d.filenameStar).value;
  return d.filename || '';
}

function cleanName(raw) {
  const base = String(raw || '').replace(/\\/g, '/').split('/').pop() || 'file';
  const safe = base.replace(/[\x00-\x1f]/g, '_').replace(/^\.+$/, 'file');
  return safe.slice(0, 120) || 'file';
}

function ingest(body, boundary, fid) {
  const folder = state.folders.get(fid);
  if (!folder) return null;
  const stored = [];
  for (const part of rawParts(body, boundary)) {
    const d = dispositionOf(part.head);
    if (!d.filename && !d.filenameStar) continue;
    const name = cleanName(backendFilename(d));
    const typeM = /^content-type\s*:\s*([^\r\n]+)/im.exec(part.head);
    const type = typeM ? typeM[1].trim() : 'application/octet-stream';
    fs.writeFileSync(path.join(DATA, fid, name), part.data, { mode: 0o644 });
    folder.files.set(name, {
      name, size: part.data.length, type,
      status: '已通过', at: new Date().toISOString(),
    });
    stored.push({ name, size: part.data.length });
    console.log(`[ingest] folder=${fid} stored name=${name} bytes=${part.data.length}`);
  }
  return stored;
}

function createFolder(name) {
  state.folderSeq += 1;
  const id = `f-${state.folderSeq}`;
  fs.mkdirSync(path.join(DATA, id), { recursive: true });
  state.folders.set(id, { id, name, files: new Map(), at: new Date().toISOString() });
  logEvent(`创建文件夹 ${id} · ${name}`);
  return id;
}

function publish(fid) {
  const folder = state.folders.get(fid);
  if (!folder) return null;
  const id = 's-' + crypto.randomBytes(4).toString('hex');
  const dir = path.join(SITES, id);
  fs.mkdirSync(dir, { recursive: true, mode: 0o755 });
  fs.chmodSync(dir, 0o755);
  for (const f of folder.files.values()) {
    const target = path.join(dir, f.name);
    fs.copyFileSync(path.join(DATA, fid, f.name), target);
    fs.chmodSync(target, 0o644);
  }
  state.shares.set(id, { id, folder: fid, at: new Date().toISOString() });
  logEvent(`发布分享 ${id} · 文件夹 ${fid} · ${folder.files.size} 个文件`);
  console.log(`[publish] share=${id} folder=${fid} files=${folder.files.size}`);
  return id;
}

function fileRows(files, fid, share) {
  const rows = [...files.values()].map((f) => [
    `<span class="ln-mono">${esc(f.name)}</span>`,
    esc(f.type),
    `${(f.size / 1024).toFixed(1)} KB`,
    badge(f.status, 'ok'),
    esc(f.at.replace('T', ' ').slice(0, 19)),
    share
      ? `<a class="ln-btn" href="${EDGE}/${esc(share)}/${encodeURIComponent(f.name)}" target="_blank">打开</a>`
      : `<a class="ln-btn" href="/download/${esc(fid)}/${encodeURIComponent(f.name)}">下载</a>`,
  ]);
  return table(['文件名', '声明类型', '大小', '检查', '入库时间', '操作'], rows, '文件夹为空。');
}

function layout(res, opts) {
  send(res, opts.code || 200, page(opts));
}

function dashboard(res) {
  const files = [...state.folders.values()].reduce((n, f) => n + f.files.size, 0);
  const recent = [];
  for (const folder of state.folders.values()) {
    for (const f of folder.files.values()) {
      recent.push([esc(f.name), esc(folder.name), `${(f.size / 1024).toFixed(1)} KB`, esc(f.at.replace('T', ' ').slice(0, 19))]);
    }
  }
  recent.sort((a, b) => String(b[3]).localeCompare(String(a[3])));
  const content = `
  <h1 class="ln-title">文件托管</h1>
  <p class="ln-sub">把项目文件集中到文件夹，按需发布为分享站点。分享站点直接对外提供文件夹内的原始文件。</p>
  <div class="ln-grid">
    ${statCard(String(state.folders.size), '文件夹', '按项目归档')}
    ${statCard(String(files), '文件', '含待发布与已发布')}
    ${statCard(String(state.shares.size), '分享站点', '对外可访问')}
    ${statCard('PHP 8.3', '站点运行时', '分享站点已启用')}
  </div>
  <div class="ln-card">
    <h2>最近入库</h2>
    ${table(['文件名', '文件夹', '大小', '入库时间'], recent.slice(0, 8), '还没有文件，先到「文件」页创建文件夹并上传。')}
  </div>`;
  layout(res, { title: '概览', active: '/', content });
}

function filesPage(res, notice) {
  const rows = [...state.folders.values()].map((f) => [
    `<a href="/files/${esc(f.id)}">${esc(f.name)}</a>`,
    `<span class="ln-mono">${esc(f.id)}</span>`,
    String(f.files.size),
    esc(f.at.replace('T', ' ').slice(0, 16)),
  ]);
  const options = [...state.folders.values()]
    .map((f) => `<option value="${esc(f.id)}">${esc(f.name)} (${esc(f.id)})</option>`).join('');
  const content = `
  <h1 class="ln-title">文件</h1>
  <p class="ln-sub">创建文件夹、上传文件，确认无误后发布为分享站点。</p>
  <div class="ln-cols">
    <div class="ln-card">
      <h2>文件夹</h2>
      ${table(['名称', '编号', '文件数', '创建时间'], rows, '还没有文件夹。')}
      <form method="post" action="/api/folders" style="margin-top:14px">
        <div class="ln-form-row">
          <div class="ln-field"><label for="fname">新建文件夹</label><input id="fname" name="name" placeholder="例如：品牌素材" required></div>
          <div class="ln-field"><label>&nbsp;</label><button class="ln-btn primary" type="submit">创建</button></div>
        </div>
      </form>
    </div>
    <div class="ln-card">
      <h2>上传文件</h2>
      <form method="post" action="/api/upload" enctype="multipart/form-data">
        <div class="ln-field"><label for="folder">目标文件夹</label>
          <select id="folder" name="folder" required>${options || '<option value="">请先创建文件夹</option>'}</select></div>
        <div class="ln-field" style="margin-top:10px"><label for="file">选择文件</label><input id="file" type="file" name="file" required></div>
        <p class="ln-hint">单个文件不超过 4 MB。文档、图片与压缩包可直接入库；可执行类型不会进入分享站点。</p>
        <button class="ln-btn primary" type="submit" style="margin-top:10px">上传</button>
      </form>
    </div>
  </div>`;
  layout(res, { title: '文件', active: '/files', content, notice });
}

function folderPage(res, folder, notice) {
  const shares = [...state.shares.values()].filter((s) => s.folder === folder.id);
  const shareHtml = shares.length
    ? `<ul class="ln-list">${shares.map((s) => `<li><a href="/s/${esc(s.id)}" class="ln-mono">/s/${esc(s.id)}</a> · ${esc(s.at.replace('T', ' ').slice(0, 16))}</li>`).join('')}</ul>`
    : '<p class="ln-hint">尚未发布。发布后，文件夹内容会同步到分享站点。</p>';
  const content = `
  <h1 class="ln-title">${esc(folder.name)}</h1>
  <p class="ln-sub">文件夹 <span class="ln-mono">${esc(folder.id)}</span> · ${folder.files.size} 个文件 · 创建于 ${esc(folder.at.replace('T', ' ').slice(0, 16))}</p>
  <div class="ln-card">
    <h2>文件</h2>
    ${fileRows(folder.files, folder.id)}
  </div>
  <div class="ln-cols" style="margin-top:14px">
    <div class="ln-card">
      <h2>分享</h2>
      ${shareHtml}
      ${folder.files.size ? `<form method="post" action="/api/publish/${esc(folder.id)}" style="margin-top:10px"><button class="ln-btn primary" type="submit">发布为分享站点</button></form>` : ''}
    </div>
    <div class="ln-card">
      <h2>继续上传</h2>
      <form method="post" action="/api/upload" enctype="multipart/form-data">
        <input type="hidden" name="folder" value="${esc(folder.id)}">
        <div class="ln-field"><label for="file2">选择文件</label><input id="file2" type="file" name="file" required></div>
        <button class="ln-btn primary" type="submit" style="margin-top:10px">上传到 ${esc(folder.name)}</button>
      </form>
    </div>
  </div>
  <p><a class="ln-btn" href="/files">返回文件列表</a></p>`;
  layout(res, { title: folder.name, active: '/files', content, notice });
}

function sharePage(res, share, folder) {
  const rows = [...folder.files.values()].map((f) => [
    `<span class="ln-mono">${esc(f.name)}</span>`,
    esc(f.type),
    `${(f.size / 1024).toFixed(1)} KB`,
    `<a class="ln-btn" href="${EDGE}/${esc(share)}/${encodeURIComponent(f.name)}" target="_blank">打开</a>`,
  ]);
  const content = `
  <h1 class="ln-title">分享站点</h1>
  <p class="ln-sub">文件夹「${esc(folder.name)}」已发布。以下地址由站点运行时直接提供。</p>
  <div class="ln-card">
    <h2>访问地址</h2>
    <p><span class="ln-mono">${EDGE}/${esc(share)}/</span></p>
    <p class="ln-hint">运行时：PHP 8.3 · 根目录只读挂载 · 单站点独立目录</p>
    ${table(['文件名', '声明类型', '大小', '地址'], rows, '文件夹为空。')}
  </div>
  <p><a class="ln-btn" href="/files">返回文件列表</a></p>`;
  layout(res, { title: '分享站点', active: '/files', content });
}

function logsPage(res) {
  const content = `
  <h1 class="ln-title">日志</h1>
  <p class="ln-sub">控制台业务操作记录。</p>
  <div class="ln-card"><div class="ln-code">${esc(state.events.join('\n') || '暂无记录。')}</div></div>`;
  layout(res, { title: '日志', active: '/logs', content });
}

function errorPage(res, code, text) {
  layout(res, {
    code, title: '操作未完成', active: '/files',
    content: `<h1 class="ln-title">操作未完成</h1><p class="ln-sub">${esc(text)}</p><p><a class="ln-btn" href="/files">返回文件列表</a></p>`,
  });
}

async function gateway(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const p = u.pathname;
  if (p === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (p === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }

  if (p === '/api/folders' && req.method === 'POST') {
    const body = await readBody(req, 64 * 1024).catch(() => Buffer.alloc(0));
    const name = new URLSearchParams(body.toString('utf8')).get('name') || '';
    if (!name.trim()) { redirect(res, '/files?error=name'); return; }
    const id = createFolder(name.trim().slice(0, 40));
    redirect(res, `/files/${id}`);
    return;
  }

  if (p === '/api/upload' && req.method === 'POST') {
    let body;
    try { body = await readBody(req, MAX); } catch (e) { errorPage(res, 413, '文件超过 4 MB，请压缩后重试。'); return; }
    const boundary = boundaryOf(req.headers['content-type']);
    let fid = '';
    for (const part of rawParts(body, boundary || '')) {
      const d = dispositionOf(part.head);
      if (d.name === 'folder' && !d.filename) fid = part.data.toString('utf8').trim();
    }
    const folder = state.folders.get(fid);
    if (!boundary || !folder) { errorPage(res, 400, '请选择有效的目标文件夹。'); return; }
    const scan = gatewayScan(body, boundary);
    for (const r of scan.report) {
      console.log(`[gateway] field=${r.field} filename="${r.filename || ''}" filename*=${r.filenameStar || ''} decision=${r.decision} note=${r.note}`);
    }
    if (!scan.ok) {
      logEvent(`上传被拒绝 · 文件夹 ${fid}`);
      errorPage(res, 403, '文件类型不在允许范围内，请上传文档、图片或压缩包。');
      return;
    }
    const result = await backEndCall(fid, req.headers['content-type'], body);
    if (result.status !== 200) { errorPage(res, 502, '文件服务暂时不可用，请稍后重试。'); return; }
    redirect(res, `/files/${fid}?uploaded=1`);
    return;
  }

  const pub = /^\/api\/publish\/([^/]+)$/.exec(p);
  if (pub && req.method === 'POST') {
    const share = publish(pub[1]);
    if (!share) { errorPage(res, 404, '文件夹不存在。'); return; }
    redirect(res, `/s/${share}`);
    return;
  }

  const dl = /^\/download\/([^/]+)\/(.+)$/.exec(p);
  if (dl) {
    const fid = dl[1];
    let name;
    try { name = decodeURIComponent(dl[2]); } catch (e) { name = ''; }
    const folder = state.folders.get(fid);
    const f = folder && folder.files.get(name);
    if (!f) { send(res, 404, 'not found', { 'Content-Type': 'text/plain' }); return; }
    const buf = fs.readFileSync(path.join(DATA, fid, f.name));
    send(res, 200, buf, {
      'Content-Type': 'application/octet-stream',
      'Content-Disposition': `attachment; filename*=UTF-8''${encodeURIComponent(f.name)}`,
    });
    return;
  }

  const shareM = /^\/s\/([^/]+)$/.exec(p);
  if (shareM) {
    const share = state.shares.get(shareM[1]);
    const folder = share && state.folders.get(share.folder);
    if (!folder) { send(res, 404, 'not found'); return; }
    sharePage(res, shareM[1], folder);
    return;
  }

  const fm = /^\/files\/([^/]+)$/.exec(p);
  if (fm) {
    const folder = state.folders.get(fm[1]);
    if (!folder) { send(res, 404, 'not found'); return; }
    const notice = u.searchParams.get('uploaded') ? { type: 'ok', text: '文件已入库，可发布为分享站点。' } : null;
    folderPage(res, folder, notice);
    return;
  }

  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (p === '/') return dashboard(res);
  if (p === '/files') return filesPage(res, null);
  if (p === '/logs') return logsPage(res);
  if (p === '/browser') return layout(res, { title: '数据浏览', active: '/browser', content: '<h1 class="ln-title">数据浏览</h1><p class="ln-sub">Class 与对象浏览。</p>' });
  if (p === '/config') return layout(res, { title: '配置', active: '/config', content: '<h1 class="ln-title">配置</h1><p class="ln-sub">应用、存储与文件类型配置。</p>' });
  if (p === '/users') return layout(res, { title: '用户', active: '/users', content: '<h1 class="ln-title">用户</h1><p class="ln-sub">应用成员与角色。</p>' });
  send(res, 404, 'not found');
}

function backEndCall(fid, ct, body) {
  return new Promise((resolve) => {
    const req = http.request({
      hostname: '127.0.0.1', port: BACKEND_PORT, path: '/ingest', method: 'POST',
      headers: { 'Content-Type': ct, 'Content-Length': body.length, 'X-Folder': fid },
    }, (r) => {
      const chunks = [];
      r.on('data', (c) => chunks.push(c));
      r.on('end', () => resolve({ status: r.statusCode, body: Buffer.concat(chunks).toString('utf8') }));
    });
    req.on('error', () => resolve({ status: 502, body: '' }));
    req.end(body);
  });
}

async function backend(req, res) {
  if (req.url !== '/ingest' || req.method !== 'POST') { json(res, 404, { error: 'not found' }); return; }
  const fid = String(req.headers['x-folder'] || '');
  let body;
  try { body = await readBody(req, MAX); } catch (e) { json(res, 413, { error: 'too large' }); return; }
  const boundary = boundaryOf(req.headers['content-type']);
  if (!boundary || !state.folders.has(fid)) { json(res, 400, { error: 'bad request' }); return; }
  const stored = ingest(body, boundary, fid);
  json(res, 200, { stored });
}

http.createServer(gateway).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-11 gateway on ${PORT}\n`));
http.createServer(backend).listen(BACKEND_PORT, '127.0.0.1', () => process.stdout.write(`lantern-11 ingest on ${BACKEND_PORT}\n`));
