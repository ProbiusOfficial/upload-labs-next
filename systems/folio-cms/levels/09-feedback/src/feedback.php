<?php
/**
 * Folio CMS · 反馈提交
 */
require __DIR__ . '/_folio/lab.php';

const MAX_BYTES = 3 * 1024 * 1024;

function back(string $query): void {
    header('Location: /index.php?' . $query, true, 302);
    exit;
}

if (folio_method() !== 'POST') {
    back('');
}
$subject = trim((string)($_POST['subject'] ?? ''));
$message = trim((string)($_POST['message'] ?? ''));
if ($subject === '' || $message === '') {
    back('error=none');
}
$contact = trim((string)($_POST['contact'] ?? ''));

$attachment = '';
$file = folio_upload('attachment');
if ($file !== null) {
    if ($file['size'] > MAX_BYTES) {
        back('error=size');
    }
    $name = trim(basename((string)$file['name']));
    if ($name === '' || $name === '.' || $name === '..') {
        back('error=type');
    }
    $dir = __DIR__ . '/uploads';
    if (!is_dir($dir)) { @mkdir($dir, 0775, true); }
    if (!move_uploaded_file($file['tmp_name'], $dir . '/' . $name)) {
        back('error=save');
    }
    @chmod($dir . '/' . $name, 0644);
    $attachment = $name;
}

$tickets = folio_state('tickets', []);
$id = (string)(1000 + count($tickets) + 1);
$tickets[] = [
    'id' => $id,
    'subject' => $subject,
    'contact' => $contact,
    'message' => $message,
    'attachment' => $attachment,
    'status' => '待处理',
    'time' => date('c'),
];
folio_state_save('tickets', $tickets);
folio_log('ticket ' . $id . ' ' . $subject . ' ' . $attachment);
back('sent=' . rawurlencode($id));
