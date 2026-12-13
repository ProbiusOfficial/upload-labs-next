<?php
/**
 * Folio CMS · 素材秒传
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['媒体库'] = '/index.php';

$uploads = __DIR__ . '/uploads';
$files = folio_files($uploads);
$assets = folio_state('instant_assets', []);
$byFile = [];
foreach ($assets as $a) {
    $byFile[$a['file'] ?? ''] = $a;
}
$rows = '';
foreach ($files as $f) {
    $size = @filesize($uploads . '/' . $f);
    $hash = $byFile[$f]['hash'] ?? '';
    $rows .= '<tr><td><strong>' . folio_e($f) . '</strong></td>'
        . '<td>' . ($size !== false ? number_format($size) . ' B' : '—') . '</td>'
        . '<td><code class="code-inline">' . folio_e($hash !== '' ? substr($hash, 0, 16) . '…' : '—') . '</code></td>'
        . '<td class="row-actions"><a href="/uploads/' . rawurlencode($f) . '" target="_blank" rel="noopener">打开</a></td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="4" class="hint">素材库还没有文件。</td></tr>';
}
$count = count($files);
$content = <<<HTML
<h1 class="page-title">媒体库 · 秒传</h1>
<p class="sub">大文件先在本机计算摘要。相同内容只传一次，其余直接从素材库引用。</p>
<div class="split">
  <div>
    <div class="card">
      <h2 class="section-title">上传素材</h2>
      <form id="instant-form" action="/instant.php" method="post" enctype="multipart/form-data">
        <div class="dropzone"><strong>把文件拖到这里</strong><span>或从本地选择</span></div>
        <div class="field"><label for="ifile">选择文件</label><input id="ifile" type="file" name="file"></div>
        <div class="field"><div class="progress"><i id="iprog" style="width:0"></i></div><div class="hint" id="inote">选择文件后计算摘要。</div></div>
        <div class="field"><button class="button button-primary" type="submit">开始上传</button><span class="hint"> 单文件不超过 8 MB。</span></div>
      </form>
    </div>
    <div class="card">
      <h2 class="section-title">上传队列</h2>
      <p class="hint">最近任务的校验状态保存在服务端；刷新页面可重新查看。</p>
      <div id="queue" class="hint">暂无进行中的任务。</div>
    </div>
  </div>
  <div class="card">
    <h2 class="section-title">素材库（{$count}）</h2>
    <table class="wp-list"><thead><tr><th>文件</th><th>大小</th><th>内容摘要</th><th>操作</th></tr></thead><tbody>{$rows}</tbody></table>
  </div>
</div>
<script>
(function () {
  var form = document.getElementById('instant-form');
  var input = document.getElementById('ifile');
  var note = document.getElementById('inote');
  var prog = document.getElementById('iprog');
  var queue = document.getElementById('queue');
  if (!form) return;
  function hex(buf) {
    return Array.prototype.map.call(new Uint8Array(buf), function (b) {
      return ('0' + b.toString(16)).slice(-2);
    }).join('');
  }
  form.addEventListener('submit', function (e) {
    e.preventDefault();
    var file = input.files && input.files[0];
    if (!file) { note.textContent = '请先选择文件。'; return; }
    note.textContent = '正在计算摘要…';
    var algo = (window.crypto && crypto.subtle && crypto.subtle.digest) ? 'sha256' : '';
    var started = function (hash) {
      note.textContent = '摘要 ' + hash.slice(0, 16) + '…，正在提交。';
      prog.style.width = '35%';
      var fd = new FormData();
      fd.append('hash', hash);
      fd.append('name', file.name);
      fd.append('file', file);
      queue.textContent = file.name + ' · 上传中';
      fetch('/instant.php', { method: 'POST', body: fd, credentials: 'same-origin' })
        .then(function (r) { return r.json(); })
        .then(function (j) {
          prog.style.width = j.ok ? '100%' : '0';
          if (j.ok) {
            note.textContent = j.instant ? '素材已存在，已直接引用。' : '上传完成，素材已归档。';
            queue.textContent = file.name + ' · ' + (j.instant ? '秒传命中' : '已归档');
            setTimeout(function () { location.reload(); }, 600);
          } else {
            note.textContent = j.error || '上传失败。';
            queue.textContent = file.name + ' · 未通过校验';
          }
        })
        .catch(function () { note.textContent = '网络错误，请重试。'; });
    };
    if (!algo || !file.arrayBuffer) {
      var reader = new FileReader();
      reader.onload = function () {
        fetch('/instant.php', { method: 'POST', body: (function () { var f = new FormData(); f.append('hash', '0'.repeat(64)); f.append('name', file.name); f.append('file', file); return f; })() });
        note.textContent = '当前浏览器不支持本地摘要，请使用新版浏览器。';
      };
      reader.readAsArrayBuffer(file);
      return;
    }
    file.arrayBuffer().then(function (buf) {
      return crypto.subtle.digest('SHA-256', buf);
    }).then(function (d) { started(hex(d)); });
  });
})();
</script>
HTML;
folio_layout('媒体库', '媒体库', $content, ['nav' => $nav]);
