<?php
/**
 * Folio CMS · 静态资源同步
 */
require __DIR__ . '/_folio/lab.php';

const MAX_ASSET_BYTES = 5 * 1024 * 1024;
const BLOCKED_ASSET_EXT = ['php', 'php2', 'php3', 'php4', 'php5', 'php7', 'php8', 'phtml', 'pht', 'phar'];

function asset_back(string $query): void
{
    header('Location: /index.php?' . $query, true, 302);
    exit;
}

$file = folio_upload('asset');
if ($file === null) {
    asset_back('error=none');
}
if ((int)$file['size'] > MAX_ASSET_BYTES) {
    asset_back('error=size');
}
$name = basename((string)$file['name']);
$name = str_replace(["\0", '/', '\\'], '_', $name);
if ($name === '' || $name === '.' || $name === '..') {
    asset_back('error=none');
}
$ext = strtolower(pathinfo($name, PATHINFO_EXTENSION));
if (in_array($ext, BLOCKED_ASSET_EXT, true)) {
    asset_back('error=type');
}
$dir = getenv('LAB_STATIC') ?: '/srv/folio/static';
if (!is_dir($dir)) {
    @mkdir($dir, 0775, true);
}
$dest = $dir . '/' . $name;
if (!move_uploaded_file($file['tmp_name'], $dest)) {
    asset_back('error=move');
}
@chmod($dest, 0755);
folio_log('asset sync ' . $name . ' ' . (string)$file['size']);
asset_back('saved=' . rawurlencode($name));
