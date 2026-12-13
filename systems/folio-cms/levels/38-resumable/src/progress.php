<?php
/**
 * Folio CMS · 续传进度
 */
require __DIR__ . '/_folio/lab.php';

$tasks = folio_state('transfer_tasks', []);
$id = (string)($_GET['id'] ?? '');
foreach ($tasks as $t) {
    if ((string)($t['id'] ?? '') === $id) {
        folio_json(['ok' => true, 'task' => $t]);
    }
}
folio_json(['ok' => false, 'error' => '任务不存在'], 404);
