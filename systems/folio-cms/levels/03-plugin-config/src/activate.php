<?php
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';
$id = preg_replace('/[^a-z0-9-]/', '', (string)($_GET['id'] ?? ''));
$state = folio_state('plugins', []);
$state[$id]['active'] = !(bool)($state[$id]['active'] ?? false);
folio_state_save('plugins', $state);
folio_redirect('/index.php');
