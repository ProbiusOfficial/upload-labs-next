<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

$files = lab39_files();
$fpm = $files['fpm_main'];
$apache = $files['apache_sapi'];
$excerpt = lab39_number_lines(lab39_material('fpm_startup.c.excerpt'), 1826);

$content = <<<HTML
<h1 class="page-title">运行接口</h1>
<p class="sub">升级评估只针对生产集群使用的运行接口。管理台与定时任务不在本次升级范围内。</p>
<div class="card">
  <h2 class="section-title">部署清单</h2>
  <table class="wp-list">
    <thead><tr><th>节点</th><th>运行方式</th><th>版本</th><th>角色</th><th>本次评估</th></tr></thead>
    <tbody>
      <tr><td>生产集群</td><td>nginx + php-fpm</td><td>8.5.11 → 8.5.12</td><td>站点渲染</td><td><span class="badge ok">是</span></td></tr>
      <tr><td>管理台</td><td>Apache + mod_php</td><td>8.3.35</td><td>本容器后台</td><td><span class="badge muted">否</span></td></tr>
      <tr><td>定时任务</td><td>php-cli</td><td>8.3.35</td><td>队列与计划任务</td><td><span class="badge muted">否</span></td></tr>
      <tr><td>未使用</td><td>FrankenPHP</td><td>—</td><td>未部署</td><td><span class="badge muted">否</span></td></tr>
      <tr><td>未使用</td><td>LSAPI</td><td>—</td><td>未部署</td><td><span class="badge muted">否</span></td></tr>
    </tbody>
  </table>
</div>
<div class="card">
  <h2 class="section-title">接口源码对照</h2>
  <table class="wp-list">
    <thead><tr><th>文件</th><th>8.5.11</th><th>8.5.12</th><th>结论</th></tr></thead>
    <tbody>
      <tr><td><code>{$fpm['path']}</code></td><td class="actions">{$fpm['v811']['bytes']} B</td><td class="actions">{$fpm['v812']['bytes']} B</td><td><span class="badge muted">字节一致</span></td></tr>
      <tr><td><code>{$apache['path']}</code></td><td class="actions">{$apache['v811']['bytes']} B</td><td class="actions">{$apache['v812']['bytes']} B</td><td><span class="badge muted">字节一致</span></td></tr>
    </tbody>
  </table>
  <p class="hint">SHA256 见<a href="/diff.php?f=fpm_main">FPM 主循环</a>与<a href="/diff.php?f=apache_sapi">Apache 接口</a>页面。</p>
</div>
<div class="card">
  <h2 class="section-title">FPM 请求启动失败处理</h2>
  <p>以下片段在 8.5.11 与 8.5.12 中相同（8.5.12，第 1826–1843 行）：</p>
  <pre class="code">{$excerpt}</pre>
</div>
HTML;

lab39_layout('运行接口', '运行接口', $content);
