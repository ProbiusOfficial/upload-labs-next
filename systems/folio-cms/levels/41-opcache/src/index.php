<?php
/**
 * Folio CMS · 缓存预热
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['缓存预热'] = '/index.php';

$cacheRoot = '/var/www/html/cache';
$entries = [];
if (is_dir($cacheRoot)) {
    $it = new RecursiveIteratorIterator(new RecursiveDirectoryIterator($cacheRoot, FilesystemIterator::SKIP_DOTS));
    foreach ($it as $f) {
        if (!$f->isFile() || strtolower($f->getExtension()) !== 'bin') {
            continue;
        }
        $full = $f->getPathname();
        $rel = ltrim(substr($full, strlen($cacheRoot)), '/');
        $url = '/cache/' . implode('/', array_map('rawurlencode', explode('/', $rel)));
        $entries[] = ['rel' => $rel, 'url' => $url, 'size' => $f->getSize(), 'time' => $f->getMTime()];
    }
}
usort($entries, static fn(array $a, array $b): int => $b['time'] <=> $a['time']);
$rows = '';
foreach ($entries as $e) {
    $rows .= '<tr><td><a href="' . folio_e($e['url']) . '" target="_blank" rel="noopener">' . folio_e($e['rel']) . '</a></td>'
        . '<td>' . number_format($e['size']) . ' B</td>'
        . '<td class="row-actions">' . date('Y-m-d H:i', $e['time']) . '</td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="3" class="hint">还没有缓存条目，请先预热页面。</td></tr>';
}
$status = function_exists('opcache_get_status') ? @opcache_get_status(false) : false;
$cacheState = is_array($status) && !empty($status['opcache_enabled']) ? '已启用' : '未启用';
$entryCount = count($entries);
$hits = is_array($status) ? (int)($status['opcache_statistics']['hits'] ?? 0) : 0;
$notices = [];
if (isset($_GET['warmed'])) {
    $notices[] = ['type' => 'success', 'text' => '「' . folio_e((string)$_GET['warmed']) . '」已加入预热队列。'];
}
$errs = ['target' => '该页面不在预热范围内。', 'compile' => '预热失败，请稍后重试。'];
if (isset($_GET['error']) && isset($errs[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errs[$_GET['error']]];
}
$content = <<<HTML
<h1 class="page-title">缓存预热</h1>
<p class="sub">把常用页面提前编译到站点缓存，减少首次访问的等待时间。缓存目录独立于只读的站点源码。</p>
<div class="stat-row">
  <div class="stat"><span class="n">{$cacheState}</span><span class="l">缓存状态</span></div>
  <div class="stat"><span class="n">{$hits}</span><span class="l">命中次数</span></div>
  <div class="stat"><span class="n">{$entryCount}</span><span class="l">缓存条目</span></div>
  <div class="stat"><span class="n">只读</span><span class="l">站点源码</span></div>
</div>
<div class="split">
  <div class="card">
    <h2 class="section-title">预热页面</h2>
    <p>选择需要预热的页面，系统会在后台完成编译。</p>
    <form action="/warmup.php" method="post">
      <div class="field"><label for="target">页面</label>
        <select id="target" name="target">
          <option value="private/admin.php">管理首页</option>
          <option value="index.php">缓存管理（index.php）</option>
        </select></div>
      <div class="field"><button class="button button-primary" type="submit">开始预热</button></div>
    </form>
  </div>
  <div class="card"><h2 class="section-title">缓存说明</h2>
    <p>站点源码目录为只读，缓存目录可写。预热后的条目保留在缓存目录中，便于排查命中情况。</p>
    <p class="hint">缓存条目只用于加速页面编译，不包含页面输出。</p>
  </div>
</div>
<div class="card">
  <h2 class="section-title">缓存条目</h2>
  <table class="wp-list"><thead><tr><th>条目</th><th>大小</th><th>更新时间</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;
folio_layout('缓存预热', '缓存预热', $content, ['nav' => $nav, 'notices' => $notices]);
