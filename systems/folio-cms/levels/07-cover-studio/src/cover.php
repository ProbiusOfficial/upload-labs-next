<?php
/**
 * Folio CMS · 定制封面保存
 */
require __DIR__ . '/_folio/lab.php';

const MAX_BYTES = 4 * 1024 * 1024;
const PRODUCTS = ['FOL-101', 'FOL-102', 'FOL-103'];

function back(string $sku, string $query): void {
    header('Location: /product.php?sku=' . rawurlencode($sku) . '&' . $query, true, 302);
    exit;
}

$sku = (string)($_POST['sku'] ?? '');
if (!in_array($sku, PRODUCTS, true)) {
    $sku = 'FOL-101';
}
$file = folio_upload('cover');
if ($file === null) {
    back($sku, 'error=none');
}
if ($file['size'] > MAX_BYTES) {
    back($sku, 'error=size');
}

/* 客户端提交的文件信息：名称、类型与大小。 */
$info = json_decode((string)base64_decode((string)($_POST['file_info'] ?? ''), true), true);
if (!is_array($info)) {
    $info = ['name' => $file['name'], 'type' => $file['type'], 'size' => $file['size']];
}
$name = basename((string)($info['name'] ?? $file['name']));
if ($name === '' || $name === '.' || $name === '..') {
    $name = 'cover.png';
}

$data = (string)file_get_contents($file['tmp_name']);
$size = @getimagesizefromstring($data);
if (!is_array($size) || ($size[0] ?? 0) < 1 || ($size[1] ?? 0) < 1) {
    back($sku, 'error=type');
}

$mediaDir = __DIR__ . '/media';
if (!is_dir($mediaDir)) {
    @mkdir($mediaDir, 0775, true);
}
$target = $mediaDir . '/' . $name;
if (!move_uploaded_file($file['tmp_name'], $target)) {
    back($sku, 'error=save');
}
@chmod($target, 0644);

folio_boot();
$_SESSION['cover_orders'][$sku] = [
    'cover' => '/media/' . rawurlencode($name),
    'name' => $name,
    'type' => (string)($info['type'] ?? ''),
    'time' => date('c'),
];
folio_log('cover save ' . $sku . ' ' . $name . ' ' . ($info['type'] ?? ''));
back($sku, 'saved=' . rawurlencode($name));
