<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

$key = folio_query('f', 'zend_alloc');
$files = lab39_files();
if (!isset($files[$key]) || $key === 'phpt') {
    http_response_code(404);
    lab39_layout('材料不存在', '版本与材料', '<h1 class="page-title">材料不存在</h1><p>请从<a href="/versions.php">材料清单</a>进入。</p>');
    exit;
}

$f = $files[$key];
$same = $f['v811'] !== null && $f['v812'] !== null && $f['v811']['sha256'] === $f['v812']['sha256'];
$rows = '<tr><td>8.5.11</td><td class="actions">' . ($f['v811'] === null ? '不存在' : number_format($f['v811']['bytes']) . ' B')
    . '</td><td><code class="hint">' . folio_e($f['v811']['sha256'] ?? '—') . '</code></td></tr>'
    . '<tr><td>8.5.12</td><td class="actions">' . number_format($f['v812']['bytes']) . ' B'
    . '</td><td><code class="hint">' . folio_e($f['v812']['sha256']) . '</code></td></tr>';

if ($key === 'zend_alloc') {
    $body = '<p>下方为 8.5.11 → 8.5.12 的 diff 节选，保留上游 <code>@@</code> 行号。完整文件请按 SHA256 回查。</p>'
        . '<pre class="code">' . folio_e(lab39_material('zend_alloc.diff.excerpt')) . '</pre>';
} elseif ($key === 'fpm_main') {
    $body = '<div class="notice info">该文件在两个版本之间字节一致，没有差异。</div>'
        . '<p>与请求启动失败处理相关的片段如下（8.5.12，第 1826–1843 行）：</p>'
        . '<pre class="code">' . folio_e(lab39_number_lines(lab39_material('fpm_startup.c.excerpt'), 1826)) . '</pre>';
} else {
    $body = '<div class="notice info">该文件在两个版本之间字节一致，没有差异。</div>'
        . '<p class="hint">该接口不参与本次生产集群升级评估。</p>';
}

$content = '<h1 class="page-title">' . folio_e($f['path']) . '</h1>'
    . '<p class="sub">' . folio_e($f['label']) . ($same ? ' · 两版一致' : ' · 8.5.11 → 8.5.12') . '</p>'
    . '<div class="card"><h2 class="section-title">版本与校验和</h2>'
    . '<table class="wp-list"><thead><tr><th>版本</th><th>大小</th><th>SHA256</th></tr></thead><tbody>' . $rows . '</tbody></table></div>'
    . '<div class="card"><h2 class="section-title">内容</h2>' . $body . '</div>';

lab39_layout($f['path'], '版本与材料', $content);
