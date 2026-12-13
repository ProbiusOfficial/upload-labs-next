<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

$files = lab39_files();
$f = $files['phpt'];
$source = lab39_material('oom_request_parsing.phpt');
$numbered = lab39_number_lines($source, 1);
$sha = $f['v812']['sha256'];

$content = <<<HTML
<h1 class="page-title">回归测试</h1>
<p class="sub">材料包收录候选版本中与请求解析内存处理相关的新增回归测试。8.5.11 中同一路径不存在。</p>
<div class="card">
  <h2 class="section-title">新增清单</h2>
  <table class="wp-list">
    <thead><tr><th>文件</th><th>版本</th><th>大小</th><th>SHA256</th></tr></thead>
    <tbody>
      <tr><td><code>{$f['path']}</code></td><td>8.5.12</td><td class="actions">{$f['v812']['bytes']} B</td><td><code class="hint">{$sha}</code></td></tr>
    </tbody>
  </table>
  <p class="hint">本环境没有 8.5.11 / 8.5.12 运行时，不展示执行输出；测试入口、参数与断言以源码为准。</p>
</div>
<div class="card">
  <h2 class="section-title">测试原文</h2>
  <pre class="code">{$numbered}</pre>
</div>
HTML;

lab39_layout('回归测试', '回归测试', $content);
