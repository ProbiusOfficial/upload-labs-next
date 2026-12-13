<?php
/**
 * Folio CMS · 目录同步上传
 */
require __DIR__ . '/_folio/lab.php';

const MAX_PACKAGE_BYTES = 5 * 1024 * 1024;
const SITE_DIR = '/var/www/html/site';

function sync_back(string $query): void
{
    header('Location: /index.php?' . $query, true, 302);
    exit;
}

$file = folio_upload('package');
if ($file === null) {
    sync_back('error=none');
}
if ((int)$file['size'] > MAX_PACKAGE_BYTES) {
    sync_back('error=size');
}
$name = basename((string)$file['name']);
if (strtolower(pathinfo($name, PATHINFO_EXTENSION)) !== 'tar') {
    sync_back('error=type');
}

$tasks = folio_state('sync_tasks', []);
$id = (string)(9000 + count($tasks) + 1);
$work = folio_var_dir() . '/sync';
if (!is_dir($work)) {
    @mkdir($work, 0770, true);
}
$tar = $work . '/' . $id . '.tar';
if (!move_uploaded_file($file['tmp_name'], $tar)) {
    sync_back('error=extract');
}

$cmd = 'python3 /usr/local/bin/folio-sync.py ' . escapeshellarg($tar) . ' ' . escapeshellarg(SITE_DIR) . ' 2>&1';
$lines = [];
$code = 1;
exec($cmd, $lines, $code);
$result = json_decode(trim((string)(end($lines) ?: '')), true);
if ($code !== 0 || !is_array($result) || empty($result['ok'])) {
    $reason = is_array($result) && isset($result['error']) ? (string)$result['error'] : 'extract';
    if (!in_array($reason, ['path', 'size', 'count', 'open', 'extract'], true)) {
        $reason = 'extract';
    }
    sync_back('error=' . rawurlencode($reason));
}

$tasks[] = [
    'id' => $id,
    'package' => $name,
    'entries' => (int)($result['entries'] ?? 0),
    'time' => date('Y-m-d H:i'),
];
folio_state_save('sync_tasks', $tasks);
folio_log('sync apply ' . $id . ' ' . $name . ' entries=' . (int)($result['entries'] ?? 0));
sync_back('synced=' . rawurlencode($name));
