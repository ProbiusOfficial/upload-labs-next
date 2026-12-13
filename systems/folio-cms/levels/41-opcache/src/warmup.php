<?php
/**
 * Folio CMS · 缓存预热提交
 */
require __DIR__ . '/_folio/lab.php';

const WARM_TARGETS = ['private/admin.php', 'index.php'];

function warm_back(string $query): void
{
    header('Location: /index.php?' . $query, true, 302);
    exit;
}

if (folio_method() !== 'POST') {
    warm_back('');
}
$target = (string)($_POST['target'] ?? '');
if (!in_array($target, WARM_TARGETS, true)) {
    warm_back('error=target');
}
$ok = @opcache_compile_file('/var/www/html/' . $target);
if (!$ok) {
    warm_back('error=compile');
}
warm_back('warmed=' . rawurlencode($target));
