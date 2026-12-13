<?php
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['插件'] = '/index.php';
$id = preg_replace('/[^a-z0-9-]/', '', (string)($_GET['id'] ?? ''));
$plugins = [
    'seo-toolkit' => ['name' => 'SEO Toolkit', 'version' => '2.4.1'],
    'form-builder' => ['name' => 'Form Builder', 'version' => '1.9.0'],
    'cache-booster' => ['name' => 'Cache Booster', 'version' => '3.1.2'],
];
if (!isset($plugins[$id])) { http_response_code(404); $id = 'seo-toolkit'; }
$p = $plugins[$id];
$assetsDir = __DIR__ . '/plugins/' . $id . '/assets';
$files = folio_files($assetsDir);
$rows = '';
foreach ($files as $f) {
    $url = '/plugins/' . rawurlencode($id) . '/assets/' . rawurlencode($f);
    $size = @filesize($assetsDir . '/' . $f);
    $rows .= '<tr><td><a href="' . folio_e($url) . '" target="_blank" rel="noopener">' . folio_e($f) . '</a></td>'
        . '<td>' . ($size !== false ? number_format($size) . ' B' : '—') . '</td>'
        . '<td class="row-actions">' . folio_e(strtoupper(pathinfo($f, PATHINFO_EXTENSION) ?: '—')) . '</td></tr>';
}
if ($rows === '') { $rows = '<tr><td colspan="3" class="hint">该插件还没有配置文件。</td></tr>'; }
$notices = [];
if (isset($_GET['saved'])) {
    $notices[] = ['type' => 'success', 'text' => '「' . folio_e((string)$_GET['saved']) . '」已上传到插件资源目录。'];
}
$errs = ['type' => '该配置类型不受支持。', 'size' => '配置文件超过 2 MB。', 'move' => '配置保存失败，请稍后重试。', 'none' => '请选择配置文件。'];
if (isset($_GET['error']) && isset($errs[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errs[$_GET['error']]];
}
$content = <<<HTML
<div class="page-header"><h1 class="page-title">{$p['name']}</h1><a class="button" href="/index.php">返回插件列表</a></div>
<p class="sub">版本 {$p['version']} · 配置文件用于主题、站点地图与缓存策略。</p>
<div class="split">
  <div class="card">
    <h2 class="section-title">资源文件</h2>
    <table class="wp-list"><thead><tr><th>文件</th><th>大小</th><th>类型</th></tr></thead><tbody>{$rows}</tbody></table>
  </div>
  <div class="card">
    <h2 class="section-title">上传配置</h2>
    <form action="/upload.php" method="post" enctype="multipart/form-data">
      <input type="hidden" name="plugin" value="{$id}">
      <div class="field"><label for="cfg">配置文件</label><input id="cfg" type="file" name="config"><div class="hint">支持 JSON、INI、YAML 等文本配置，单个文件不超过 2 MB。</div></div>
      <div class="field"><button class="button button-primary" type="submit">上传配置</button></div>
    </form>
  </div>
</div>
HTML;
folio_layout($p['name'], '插件', $content, ['notices' => $notices, 'nav' => $nav]);
