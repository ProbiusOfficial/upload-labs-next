'use strict';

const path = require('path');
const fs = require('fs');

const NAV = [
  ['概览', '/'],
  ['数据浏览', '/browser'],
  ['文件', '/files'],
  ['配置', '/config'],
  ['用户', '/users'],
  ['日志', '/logs'],
];

function esc(v) {
  return String(v == null ? '' : v)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function page(opts) {
  const title = esc(opts.title || '控制台');
  const active = opts.active || '';
  const appName = esc(opts.app || 'ledger-prod');
  const user = esc(opts.user || 'ops@lantern');
  const notice = opts.notice
    ? `<div class="ln-notice ${esc(opts.notice.type || 'info')}">${opts.notice.html || esc(opts.notice.text)}</div>`
    : '';
  const nav = NAV.map(([label, href]) =>
    `<a class="ln-nav-item ${href === active ? 'active' : ''}" href="${href}"><span>${label}</span></a>`).join('');
  const content = opts.content || '';
  return `<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${title} · Lantern Cloud</title>
<link rel="stylesheet" href="/_lantern/assets/lantern.css">
</head>
<body>
<aside class="ln-sidebar">
  <div class="ln-brand"><span class="ln-mark">L</span><span>Lantern Cloud</span></div>
  <div class="ln-app">
    <div class="ln-app-label">当前应用</div>
    <select class="ln-app-select" aria-label="切换应用">
      <option>${appName}</option>
      <option>ledger-stage</option>
      <option>media-preview</option>
    </select>
  </div>
  <div class="ln-nav-label">应用</div>
  <nav class="ln-nav">${nav}</nav>
  <div class="ln-side-footer">Parse 兼容 API · v2.9<br><span class="ln-mono">region ap-east-1</span></div>
</aside>
<main class="ln-main">
  <header class="ln-topbar">
    <div class="ln-crumb"><span class="ln-mono">${appName}</span> / ${title}</div>
    <div class="ln-top-right">
      <span class="ln-pill">生产</span>
      <span class="ln-user">${user}</span>
    </div>
  </header>
  <section class="ln-content">
    ${notice}
    ${content}
    <footer class="ln-footer">Lantern Cloud 控制台 · 页面生成于 ${new Date().toISOString().replace('T', ' ').slice(0, 19)} UTC</footer>
  </section>
</main>
</body>
</html>`;
}

function layoutFile() {
  return fs.readFileSync(path.join(__dirname, 'assets', 'lantern.css'));
}

function statCard(number, label, hint) {
  return `<div class="ln-stat"><div class="ln-stat-n">${esc(number)}</div><div class="ln-stat-l">${esc(label)}</div>${hint ? `<div class="ln-stat-h">${esc(hint)}</div>` : ''}</div>`;
}

function badge(text, kind) {
  return `<span class="ln-badge ${esc(kind || '')}">${esc(text)}</span>`;
}

function table(headers, rows, emptyText) {
  const head = headers.map((h) => `<th>${esc(h)}</th>`).join('');
  const body = rows.length
    ? rows.map((r) => `<tr>${r.map((c) => `<td>${c}</td>`).join('')}</tr>`).join('')
    : `<tr><td class="ln-empty" colspan="${headers.length}">${esc(emptyText || '暂无数据')}</td></tr>`;
  return `<div class="ln-table-wrap"><table class="ln-table"><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table></div>`;
}

module.exports = { page, esc, statCard, badge, table, layoutFile };
