'use strict';

const http = require('http');
const fs = require('fs');
const { URL } = require('url');
const { page, esc, statCard, badge, table } = require('/app/_lantern/lantern');
const { parseMultipart } = require('/app/_lantern/multipart');

const PORT = 8080;
const MAX = 2 * 1024 * 1024;
const state = { items: [], seq: 1000 };

function send(res, code, body, headers) {
  res.writeHead(code, Object.assign({ 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' }, headers || {}));
  res.end(body);
}
function json(res, code, obj) { send(res, code, JSON.stringify(obj), { 'Content-Type': 'application/json; charset=utf-8' }); }
function redirect(res, loc) { res.writeHead(302, { Location: loc, 'Cache-Control': 'no-store' }); res.end(); }

function resolveEntity(target) {
  let p = target.trim();
  if (p.startsWith('file://')) p = p.slice(7);
  else if (p.startsWith('file:')) p = p.slice(5);
  if (!p.startsWith('/')) return '';
  try { return fs.readFileSync(p, 'utf8').trim(); } catch (e) { return ''; }
}

// 解析 SVG 的尺寸与标题；开启实体会替换外部实体。
function parseSvg(buf, expand) {
  const raw = buf.toString('utf8');
  const entities = new Map();
  const defRe = /<!ENTITY\s+([A-Za-z_][\w.-]*)\s+SYSTEM\s+["']([^"']+)["']\s*>/g;
  let m;
  while ((m = defRe.exec(raw))) entities.set(m[1], m[2]);
  let text = raw;
  if (expand) {
    for (const [name, target] of entities) {
      const value = resolveEntity(target);
      text = text.split('&' + name + ';').join(value);
    }
  }
  const widthM = /<svg\b[^>]*\bwidth=["']([^"']+)["']/i.exec(raw);
  const heightM = /<svg\b[^>]*\bheight=["']([^"']+)["']/i.exec(raw);
  const titleM = /<title[^>]*>([\s\S]*?)<\/title>/i.exec(text);
  let title = titleM ? titleM[1].replace(/<[^>]*>/g, '').trim() : '';
  if (title.length > 300) title = title.slice(0, 300) + '…';
  return {
    width: widthM ? widthM[1] : '',
    height: heightM ? heightM[1] : '',
    title,
    entityCount: entities.size,
  };
}

function contentKind(name, type) {
  const lower = String(name || '').toLowerCase();
  const t = String(type || '').toLowerCase();
  if (lower.endsWith('.svg') || t.startsWith('image/svg+xml')) return 'svg';
  if (/\.(png|jpe?g|gif|webp)$/.test(lower) || /^image\/(png|jpeg|gif|webp)/.test(t)) return 'image';
  return '';
}

function layout(res, opts) { send(res, opts.code || 200, page(opts)); }

function gallery(res) {
  const rows = state.items.slice().reverse().map((it) => [
    `<span class="ln-mono">${esc(it.id)}</span>`,
    `<a href="/thumb/${esc(it.id)}">${esc(it.name)}</a>`,
    esc(it.kind),
    `${esc(it.width || '—')} × ${esc(it.height || '—')}`,
    badge(it.status, it.status === '已生成' ? 'ok' : 'warn'),
  ]);
  const content = `
  <h1 class="ln-title">缩略图生成</h1>
  <p class="ln-sub">上传原图，读取尺寸并进入缩略图队列。支持 SVG、PNG、JPEG、GIF、WebP。</p>
  <div class="ln-grid">
    ${statCard(String(state.items.length), '原图', '最近上传')}
    ${statCard(String(state.items.filter((i) => i.status === '已生成').length), '已生成缩略图', '队列完成')}
    ${statCard('2', '处理节点', 'ap-east-1')}
    ${statCard('正常', '队列状态', '无积压')}
  </div>
  <div class="ln-card">
    <h2>上传原图</h2>
    <form method="post" action="/api/thumb" enctype="multipart/form-data">
      <div class="ln-form-row">
        <div class="ln-field"><label for="image">图片文件</label><input id="image" type="file" name="image" required></div>
        <div class="ln-field"><label>&nbsp;</label><button class="ln-btn primary" type="submit">上传并生成</button></div>
      </div>
      <p class="ln-hint">服务端会读取图片尺寸并生成缩略图记录，单文件不超过 2 MB。</p>
    </form>
  </div>
  <div class="ln-card">
    <h2>处理记录</h2>
    ${table(['对象 ID', '文件', '类型', '尺寸', '状态'], rows, '还没有上传图片。')}
  </div>`;
  layout(res, { title: '缩略图生成', active: '/files', content });
}

function thumbPage(res, item) {
  const content = `
  <h1 class="ln-title">缩略图详情</h1>
  <p class="ln-sub"><span class="ln-mono">${esc(item.id)}</span> · ${esc(item.name)}</p>
  <div class="ln-cols">
    <div class="ln-card">
      <h2>处理结果</h2>
      <dl class="ln-kv">
        <dt>对象 ID</dt><dd class="ln-mono">${esc(item.id)}</dd>
        <dt>文件名</dt><dd>${esc(item.name)}</dd>
        <dt>类型</dt><dd>${esc(item.kind)}</dd>
        <dt>尺寸</dt><dd>${esc(item.width || '—')} × ${esc(item.height || '—')}</dd>
        <dt>标题</dt><dd>${esc(item.title || '—')}</dd>
        <dt>状态</dt><dd>${badge(item.status, 'ok')}</dd>
      </dl>
    </div>
    <div class="ln-card">
      <h2>缩略图</h2>
      <div class="ln-preview" style="display:flex;align-items:center;justify-content:center;min-height:160px">
        <span class="ln-hint">缩略图已进入 CDN 队列，稍后可在文件页查看。</span>
      </div>
      <p style="margin-top:12px"><a class="ln-btn" href="/raw/${esc(item.id)}" target="_blank" rel="noopener">打开原图</a></p>
    </div>
  </div>
  <p><a class="ln-btn" href="/">返回缩略图列表</a></p>`;
  layout(res, { title: '缩略图详情', active: '/files', content });
}

async function handle(req, res) {
  const u = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const path = u.pathname;
  if (path === '/_lantern/assets/lantern.css') {
    send(res, 200, fs.readFileSync('/app/_lantern/assets/lantern.css'), { 'Content-Type': 'text/css; charset=utf-8' });
    return;
  }
  if (path === '/healthz') { send(res, 200, 'ok', { 'Content-Type': 'text/plain' }); return; }
  if (path === '/api/thumb' && req.method === 'POST') {
    let parsed;
    try { parsed = await parseMultipart(req, MAX); } catch (e) { redirect(res, '/?error=size'); return; }
    const file = parsed.files.image;
    if (!file || !file.filename || !file.data.length) { redirect(res, '/?error=none'); return; }
    const kind = contentKind(file.filename, file.type);
    if (!kind) { redirect(res, '/?error=type'); return; }
    const expand = u.searchParams.get('safe') !== '1';
    let meta = { width: '', height: '', title: '', entityCount: 0 };
    if (kind === 'svg') meta = parseSvg(file.data, expand);
    else meta = { width: '—', height: '—', title: '', entityCount: 0 };
    state.seq += 1;
    const item = {
      id: 'img-' + state.seq,
      name: file.filename,
      kind,
      type: file.type,
      data: file.data,
      width: meta.width,
      height: meta.height,
      title: meta.title,
      entityCount: meta.entityCount,
      status: '已生成',
      createdAt: new Date().toISOString(),
    };
    state.items.push(item);
    redirect(res, '/thumb/' + encodeURIComponent(item.id));
    return;
  }
  const thumb = /^\/thumb\/([^/]+)$/.exec(path);
  if (thumb) {
    const item = state.items.find((i) => i.id === thumb[1]);
    if (!item) { send(res, 404, 'not found'); return; }
    thumbPage(res, item);
    return;
  }
  const raw = /^\/raw\/([^/]+)$/.exec(path);
  if (raw) {
    const item = state.items.find((i) => i.id === raw[1]);
    if (!item) { send(res, 404, 'not found'); return; }
    send(res, 200, item.data, { 'Content-Type': item.kind === 'svg' ? 'image/svg+xml' : (item.type || 'application/octet-stream') });
    return;
  }
  if (req.method !== 'GET') { send(res, 405, 'method not allowed'); return; }
  if (path === '/') return gallery(res);
  if (path === '/files') return gallery(res);
  if (path === '/browser') return layout(res, { title: '数据浏览', active: '/browser', content: '<h1 class="ln-title">数据浏览</h1><p class="ln-sub">Class 与对象浏览。</p>' });
  if (path === '/config') return layout(res, { title: '配置', active: '/config', content: '<h1 class="ln-title">配置</h1><p class="ln-sub">应用、存储与缩略图队列配置。</p>' });
  if (path === '/users') return layout(res, { title: '用户', active: '/users', content: '<h1 class="ln-title">用户</h1><p class="ln-sub">应用用户与角色。</p>' });
  if (path === '/logs') return layout(res, { title: '日志', active: '/logs', content: '<h1 class="ln-title">日志</h1><p class="ln-sub">缩略图作业与文件操作日志。</p>' });
  send(res, 404, 'not found');
}

http.createServer((req, res) => {
  handle(req, res).catch(() => { try { send(res, 500, 'internal error'); } catch (e) {} });
}).listen(PORT, '0.0.0.0', () => process.stdout.write(`lantern-44 listening on ${PORT}\n`));
