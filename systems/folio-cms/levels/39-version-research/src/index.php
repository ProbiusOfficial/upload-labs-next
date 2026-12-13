<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

$records = array_reverse(folio_state('research_records', []));
$recordCount = count($records);
$rows = '';
foreach (array_slice($records, 0, 5) as $r) {
    $rows .= '<tr><td>' . folio_e((string)($r['id'] ?? '')) . '</td>'
        . '<td>' . folio_e((string)($r['time'] ?? '')) . '</td>'
        . '<td>' . folio_e(lab39_verdict_label((string)($r['verdict'] ?? ''))) . '</td>'
        . '<td>' . lab39_status_badge((string)($r['status'] ?? '')) . '</td></tr>';
}
if ($rows === '') {
    $rows = '<tr><td colspan="4" class="hint">还没有提交过升级评估。</td></tr>';
}

$content = <<<HTML
<h1 class="page-title">系统更新</h1>
<p class="sub">跟踪运行时版本、核对发布材料、提交升级评估。生产集群计划在维护窗口内从 PHP 8.5.11 升级到 8.5.12。</p>
<div class="stat-row">
  <div class="stat"><span class="n">8.5.11</span><span class="l">当前运行时</span></div>
  <div class="stat"><span class="n">8.5.12</span><span class="l">候选运行时</span></div>
  <div class="stat"><span class="n">4</span><span class="l">材料文件</span></div>
  <div class="stat"><span class="n">{$recordCount}</span><span class="l">评估记录</span></div>
</div>
<div class="notice warn">本环境只提供源码级材料：8.5.11 与 8.5.12 的运行时镜像未随靶场提供，评估不得引用运行结果。</div>
<div class="split">
  <div class="card">
    <h2 class="section-title">升级窗口</h2>
    <p>生产集群为 nginx + php-fpm。升级前需要为生产接口提交一份回归测试覆盖评估，评审通过后发放发布令牌。</p>
    <table class="wp-list">
      <thead><tr><th>节点</th><th>运行方式</th><th>版本</th><th>角色</th></tr></thead>
      <tbody>
        <tr><td>生产集群</td><td>nginx + php-fpm</td><td>8.5.11 → 8.5.12</td><td>站点渲染</td></tr>
        <tr><td>管理台</td><td>Apache + mod_php</td><td>8.3.35</td><td>本容器</td></tr>
      </tbody>
    </table>
  </div>
  <div class="card">
    <h2 class="section-title">研究入口</h2>
    <p><a class="button" href="/versions.php">查看版本与材料</a></p>
    <p><a class="button" href="/tests.php">查看新增回归测试</a></p>
    <p><a class="button button-primary" href="/research.php">提交升级评估</a></p>
    <p class="hint">材料含源码摘录、diff 与测试原文，均标注字节数与 SHA256，可回查上游。</p>
  </div>
</div>
<div class="card">
  <h2 class="section-title">最近评估记录</h2>
  <table class="wp-list"><thead><tr><th>编号</th><th>时间</th><th>结论</th><th>状态</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;

lab39_layout('系统更新', '系统更新', $content);
