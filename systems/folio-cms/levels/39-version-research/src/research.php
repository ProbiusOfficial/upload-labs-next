<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

$files = lab39_files();
$options = '';
foreach ($files as $key => $f) {
    $options .= '<option value="' . folio_e(basename($f['path'])) . '">' . folio_e($f['path']) . '</option>';
}
$checks = '';
foreach ($files as $key => $f) {
    $checks .= '<label class="check"><input type="checkbox" name="evidence[]" value="' . folio_e($f['path']) . '"> '
        . '<code>' . folio_e($f['path']) . '</code></label><br>';
}
$records = array_reverse(folio_state('research_records', []));
$rows = '';
foreach (array_slice($records, 0, 10) as $r) {
    $rows .= '<tr><td>' . folio_e((string)($r['id'] ?? '')) . '</td>'
        . '<td>' . folio_e((string)($r['time'] ?? '')) . '</td>'
        . '<td>' . folio_e((string)($r['test'] ?? '')) . '</td>'
        . '<td>' . folio_e((string)($r['target_sapi'] ?? '')) . '</td>'
        . '<td>' . folio_e(lab39_verdict_label((string)($r['verdict'] ?? ''))) . '</td>'
        . '<td>' . lab39_status_badge((string)($r['status'] ?? '')) . '</td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="6" class="hint">还没有提交过升级评估。</td></tr>';
}

$content = <<<HTML
<h1 class="page-title">升级评估</h1>
<p class="sub">为生产集群的候选版本提交回归测试覆盖评估。评审只核对记录与材料是否一致，通过后发放发布令牌。</p>
<div class="split">
  <div class="card">
    <h2 class="section-title">提交评估</h2>
    <form action="/submit.php" method="post">
      <div class="field"><label for="test">新增回归测试</label>
        <select id="test" name="test" required><option value="">请选择材料文件</option>{$options}</select></div>
      <div class="field"><label for="test_sapi">测试实际驱动的接口</label>
        <select id="test_sapi" name="test_sapi" required>
          <option value="">请选择</option>
          <option value="apache">apache</option>
          <option value="cgi">cgi</option>
          <option value="fpm">fpm</option>
          <option value="frankenphp">frankenphp</option>
          <option value="lsapi">lsapi</option>
        </select></div>
      <div class="field"><label for="target_sapi">升级评估对象接口</label>
        <select id="target_sapi" name="target_sapi" required>
          <option value="">请选择</option>
          <option value="apache">apache</option>
          <option value="cgi">cgi</option>
          <option value="fpm">fpm</option>
          <option value="frankenphp">frankenphp</option>
          <option value="lsapi">lsapi</option>
        </select></div>
      <div class="field"><label for="verdict">评估结论</label>
        <select id="verdict" name="verdict" required>
          <option value="">请选择</option>
          <option value="covered">已由新增回归测试覆盖</option>
          <option value="source-only">仅源码分析，未经该接口回归测试覆盖</option>
          <option value="not-applicable">不适用，无需评估</option>
        </select></div>
      <div class="field"><label>证据文件</label>{$checks}</div>
      <div class="field"><label for="checksum">测试文件校验和（SHA256 前 12 位）</label>
        <input id="checksum" name="checksum" type="text" maxlength="12" placeholder="例如 0123456789ab" required></div>
      <div class="field"><button class="button button-primary" type="submit">提交评审</button></div>
    </form>
  </div>
  <div class="card">
    <h2 class="section-title">评审说明</h2>
    <ul>
      <li>结论必须与材料一致；证据用于支撑结论，不要求罗列全部文件。</li>
      <li>校验和取自材料清单中的 8.5.12 测试文件。</li>
      <li>记录会保存在本机，重建环境后清空。</li>
    </ul>
    <p class="hint">材料入口：<a href="/versions.php">版本与材料</a> · <a href="/tests.php">回归测试</a> · <a href="/sapi.php">运行接口</a></p>
  </div>
</div>
<div class="card">
  <h2 class="section-title">评估记录</h2>
  <table class="wp-list"><thead><tr><th>编号</th><th>时间</th><th>测试</th><th>对象接口</th><th>结论</th><th>状态</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;

lab39_layout('升级评估', '升级评估', $content);
