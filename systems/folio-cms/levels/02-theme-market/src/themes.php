<?php
/**
 * Folio CMS · 主题市场
 */
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['主题'] = '/themes.php';

$installed = [
    ['name' => 'Folio Classic', 'version' => '1.4', 'author' => 'Folio Team', 'state' => '启用中'],
    ['name' => 'Folio Grid', 'version' => '1.1', 'author' => 'Folio Team', 'state' => '未启用'],
];

$previewDir = __DIR__ . '/uploads/themes';
$submissions = [];
if (is_dir($previewDir)) {
    foreach (scandir($previewDir) as $f) {
        if ($f === '.' || $f === '..' || str_starts_with($f, '.')) {
            continue;
        }
        $submissions[] = $f;
    }
}
rsort($submissions);

$rows = '';
foreach ($installed as $t) {
    $rows .= '<tr><td><strong>' . $t['name'] . '</strong></td><td>' . $t['version'] . '</td><td>'
        . $t['author'] . '</td><td>' . $t['state'] . '</td></tr>';
}

$previewExt = ['jpg', 'jpeg', 'png', 'gif', 'webp'];
$items = '';
foreach ($submissions as $f) {
    $ext = strtolower(pathinfo($f, PATHINFO_EXTENSION));
    $url = '/uploads/themes/' . rawurlencode($f);
    $thumb = in_array($ext, $previewExt, true)
        ? '<div class="thumb" style="background-image:url(\'' . htmlspecialchars($url) . '\')"></div>'
        : '<div class="thumb">文件</div>';
    $items .= '<div class="media-item">' . $thumb
        . '<div class="meta"><strong>' . htmlspecialchars($f) . '</strong>'
        . '<a href="' . htmlspecialchars($url) . '" target="_blank" rel="noopener">查看</a></div></div>';
}
if ($items === '') {
    $items = '<p class="hint">还没有提交过预览图。</p>';
}

$market = [
    ['name' => 'Folio Noir', 'price' => '¥ 0', 'note' => '深色阅读版式'],
    ['name' => 'Folio Landing', 'price' => '¥ 129', 'note' => '落地页模板'],
    ['name' => 'Folio Docs', 'price' => '¥ 99', 'note' => '文档站版式'],
];
$cards = '';
foreach ($market as $m) {
    $cards .= '<div class="card" style="width:240px;display:inline-block;vertical-align:top;margin-right:12px">'
        . '<h2 class="section-title" style="margin-top:0">' . $m['name'] . '</h2>'
        . '<p class="hint">' . $m['note'] . '</p><p><strong>' . $m['price'] . '</strong></p>'
        . '<p class="hint">预览图待审核</p></div>';
}

$notices = [];
if (isset($_GET['submitted'])) {
    $notices[] = ['type' => 'success', 'text' => '「' . htmlspecialchars(basename((string)$_GET['submitted'])) . '」已提交，等待审核。'];
}
$errors = [
    'ext' => '该文件类型不允许作为主题预览图提交。',
    'size' => '预览图不能超过 5 MB。',
    'none' => '请选择要提交的文件。',
    'move' => '保存失败，请稍后重试。',
];
if (isset($_GET['error']) && isset($errors[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errors[$_GET['error']]];
}

$content = <<<HTML
<div class="page-header"><h1 class="page-title">主题</h1></div>
<p class="sub">主题安装、启用与市场投稿。</p>

<div class="card">
  <h2 class="section-title">已安装主题</h2>
  <table class="wp-list">
    <thead><tr><th>主题</th><th>版本</th><th>作者</th><th>状态</th></tr></thead>
    <tbody>{$rows}</tbody>
  </table>
</div>

<div class="card">
  <h2 class="section-title">主题市场</h2>
  {$cards}
</div>

<div class="card">
  <h2 class="section-title">投稿：提交主题预览图</h2>
  <p class="hint">第三方作者投稿时需提交一张预览图，审核通过后展示在市场卡片上。</p>
  <form action="/theme-submit.php" method="post" enctype="multipart/form-data">
    <div class="field"><label>主题名称</label><input type="text" name="theme_name" value="" placeholder="例如 Folio Noir"></div>
    <div class="field"><label for="folio-preview">预览图</label><input id="folio-preview" type="file" name="preview">
      <div class="hint">支持 JPG / PNG / GIF / WebP，单张不超过 5 MB。</div></div>
    <div class="field"><button class="button button-primary" type="submit">提交审核</button></div>
  </form>
</div>

<div class="card">
  <h2 class="section-title">已提交的预览图</h2>
  <div class="media-grid">{$items}</div>
</div>
HTML;

folio_layout('主题', '主题', $content, ['notices' => $notices, 'nav' => $nav]);
