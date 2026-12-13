<?php
/**
 * Folio CMS · 素材秒传接口
 * 客户端先算内容摘要；服务端按摘要查重，未命中则暂存、校验、再归档。
 */
require __DIR__ . '/_folio/lab.php';

const MAX_BYTES = 8 * 1024 * 1024;
const PENDING_TTL_US = 900000;

header('Content-Type: application/json; charset=utf-8');

function reply(array $data, int $status = 200): never {
    http_response_code($status);
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

if (folio_method() !== 'POST') {
    reply(['ok' => false, 'error' => '仅支持提交上传任务'], 405);
}

$file = folio_upload('file');
if ($file === null) {
    reply(['ok' => false, 'error' => '没有收到文件'], 400);
}
if ($file['size'] > MAX_BYTES) {
    reply(['ok' => false, 'error' => '文件超过 8 MB'], 413);
}

$hash = strtolower((string)($_POST['hash'] ?? ''));
if (!preg_match('/^[a-f0-9]{64}$/', $hash)) {
    reply(['ok' => false, 'error' => '摘要格式不正确'], 400);
}

$name = trim((string)($_POST['name'] ?? $file['name']));
if ($name === '') {
    $name = 'asset';
}
$ext = strtolower(pathinfo($name, PATHINFO_EXTENSION));
$stored = folio_state('instant_assets', []);

foreach ($stored as $item) {
    if (($item['hash'] ?? '') === $hash && is_file(__DIR__ . '/uploads/' . ($item['file'] ?? ''))) {
        folio_log('instant hit ' . $hash . ' ' . ($item['file'] ?? ''));
        reply(['ok' => true, 'instant' => true, 'file' => $item['file']]);
    }
}

$pendingDir = __DIR__ . '/uploads/pending';
if (!is_dir($pendingDir)) {
    @mkdir($pendingDir, 0775, true);
}
$pending = $pendingDir . '/' . $hash . ($ext !== '' ? '.' . $ext : '');
if (!move_uploaded_file($file['tmp_name'], $pending)) {
    reply(['ok' => false, 'error' => '暂存失败，请稍后重试'], 500);
}

/* 暂存后进入内容校验：真实类型、尺寸与安全基线。 */
usleep(PENDING_TTL_US);

$isImage = false;
$info = @getimagesize($pending);
if (is_array($info) && ($info[0] ?? 0) > 0 && ($info[1] ?? 0) > 0) {
    $isImage = true;
}

if (!$isImage) {
    @unlink($pending);
    folio_log('instant reject ' . $hash . ' ' . $name);
    reply(['ok' => false, 'error' => '文件内容不是可识别的图片'], 422);
}

$finalName = folio_safe_name($name);
if (preg_match('/\.(php|phtml|phar|cgi|py|sh)$/i', $finalName)) {
    $finalName .= '.png';
}
$target = __DIR__ . '/uploads/' . $finalName;
if (!@rename($pending, $target)) {
    @unlink($pending);
    reply(['ok' => false, 'error' => '归档失败，请稍后重试'], 500);
}

$stored[] = ['hash' => $hash, 'file' => $finalName, 'time' => date('c')];
folio_state_save('instant_assets', $stored);
folio_log('instant store ' . $hash . ' ' . $finalName);
reply(['ok' => true, 'instant' => false, 'file' => $finalName]);
