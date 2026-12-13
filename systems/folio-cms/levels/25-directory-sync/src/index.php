<?php
/**
 * Folio CMS · 目录同步
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['目录同步'] = '/index.php';
$tasks = folio_state('sync_tasks', []);
$last = $tasks === [] ? '—' : (string)($tasks[count($tasks) - 1]['time'] ?? '—');
$rows = '';
foreach (array_reverse($tasks) as $t) {
    $rows .= '<tr><td>' . folio_e((string)($t['id'] ?? '')) . '</td>'
        . '<td><strong>' . folio_e((string)($t['package'] ?? '')) . '</strong></td>'
        . '<td>' . (int)($t['entries'] ?? 0) . ' 个条目</td>'
        . '<td><span class="badge ok">已同步</span></td>'
        . '<td class="row-actions">' . folio_e((string)($t['time'] ?? '')) . '</td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="5" class="hint">还没有同步记录。</td></tr>';
}
$notices = [];
if (isset($_GET['synced'])) {
    $notices[] = ['type' => 'success', 'text' => '「' . folio_e((string)$_GET['synced']) . '」已同步到发布目录。'];
}
$errs = [
    'none' => '请选择同步包。',
    'type' => '同步包格式不受支持。',
    'size' => '同步包超过 5 MB。',
    'path' => '同步包内存在不符合目录规范的文件。',
    'extract' => '同步包解包失败，请检查包结构。',
];
if (isset($_GET['error']) && isset($errs[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errs[$_GET['error']]];
}
$siteReady = is_file('/var/www/html/site/index.html');
$content = <<<HTML
<h1 class="page-title">目录同步</h1>
<p class="sub">把站点静态目录打包为 tar 上传，服务端解包到发布目录。适合活动页、专题页等不需重新部署的更新。</p>
<div class="split">
  <div class="card">
    <h2 class="section-title">发布目录</h2>
    <p>当前发布目录：<a href="/site/" target="_blank" rel="noopener">/site/</a></p>
    <p class="hint">最近同步：{$last}</p>
    <p class="hint">发布目录为静态站点，只提供页面、样式与脚本。</p>
  </div>
  <div class="card">
    <h2 class="section-title">上传同步包</h2>
    <form action="/upload.php" method="post" enctype="multipart/form-data">
      <div class="field"><label for="package">同步包（tar）</label><input id="package" type="file" name="package">
        <div class="hint">单个同步包不超过 5 MB，解包后不超过 30 MB。</div></div>
      <div class="field"><button class="button button-primary" type="submit">上传并同步</button></div>
    </form>
  </div>
</div>
<div class="card">
  <h2 class="section-title">同步记录</h2>
  <table class="wp-list"><thead><tr><th>编号</th><th>同步包</th><th>内容</th><th>状态</th><th>时间</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;
folio_layout('目录同步', '目录同步', $content, ['nav' => $nav, 'notices' => $notices]);
