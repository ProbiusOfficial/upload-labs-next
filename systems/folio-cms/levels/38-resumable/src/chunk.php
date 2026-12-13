<?php
/**
 * Folio CMS · 上传数据块
 * 维护期间只登记进度，不保存文件。
 */
require __DIR__ . '/_folio/lab.php';

header('Content-Type: text/plain; charset=utf-8');
http_response_code(403);
echo '文件数据通道正在维护，暂不接收数据块。';
folio_log('chunk rejected ' . ($_SERVER['REMOTE_ADDR'] ?? ''));
