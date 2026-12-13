<?php
/**
 * Folio CMS · 主题预览图投稿
 */
const MAX_BYTES = 5 * 1024 * 1024;
const BLOCKED_EXT = ['php', 'php3', 'php4', 'phtml', 'pht'];

function back(string $q): void {
    header('Location: /themes.php?' . $q, true, 302);
    exit;
}

if (!isset($_FILES['preview'])) {
    back('error=none');
}
$file = $_FILES['preview'];
if ($file['error'] !== UPLOAD_ERR_OK) {
    back('error=move');
}
if ($file['size'] > MAX_BYTES) {
    back('error=size');
}

$name = basename($file['name']);
$ext = strtolower(pathinfo($name, PATHINFO_EXTENSION));
if (in_array($ext, BLOCKED_EXT, true)) {
    back('error=ext');
}

$dir = __DIR__ . '/uploads/themes';
if (!is_dir($dir)) {
    mkdir($dir, 0775, true);
}
if (!move_uploaded_file($file['tmp_name'], $dir . '/' . $name)) {
    back('error=move');
}

back('submitted=' . rawurlencode($name));
