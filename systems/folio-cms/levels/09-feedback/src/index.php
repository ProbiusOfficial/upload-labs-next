<?php
/**
 * Folio CMS · 反馈工单
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['表单'] = '/index.php';

$tickets = folio_state('tickets', []);
$rows = '';
foreach (array_reverse($tickets) as $t) {
    $id = (string)($t['id'] ?? '');
    $attachment = (string)($t['attachment'] ?? '');
    $link = $attachment !== ''
        ? '<a href="/uploads/' . rawurlencode($attachment) . '" target="_blank" rel="noopener">' . folio_e($attachment) . '</a>'
        : '<span class="hint">无</span>';
    $rows .= '<tr><td>#' . folio_e($id) . '</td><td>' . folio_e((string)($t['subject'] ?? '')) . '</td>'
        . '<td>' . folio_e((string)($t['contact'] ?? '')) . '</td><td>' . $link . '</td>'
        . '<td><span class="badge ' . (($t['status'] ?? '') === '已处理' ? 'ok' : '') . '">' . folio_e((string)($t['status'] ?? '待处理')) . '</span></td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="5" class="hint">还没有反馈工单。</td></tr>';
}
$notices = [];
if (isset($_GET['sent'])) {
    $notices[] = ['type' => 'success', 'text' => '反馈已提交，工单 #' . folio_e((string)$_GET['sent']) . ' 已进入处理队列。'];
}
$errs = ['type' => '附件格式不受支持。', 'size' => '附件超过 3 MB。', 'none' => '请填写主题与正文。', 'save' => '附件保存失败，请稍后重试。'];
if (isset($_GET['error']) && isset($errs[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errs[$_GET['error']]];
}
$content = <<<HTML
<h1 class="page-title">反馈表单</h1>
<p class="sub">收集站点访客的问题与建议。提交后可在下方跟踪处理状态。</p>
<div class="split">
  <div class="card">
    <h2 class="section-title">提交反馈</h2>
    <form action="/feedback.php" method="post" enctype="multipart/form-data">
      <div class="field"><label for="subject">主题</label><input id="subject" type="text" name="subject" required></div>
      <div class="field"><label for="contact">联系方式</label><input id="contact" type="text" name="contact" placeholder="邮箱或电话"></div>
      <div class="field"><label for="message">正文</label><textarea id="message" name="message" required></textarea></div>
      <div class="field"><label for="attachment">附件</label><input id="attachment" type="file" name="attachment">
        <div class="hint">支持图片、PDF 与文本，单个文件不超过 3 MB。</div></div>
      <div class="field"><button class="button button-primary" type="submit">提交反馈</button></div>
    </form>
  </div>
  <div class="card"><h2 class="section-title">处理说明</h2>
    <p>工单按提交时间排序，运营会在两个工作日内回复。</p>
    <p class="hint">请勿在附件中提交账号口令等敏感信息。</p>
  </div>
</div>
<div class="card">
  <h2 class="section-title">工单列表</h2>
  <table class="wp-list"><thead><tr><th>编号</th><th>主题</th><th>联系方式</th><th>附件</th><th>状态</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;
folio_layout('反馈表单', '表单', $content, ['nav' => $nav, 'notices' => $notices]);
