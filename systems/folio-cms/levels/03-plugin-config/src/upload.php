<?php
/**
 * Folio CMS · 插件配置上传
 */
require __DIR__ . '/_folio/lab.php';

const MAX_BYTES = 2 * 1024 * 1024;
const BLOCKED_EXT = ['php', 'php3', 'php4', 'php5', 'phtml', 'pht', 'phar'];

function back(string $q): void {
    header('Location: /plugin.php?' . $q, true, 302);
    exit;
}

$id = preg_replace('/[^a-z0-9-]/', '', (string)($_POST['plugin'] ?? 'seo-toolkit'));
if ($id === '') { $id = 'seo-toolkit'; }
$file = folio_upload('config');
if ($file === null) { back('id=' . $id . '&error=none'); }
if ($file['size'] > MAX_BYTES) { back('id=' . $id . '&error=size'); }

$name = basename($file['name']);
$ext = strtolower(pathinfo($name, PATHINFO_EXTENSION));
if (in_array($ext, BLOCKED_EXT, true)) {
    back('id=' . $id . '&error=type');
}

$dir = __DIR__ . '/plugins/' . $id . '/assets';
if (!is_dir($dir)) { @mkdir($dir, 0775, true); }
if (!move_uploaded_file($file['tmp_name'], $dir . '/' . $name)) {
    back('id=' . $id . '&error=move');
}
back('id=' . $id . '&saved=' . rawurlencode($name));
