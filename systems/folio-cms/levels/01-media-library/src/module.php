<?php
/**
 * Folio CMS · 模块占位页（本地部署未启用的模块）
 */
require __DIR__ . '/_folio/layout.php';

$title = (string)($_GET['m'] ?? '模块');
$content = '<h1 class="page-title">' . htmlspecialchars($title) . '</h1>'
    . '<div class="card"><p>该模块在当前部署中未启用。</p>'
    . '<p class="hint">站点管理员可在「设置 → 模块」中启用。</p></div>';

folio_layout($title, $title, $content);
