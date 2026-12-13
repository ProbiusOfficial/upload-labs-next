<?php
/**
 * Folio CMS · 媒体库
 */
require __DIR__ . '/_folio/layout.php';

$uploadsDir = __DIR__ . '/uploads';
$files = [];
if (is_dir($uploadsDir)) {
    foreach (scandir($uploadsDir) as $f) {
        if ($f === '.' || $f === '..' || str_starts_with($f, '.')) {
            continue;
        }
        $files[] = $f;
    }
}
sort($files);

$search = trim((string)($_GET['s'] ?? ''));
if ($search !== '') {
    $files = array_values(array_filter($files, static fn(string $f): bool => stripos($f, $search) !== false));
}

$count = count($files);

$errorMessages = [
    'type' => '文件类型不受支持，请上传图片文件。',
    'size' => '文件超过 5 MB 上限。',
    'none' => '请选择要上传的文件。',
    'move' => '文件保存失败，请稍后重试。',
];
$notices = [];
if (isset($_GET['uploaded'])) {
    $name = basename((string)$_GET['uploaded']);
    $notices[] = ['type' => 'success', 'text' => '「' . htmlspecialchars($name) . '」已添加到媒体库。'];
}
if (isset($_GET['error']) && isset($errorMessages[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errorMessages[$_GET['error']]];
}

$imageExts = ['jpg', 'jpeg', 'png', 'gif', 'webp'];
$tiles = '';
foreach ($files as $f) {
    $ext = strtolower(pathinfo($f, PATHINFO_EXTENSION));
    $isImage = in_array($ext, $imageExts, true);
    $url = '/uploads/' . rawurlencode($f);
    $thumb = $isImage
        ? '<div class="thumb" style="background-image:url(\'' . htmlspecialchars($url) . '\')"></div>'
        : '<div class="thumb">文件</div>';
    $tiles .= '<div class="media-item">' . $thumb
        . '<div class="meta"><strong>' . htmlspecialchars($f) . '</strong>'
        . '<a href="' . htmlspecialchars($url) . '" target="_blank" rel="noopener">查看</a> · '
        . '<span class="row-actions">' . ($isImage ? '图片' : '附件') . '</span></div></div>';
}
if ($tiles === '') {
    $tiles = '<p class="hint">媒体库还没有文件。</p>';
}

$content = <<<HTML
<div class="page-header">
  <h1 class="page-title">媒体库</h1>
  <a class="button button-primary" href="/media-new.php">添加新媒体</a>
</div>
<p class="sub">站点素材集中管理：列表、搜索与批量整理。</p>
<form method="get" action="/index.php" class="tablenav">
  <input type="search" name="s" value="{$search}" placeholder="搜索媒体">
  <button class="button" type="submit">搜索</button>
  <span class="count">共 {$count} 个文件</span>
</form>
<div class="media-grid">{$tiles}</div>
HTML;

folio_layout('媒体库', '媒体库', $content, ['notices' => $notices]);
