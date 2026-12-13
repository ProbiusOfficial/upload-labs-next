<?php
/**
 * Folio CMS · 静态资源
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

function asset_dir(): string
{
    return getenv('LAB_STATIC') ?: '/srv/folio/static';
}

$nav = folio_nav_items();
$nav['媒体库'] = '/index.php';
$dir = asset_dir();
$files = folio_files($dir);
$total = 0;
$rows = '';
foreach ($files as $f) {
    $path = $dir . '/' . $f;
    $size = (int)@filesize($path);
    $total += $size;
    $url = '/assets/' . rawurlencode($f);
    $rows .= '<tr><td><a href="' . folio_e($url) . '" target="_blank" rel="noopener">' . folio_e($f) . '</a></td>'
        . '<td class="row-actions">' . folio_e(strtoupper(pathinfo($f, PATHINFO_EXTENSION) ?: '—')) . '</td>'
        . '<td>' . number_format($size) . ' B</td>'
        . '<td class="row-actions">' . date('Y-m-d H:i', (int)@filemtime($path)) . '</td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="4" class="hint">静态节点还没有资源。</td></tr>';
}
$notices = [];
if (isset($_GET['saved'])) {
    $notices[] = ['type' => 'success', 'text' => '「' . folio_e((string)$_GET['saved']) . '」已同步到静态节点。'];
}
$errs = [
    'type' => '该资源类型不在允许范围内。',
    'size' => '资源超过 5 MB。',
    'move' => '资源同步失败，请稍后重试。',
    'none' => '请选择资源文件。',
];
if (isset($_GET['error']) && isset($errs[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errs[$_GET['error']]];
}
$count = count($files);
$content = <<<HTML
<h1 class="page-title">静态资源</h1>
<p class="sub">站点图片、样式、脚本与诊断工具统一发布到独立静态节点，后台保留资源清单。</p>
<div class="stat-row">
  <div class="stat"><span class="n">{$count}</span><span class="l">资源文件</span></div>
  <div class="stat"><span class="n">{$total}</span><span class="l">字节</span></div>
  <div class="stat"><span class="n">正常</span><span class="l">静态节点</span></div>
  <div class="stat"><span class="n">2.4</span><span class="l">节点版本</span></div>
</div>
<div class="split">
  <div class="card">
    <h2 class="section-title">资源清单</h2>
    <table class="wp-list"><thead><tr><th>文件</th><th>类型</th><th>大小</th><th>更新时间</th></tr></thead><tbody>{$rows}</tbody></table>
  </div>
  <div class="card">
    <h2 class="section-title">发布资源</h2>
    <form action="/upload.php" method="post" enctype="multipart/form-data">
      <div class="field"><label for="asset">资源文件</label><input id="asset" type="file" name="asset">
        <div class="hint">支持网页、样式、脚本、图片与站点诊断工具，单个文件不超过 5 MB。</div></div>
      <div class="field"><button class="button button-primary" type="submit">同步到静态节点</button></div>
    </form>
    <h2 class="section-title">节点检查</h2>
    <p>发布后可打开 <a href="/cgi-bin/env.cgi" target="_blank" rel="noopener">环境检查</a>，确认静态节点运行状态。</p>
  </div>
</div>
HTML;
folio_layout('静态资源', '媒体库', $content, ['nav' => $nav, 'notices' => $notices]);
