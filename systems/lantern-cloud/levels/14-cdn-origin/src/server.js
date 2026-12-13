'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');

const PORT = 8080;
const CDN = (process.env.CDN_PUBLIC_URL || 'http://127.0.0.1:9214').replace(/\/$/, '');
const CACHE = '/srv/cache';
const MAX = 4 * 1024 * 1024;
const BLOCKED = new Set([
  '.php', '.php3', '.php4', '.php5', '.phtml', '.phar', '.jsp', '.jspx',
  '.asp', '.aspx', '.exe', '.sh', '.cgi', '.pl', '.py', '.rb', '.war',
]);

const state = { assets: new Map(), seq: 0, events: [], refreshes: 0 };

function logEvent(text) {
  const line = `[${new Date().toISOString().replace('T', ' ').slice(0, 19)}] ${text}`;
  state.events.unshift(line);
  if (state.events.length > 40) state.events.pop();
}

function send(res, code, body, headers) {
  res.writeHead(code, Object.assign({ 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' }, headers || {}));
  res.end(body);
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

function cacheKey(asset) {
  return crypto.createHash('md5').update(`${asset.id}/${asset.name}/v${asset.version}`).digest('hex').slice(0, 12);
}

function cdnUrl(asset) {
  return `${CDN}/cdn/${asset.id}/${encodeURIComponent(asset.name)}?v=${asset.version}`;
}

function layout(res, opts) { send(res, opts.code || 200, page(opts)); }

function dashboard(res) {
  const assets = [...state.assets.values()];
  const hits = assets.reduce((n, a) => n + a.hits, 0);
  const rows = assets.slice(-10).reverse().map((a) => [
    `<a href="/assets/${esc(a.id)}" class="ln-mono">${esc(a.id)}</a>`,
    esc(a.name),
    `${(a.size / 1024).toFixed(1)} KB`,
    String(a.hits),
    esc(a.at.replace('T', ' ').slice(0, 16)),
  ]);
  const content = `
  <h1 class="ln-title">CDN 回源</h1>
  <p class="ln-sub">静态资产上传后由 CDN 节点直接提供；源站记录缓存键、代次与命中次数。</p>
  <div class="ln-grid">
    ${statCard(String(assets.length), '资产', '已发布到 CDN')}
    ${statCard(String(hits), '命中次数', '按资产累计')}
    ${statCard(String(state.refreshes), '刷新操作', '更新缓存键')}
    ${statCard('edge-01', '边缘节点', '静态回源')}
  </div>
  <div class="ln-card">
    <h2>最近资产</h2>
    ${table(['编号', '文件名', '大小', '命中', '上传时间'], rows, '还没有资产。')}
    <form method="post" action="/api/assets" enctype="multipart/form-data" style="margin-top:14px">
      <div class="ln-field"><label for="file">上传静态资产</label><input id="file" type="file" name="file" required></div>
      <p class="ln-hint">支持图片、文档与压缩包，单个文件不超过 4 MB；脚本类型不会进入 CDN。</p>
      <button class="ln-btn primary" type="submit" style="margin-top:10px">上传</button>
    </form>
    <form method="post" action="/api/cache/clear" style="margin-top:10px">
      <button class="ln-btn" type="submit">清空 CDN 缓存</button>
    </form>
  </div>`;
  layout(res, { title: '概览', active: '/', content });
}

function assetPage(res, asset, notice) {
  const content = `
  <h1 class="ln-title">${esc(asset.name)}</h1>
  <p class="ln-sub">资产 <span class="ln-mono">${esc(asset.id)}</span> · ${(asset.size / 1024).toFixed(1)} KB · 代次 v${asset.version}</p>
  <div class="ln-cols">
    <div class="ln-card">
      <h2>CDN 地址</h2>
      <p><a class="ln-mono" href="${esc(cdnUrl(asset))}" target="_blank">${esc(cdnUrl(asset))}</a></p>
      <dl class="ln-kv">
        <dt>缓存键</dt><dd class="ln-mono">${esc(asset.key)}</dd>
        <dt>命中次数</dt><dd>${asset.hits}</dd>
        <dt>声明类型</dt><dd>${esc(asset.type)}</dd>
        <dt>上传时间</dt><dd>${esc(asset.at.replace('T', ' ').slice(0, 19))}</dd>
      </dl>
      <form method="post" action="/api/assets/${esc(asset.id)}/refresh" style="margin-top:12px">
        <button class="ln-btn primary" type="submit">刷新缓存</button>
      </form>
      <p class="ln-hint">刷新会更新缓存键与代次，CDN 地址追加新的版本参数。</p>
    </div>
    <div class="ln-card">
      <h2>源站预览</h2>
      <p class="ln-hint">源站只允许访问资产管理目录内的文件。</p>
      <p><a class="ln-btn" href="/cdn/${esc(asset.id)}/${encodeURIComponent(asset.name)}" target="_blank">打开源站副本</a></p>
      <p><a class="ln-btn" href="/download/${esc(asset.id)}/${encodeURIComponent(asset.name)}">下载原始文件</a></p>
      <h2 style="margin-top:14px">缓存状态</h2>
      <p>${badge('已缓存', 'ok')} · 代次 v${asset.version}</p>
    </div>
  </div>
  <p><a class="ln-btn" href="/">返回概览</a></p>`;
  layout(res, { title: asset.name, active: '/files', content, notice });
}

function logsPage(res) {
  const content = `
  <h1 class="ln-title">日志</h1>
  <p class="ln-sub">控制台业务操作记录。</p>
  <div class="ln-card"><div class="ln-code">${esc(state.events.join('\n') || '暂无记录。')}</div></div>`;
  layout(res, { title: '日志', active: '/logs', content });
}

function assetById(id) { return state.assets.get(id); }

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const p = u.pathname;

  if (p === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (p === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }

  if (p === '/api/assets' && req.method === 'POST') {
    let body;
    try { body = await readBody(req, MAX); } catch (e) { send(res, 413, '文件超过 4 MB。'); return; }
    const boundary = boundaryOf(req.headers['content-type']);
    let file = null;
    for (const part of rawParts(body, boundary)) {
      const d = dispositionOf(part.head);
      if (d.name === 'file' && d.filename) { file = { name: cleanName(d.filename), data: part.data, type: (/(?:^|\r\n)content-type\s*:\s*([^\r\n]+)/i.exec(part.head) || [])[1] || 'application/octet-stream' }; break; }
    }
    if (!file) { send(res, 400, '请选择要上传的文件。'); return; }
    if (BLOCKED.has(path.extname(file.name).toLowerCase())) { send(res, 403, '文件类型不在允许范围内，请上传图片、文档或压缩包。'); return; }
    state.seq += 1;
    const id = `a-${state.seq}`;
    const dir = path.join(CACHE, id);
    fs.mkdirSync(dir, { recursive: true, mode: 0o755 });
    fs.writeFileSync(path.join(dir, file.name), file.data, { mode: 0o644 });
    const asset = {
      id, name: file.name, size: file.data.length, type: file.type.trim(),
      version: 1, hits: 0, at: new Date().toISOString(),
    };
    asset.key = cacheKey(asset);
    state.assets.set(id, asset);
    logEvent(`上传资产 ${id} · ${file.name} · ${file.data.length} 字节`);
    redirect(res, `/assets/${id}`);
    return;
  }

  const refreshM = /^\/api\/assets\/([^/]+)\/refresh$/.exec(p);
  if (refreshM && req.method === 'POST') {
    const asset = assetById(refreshM[1]);
    if (!asset) { send(res, 404, 'not found'); return; }
    asset.version += 1;
    asset.key = cacheKey(asset);
    state.refreshes += 1;
    fs.utimesSync(path.join(CACHE, asset.id, asset.name), new Date(), new Date());
    logEvent(`刷新缓存 ${asset.id} · v${asset.version}`);
    redirect(res, `/assets/${asset.id}`);
    return;
  }

  if (p === '/api/cache/clear' && req.method === 'POST') {
    for (const asset of state.assets.values()) {
      try { fs.unlinkSync(path.join(CACHE, asset.id, asset.name)); } catch (e) {}
    }
    state.assets.clear();
    state.refreshes = 0;
    logEvent('清空 CDN 缓存');
    redirect(res, '/');
    return;
  }

  if (p === '/cdn/hit') {
    const uri = String(req.headers['x-original-uri'] || u.searchParams.get('uri') || '');
    const m = /^\/cdn\/([^/?#]+)\/([^/?#]+)/.exec(uri);
    if (m) {
      const asset = assetById(m[1]);
      if (asset && asset.name === decodeURIComponent(m[2])) asset.hits += 1;
    }
    send(res, 204, '', { 'Content-Type': 'text/plain' });
    return;
  }

  const dl = /^\/download\/([^/]+)\/([^/]+)$/.exec(p);
  if (dl) {
    const asset = assetById(dl[1]);
    if (!asset || asset.name !== decodeURIComponent(dl[2])) { send(res, 404, 'not found', { 'Content-Type': 'text/plain' }); return; }
    const buf = fs.readFileSync(path.join(CACHE, asset.id, asset.name));
    send(res, 200, buf, {
      'Content-Type': 'application/octet-stream',
      'Content-Disposition': `attachment; filename*=UTF-8''${encodeURIComponent(asset.name)}`,
    });
    return;
  }

  const backendCdn = /^\/cdn\/([^/]+)\/([^/]+)$/.exec(p);
  if (backendCdn) {
    const asset = assetById(backendCdn[1]);
    let name = '';
    try { name = decodeURIComponent(backendCdn[2]); } catch (e) {}
    if (!asset || asset.name !== name) { send(res, 404, 'not found', { 'Content-Type': 'text/plain' }); return; }
    const buf = fs.readFileSync(path.join(CACHE, asset.id, asset.name));
    send(res, 200, buf, { 'Content-Type': asset.type || 'application/octet-stream' });
    return;
  }

  const am = /^\/assets\/([^/]+)$/.exec(p);
  if (am) {
    const asset = assetById(am[1]);
    if (!asset) { send(res, 404, 'not found'); return; }
    assetPage(res, asset, null);
    return;
  }

  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (p === '/') return dashboard(res);
  if (p === '/files') return dashboard(res);
  if (p === '/logs') return logsPage(res);
  if (p === '/browser') return layout(res, { title: '数据浏览', active: '/browser', content: '<h1 class="ln-title">数据浏览</h1><p class="ln-sub">Class 与对象浏览。</p>' });
  if (p === '/config') return layout(res, { title: '配置', active: '/config', content: '<h1 class="ln-title">配置</h1><p class="ln-sub">CDN 域名、缓存与回源设置。</p>' });
  if (p === '/users') return layout(res, { title: '用户', active: '/users', content: '<h1 class="ln-title">用户</h1><p class="ln-sub">应用成员与角色。</p>' });
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch(() => { try { send(res, 500, 'internal error'); } catch (e) {} });
}).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-14 listening on ${PORT}\n`));
