<?php
/**
 * Folio CMS · 断点续传任务
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['媒体库'] = '/index.php';
$tasks = folio_state('transfer_tasks', []);
$rows = '';
foreach (array_reverse($tasks) as $t) {
    $total = max(1, (int)($t['size'] ?? 1));
    $done = min(100, (int)round(100 * (int)($t['received'] ?? 0) / $total));
    $rows .= '<tr><td>' . folio_e((string)($t['id'] ?? '')) . '</td>'
        . '<td>' . folio_e((string)($t['name'] ?? '')) . '</td>'
        . '<td>' . number_format((int)($t['size'] ?? 0)) . ' B</td>'
        . '<td><div class="progress" style="min-width:120px"><i style="width:' . $done . '%"></i></div></td>'
        . '<td><span class="badge ' . ($done >= 100 ? 'ok' : '') . '">' . ($done >= 100 ? '已完成' : '已暂停') . '</span></td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="5" class="hint">还没有续传任务。</td></tr>';
}
$notices = [];
if (isset($_GET['created'])) {
    $notices[] = ['type' => 'success', 'text' => '续传任务 #' . folio_e((string)$_GET['created']) . ' 已创建。'];
}
$content = <<<HTML
<h1 class="page-title">断点续传</h1>
<p class="sub">大文件按块续传。最近任务保留进度与断点信息，可在任意设备继续。</p>
<div class="notice warn">文件数据通道正在维护，当前只登记任务与断点信息，暂不接收数据块。</div>
<div class="split">
  <div class="card">
    <h2 class="section-title">新建续传任务</h2>
    <form action="/task.php" method="post">
      <div class="field"><label for="tname">文件名</label><input id="tname" type="text" name="name" placeholder="例如 campaign-video.mp4" required></div>
      <div class="field"><label for="tsize">文件大小（字节）</label><input id="tsize" type="number" name="size" min="1" value="10485760"></div>
      <div class="field"><button class="button button-primary" type="submit">登记任务</button></div>
    </form>
  </div>
  <div class="card"><h2 class="section-title">断点说明</h2>
    <p>任务按文件摘要与大小识别。恢复时从最后一个已确认的块继续。</p>
    <p class="hint">通道维护期间，数据块提交会收到维护提示。</p>
  </div>
</div>
<div class="card">
  <h2 class="section-title">任务列表</h2>
  <table class="wp-list"><thead><tr><th>编号</th><th>文件名</th><th>大小</th><th>进度</th><th>状态</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;
folio_layout('断点续传', '媒体库', $content, ['nav' => $nav, 'notices' => $notices]);
