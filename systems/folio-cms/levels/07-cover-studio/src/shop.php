<?php
/**
 * Folio CMS · 商品列表
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$nav = folio_nav_items();
$nav['商城'] = '/shop.php';
$products = [
    ['sku' => 'FOL-101', 'name' => '岩灰马克杯', 'price' => 59, 'desc' => '哑光釉面，容量 350ml。'],
    ['sku' => 'FOL-102', 'name' => '亚麻手提袋', 'price' => 89, 'desc' => '加厚帆布，内置拉链袋。'],
    ['sku' => 'FOL-103', 'name' => '黄铜书签', 'price' => 39, 'desc' => '蚀刻刻度，附收纳卡。'],
];
$cards = '';
foreach ($products as $p) {
    $cards .= '<div class="product-card"><div class="product-art">' . folio_e(substr($p['name'], 0, 1)) . '</div>'
        . '<h3>' . folio_e($p['name']) . '</h3><p class="hint">SKU ' . folio_e($p['sku']) . '</p>'
        . '<p>' . folio_e($p['desc']) . '</p>'
        . '<p class="price">¥' . folio_e((string)$p['price']) . '</p>'
        . '<a class="button button-primary" href="/product.php?sku=' . rawurlencode($p['sku']) . '">定制封面</a></div>';
}
$content = <<<HTML
<h1 class="page-title">封面工坊</h1>
<p class="sub">选择商品，上传一张定制封面，预览后加入订单。</p>
<div class="product-grid">{$cards}</div>
<div class="card"><h2 class="section-title">本周推荐</h2>
<p>封面工坊支持按商品模具裁切。上传的图片经服务端识别为有效图像后保存到素材目录，订单预览会引用同一份文件。</p>
<p class="hint">批量采购请联系站点运营。</p></div>
<style>
.product-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:16px;margin:14px 0}
.product-card{background:#fff;border:1px solid #c3c4c7;border-radius:4px;padding:16px}
.product-card h3{margin:6px 0 2px;font-size:15px}
.product-art{height:110px;border-radius:4px;background:#eef1f5;display:flex;align-items:center;justify-content:center;font-size:36px;color:#50575e}
.price{font-weight:600;color:#1d2327}
</style>
HTML;
folio_layout('封面工坊', '商城', $content, ['nav' => $nav]);
