<?php
/**
 * Folio CMS · 封面工坊
 * 商品定制封面：浏览器把文件信息编码后随表单提交，服务端按图片内容校验。
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';
folio_boot();

$nav = folio_nav_items();
$nav['商城'] = '/shop.php';

$products = [
    'FOL-101' => ['name' => '岩灰马克杯', 'price' => 59, 'desc' => '哑光釉面，容量 350ml。', 'img' => '/_folio/assets/seed-mug.png'],
    'FOL-102' => ['name' => '亚麻手提袋', 'price' => 89, 'desc' => '加厚帆布，内置拉链袋。', 'img' => '/_folio/assets/seed-bag.png'],
    'FOL-103' => ['name' => '黄铜书签', 'price' => 39, 'desc' => '蚀刻刻度，附收纳卡。', 'img' => '/_folio/assets/seed-bookmark.png'],
];
$sku = (string)($_GET['sku'] ?? '');
$order = null;
if (isset($_SESSION['cover_orders'][$sku])) {
    $order = $_SESSION['cover_orders'][$sku];
}
$p = $products[$sku] ?? null;
if ($p === null) {
    $sku = 'FOL-101';
    $p = $products[$sku];
}
$saved = (string)($_GET['saved'] ?? '');
$notices = [];
if ($saved !== '') {
    $notices[] = ['type' => 'success', 'text' => '定制封面「' . folio_e(basename($saved)) . '」已保存到订单预览。'];
}
$errs = ['type' => '封面文件不是可识别的图片。', 'none' => '请选择封面文件。', 'size' => '封面文件超过 4 MB。', 'save' => '封面保存失败，请稍后重试。'];
if (isset($_GET['error']) && isset($errs[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errs[$_GET['error']]];
}

$cover = $order['cover'] ?? '';
$coverHtml = $cover !== ''
    ? '<div class="cover-preview"><img src="' . folio_e($cover) . '" alt="定制封面"></div>'
    : '<div class="cover-preview empty">尚未上传定制封面</div>';
$cartHtml = '';
if ($order !== null) {
    $cartHtml = '<div class="card"><h2 class="section-title">订单预览</h2>'
        . '<table class="wp-list"><tbody>'
        . '<tr><th>商品</th><td>' . folio_e($p['name']) . '（' . folio_e($sku) . '）</td></tr>'
        . '<tr><th>定制封面</th><td><a href="' . folio_e($cover) . '" target="_blank" rel="noopener">' . folio_e(basename($cover)) . '</a></td></tr>'
        . '<tr><th>单价</th><td>¥' . folio_e((string)$p['price']) . '</td></tr>'
        . '<tr><th>状态</th><td><span class="badge ok">待结算</span></td></tr>'
        . '</tbody></table><p class="hint">封面将在生产前由美工复核。</p></div>';
}

$content = <<<HTML
<h1 class="page-title">封面工坊</h1>
<p class="sub">为商品选择一张定制封面。上传后可在订单预览中核对效果。</p>
<div class="split">
  <div>
    <div class="card">
      <div class="product-head">{$coverHtml}
        <div><h2 class="section-title">{$p['name']}</h2>
        <p class="sub">SKU {$sku} · ¥{$p['price']}</p>
        <p>{$p['desc']}</p></div>
      </div>
      <form id="cover-form" action="/cover.php" method="post" enctype="multipart/form-data">
        <input type="hidden" name="sku" value="{$sku}">
        <input type="hidden" name="file_info" id="file-info">
        <div class="field"><label for="cover-file">定制封面</label><input id="cover-file" type="file" name="cover" accept="image/*"></div>
        <div class="hint">建议 1200 × 1200 像素，JPG / PNG / GIF，不超过 4 MB。</div>
        <div class="field"><button class="button button-primary" type="submit">保存到订单</button>
        <a class="button" href="/shop.php">返回商品列表</a></div>
      </form>
    </div>
    {$cartHtml}
  </div>
  <div class="card">
    <h2 class="section-title">制作说明</h2>
    <ul class="hint">
      <li>封面会按商品模具比例裁切，主体请居中。</li>
      <li>含大面积纯色的图案印色更稳定。</li>
      <li>提交后可在订单预览中打开原图确认。</li>
    </ul>
    <h2 class="section-title">最近定制</h2>
    <p class="hint">同一商品的封面以最后一次保存为准。</p>
  </div>
</div>
<style>
.product-head{display:flex;gap:16px;align-items:flex-start;margin-bottom:12px}
.cover-preview{width:180px;height:180px;flex:0 0 180px;border:1px solid #c3c4c7;border-radius:4px;background:#f6f7f7 center/cover no-repeat;display:flex;align-items:center;justify-content:center;color:#646970;font-size:12px;text-align:center;overflow:hidden}
.cover-preview img{max-width:100%;max-height:100%}
</style>
<script>
(function () {
  var input = document.getElementById('cover-file');
  var info = document.getElementById('file-info');
  var form = document.getElementById('cover-form');
  if (!input || !form) return;
  form.addEventListener('submit', function (e) {
    var f = input.files && input.files[0];
    if (!f) { e.preventDefault(); return; }
    info.value = btoa(JSON.stringify({ name: f.name, type: f.type, size: f.size }));
  });
})();
</script>
HTML;
folio_layout('封面工坊', '商城', $content, ['nav' => $nav, 'notices' => $notices]);
