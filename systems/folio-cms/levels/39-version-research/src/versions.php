<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

$files = lab39_files();
$rows = '';
foreach ($files as $key => $f) {
    $v811 = $f['v811'] === null ? '—' : number_format($f['v811']['bytes']) . ' B';
    $v812 = $f['v812'] === null ? '—' : number_format($f['v812']['bytes']) . ' B';
    $sha = $f['v812']['sha256'] ?? ($f['v811']['sha256'] ?? '');
    $link = $key === 'phpt' ? '/tests.php' : '/diff.php?f=' . rawurlencode($key);
    $rows .= '<tr><td><code>' . folio_e($f['path']) . '</code></td><td>' . folio_e($f['label']) . '</td>'
        . '<td class="actions">' . $v811 . '</td><td class="actions">' . $v812 . '</td>'
        . '<td><code class="hint">' . folio_e($sha) . '</code></td>'
        . '<td class="actions"><a href="' . folio_e($link) . '">查看</a></td></tr>';
}

$content = <<<HTML
<h1 class="page-title">版本与材料</h1>
<p class="sub">候选版本 8.5.12 于 2026-10-22 发布；当前版本 8.5.11 于 2026-09-24 发布。</p>
<div class="split">
  <div class="card">
    <h2 class="section-title">8.5.12 源码级变更摘要</h2>
    <ul>
      <li><code>Zend/zend_alloc.c</code>：内存上限检查拆分为软上限与硬上限；超过软上限改为延迟错误，超过硬上限直接退出进程。</li>
      <li>新增延迟错误状态 <code>PENDING / HANDLING / HANDLED</code> 与 <code>zend_handle_delayed_oom()</code>。</li>
      <li>整数溢出检查改用 <code>ZEND_MM_SAFE_ADDRESS_GUARDED</code>。</li>
    </ul>
    <p class="hint">摘要由 diff 归纳，完整上下文见材料摘录。</p>
  </div>
  <div class="card">
    <h2 class="section-title">发布状态</h2>
    <table class="wp-list">
      <thead><tr><th>版本</th><th>日期</th><th>状态</th></tr></thead>
      <tbody>
        <tr><td>8.5.12</td><td>2026-10-22</td><td><span class="badge">候选</span></td></tr>
        <tr><td>8.5.11</td><td>2026-09-24</td><td><span class="badge ok">当前</span></td></tr>
      </tbody>
    </table>
    <p class="hint">两个版本的运行时镜像均未随靶场提供；材料以上游源码标签为准。</p>
  </div>
</div>
<div class="card">
  <h2 class="section-title">材料清单</h2>
  <table class="wp-list">
    <thead><tr><th>文件</th><th>用途</th><th>8.5.11</th><th>8.5.12</th><th>8.5.12 SHA256</th><th></th></tr></thead>
    <tbody>{$rows}</tbody>
  </table>
  <p class="hint">校验和可回查：<code>curl -L https://raw.githubusercontent.com/php/php-src/php-8.5.12/&lt;path&gt; | sha256sum</code>。</p>
</div>
HTML;

lab39_layout('版本与材料', '版本与材料', $content);
