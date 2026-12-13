<?php
/**
 * Folio CMS · 插件
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['插件'] = '/index.php';

$plugins = [
    'seo-toolkit' => ['name' => 'SEO Toolkit', 'version' => '2.4.1', 'desc' => '站点地图、结构化数据与搜索摘要。', 'active' => true],
    'form-builder' => ['name' => 'Form Builder', 'version' => '1.9.0', 'desc' => '可视化表单与反馈收集。', 'active' => false],
    'cache-booster' => ['name' => 'Cache Booster', 'version' => '3.1.2', 'desc' => '页面缓存与静态资源合并。', 'active' => false],
];
$state = folio_state('plugins', []);
$rows = '';
foreach ($plugins as $id => $p) {
    $active = (bool)($state[$id]['active'] ?? $p['active']);
    $rows .= '<tr><td><strong>' . folio_e($p['name']) . '</strong><div class="hint">' . folio_e($p['desc']) . '</div></td>'
        . '<td>' . folio_e($p['version']) . '</td>'
        . '<td>' . ($active ? '<span class="badge ok">已启用</span>' : '<span class="badge">未启用</span>') . '</td>'
        . '<td class="actions"><a class="button button-small" href="/plugin.php?id=' . rawurlencode($id) . '">配置</a> '
        . '<a class="button button-small" href="/activate.php?id=' . rawurlencode($id) . '">' . ($active ? '停用' : '启用') . '</a></td></tr>';
}
$content = <<<HTML
<h1 class="page-title">插件</h1>
<p class="sub">扩展站点能力。插件资源与配置保存在站点目录中，启用后立即生效。</p>
<div class="card"><table class="wp-list"><thead><tr><th>插件</th><th>版本</th><th>状态</th><th>操作</th></tr></thead><tbody>{$rows}</tbody></table></div>
HTML;
folio_layout('插件', '插件', $content, ['nav' => $nav]);
