<?php
/**
 * Folio CMS · 登记续传任务
 */
require __DIR__ . '/_folio/lab.php';

function back(string $query): void {
    header('Location: /index.php?' . $query, true, 302);
    exit;
}

if (folio_method() !== 'POST') {
    back('');
}
$name = trim((string)($_POST['name'] ?? ''));
$size = max(1, (int)($_POST['size'] ?? 1));
if ($name === '') {
    back('error=none');
}
$tasks = folio_state('transfer_tasks', []);
$id = (string)(7000 + count($tasks) + 1);
$tasks[] = ['id' => $id, 'name' => $name, 'size' => $size, 'received' => 0, 'time' => date('c')];
folio_state_save('transfer_tasks', $tasks);
folio_log('task create ' . $id . ' ' . $name);
back('created=' . rawurlencode($id));
