<?php
/**
 * Folio CMS · 上传处理
 */
const MAX_BYTES = 5 * 1024 * 1024;
const ALLOWED_MIME = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];

function back(string $query): void {
    header('Location: /index.php?' . $query, true, 302);
    exit;
}

if (!isset($_FILES['file'])) {
    back('error=none');
}

$file = $_FILES['file'];

if ($file['error'] !== UPLOAD_ERR_OK) {
    back($file['error'] === UPLOAD_ERR_INI_SIZE || $file['error'] === UPLOAD_ERR_FORM_SIZE ? 'error=size' : 'error=move');
}

if ($file['size'] > MAX_BYTES) {
    back('error=size');
}

$mime = (string)$file['type'];
if (!in_array($mime, ALLOWED_MIME, true)) {
    back('error=type');
}

$name = basename($file['name']);
$target = __DIR__ . '/uploads/' . $name;

if (!move_uploaded_file($file['tmp_name'], $target)) {
    back('error=move');
}

back('uploaded=' . rawurlencode($name));
