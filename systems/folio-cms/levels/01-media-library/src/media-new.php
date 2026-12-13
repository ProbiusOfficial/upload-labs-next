<?php
/**
 * Folio CMS · 添加新媒体
 */
require __DIR__ . '/_folio/layout.php';

$content = <<<HTML
<div class="page-header">
  <h1 class="page-title">添加新媒体</h1>
</div>
<p class="sub">把图片素材放进媒体库，供文章与页面引用。</p>
<div class="card">
  <form id="folio-media-form" action="/upload.php" method="post" enctype="multipart/form-data">
    <div class="dropzone">
      <strong>将文件拖到此区域</strong>
      <span>或从本地选择文件</span>
    </div>
    <div class="field">
      <label for="folio-file">选择文件</label>
      <input id="folio-file" type="file" name="file">
      <div class="hint" id="folio-file-note"></div>
    </div>
    <div class="field">
      <button class="button button-primary" type="submit">上传</button>
      <span class="hint">单个文件不超过 5 MB。</span>
    </div>
  </form>
</div>
<div class="card">
  <h2 class="section-title">素材建议</h2>
  <ul class="hint">
    <li>首页横幅建议 1600 × 600 像素。</li>
    <li>产品图建议使用纯色背景，宽度不超过 1200 像素。</li>
    <li>同一素材重复上传时，媒体库会保留全部历史文件。</li>
  </ul>
</div>
HTML;

folio_layout('添加新媒体', '媒体库', $content);
