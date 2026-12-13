<?php
/**
 * Folio CMS · 文章
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

$user = folio_require_login('author');
$nav = folio_nav_items();
$nav['文章'] = '/index.php';

$articles = folio_state('articles', []);
if ($articles === []) {
    $articles = [
        ['id' => '1001', 'title' => '秋季新品预览', 'author' => 'author', 'cover' => '', 'status' => '草稿', 'updated' => '2026-11-28 10:20'],
        ['id' => '1002', 'title' => '门店陈列指南', 'author' => 'editor', 'cover' => '', 'status' => '已发布', 'updated' => '2026-11-21 16:05'],
    ];
    folio_state_save('articles', $articles);
}

$rows = '';
foreach ($articles as $a) {
    $cover = (string)($a['cover'] ?? '');
    $thumb = $cover !== ''
        ? '<a href="' . folio_e($cover) . '" target="_blank" rel="noopener"><img src="' . folio_e($cover) . '" alt="" style="width:72px;height:48px;object-fit:cover;border:1px solid #dcdcde;border-radius:3px"></a>'
        : '<span class="hint">未设置</span>';
    $rows .= '<tr><td><strong>' . folio_e((string)$a['title']) . '</strong><div class="hint">编号 ' . folio_e((string)$a['id']) . '</div></td>'
        . '<td>' . $thumb . '</td>'
        . '<td>' . folio_e((string)$a['author']) . '</td>'
        . '<td><span class="badge ' . ($a['status'] === '已发布' ? 'ok' : '') . '">' . folio_e((string)$a['status']) . '</span></td>'
        . '<td class="row-actions">' . folio_e((string)$a['updated']) . '</td>'
        . '<td><a class="button button-small" href="/import.php?article=' . rawurlencode((string)$a['id']) . '">导入封面</a></td></tr>';
}
$notices = [];
if (isset($_GET['imported'])) {
    $notices[] = ['type' => 'success', 'text' => '封面「' . folio_e((string)$_GET['imported']) . '」已导入并附加到文章。'];
}
$content = <<<HTML
<h1 class="page-title">文章</h1>
<p class="sub">当前账号：{$user['username']}（作者）。可以编辑自己的文章并从合作图库导入封面。</p>
<div class="card">
  <table class="wp-list"><thead><tr><th>标题</th><th>封面</th><th>作者</th><th>状态</th><th>更新时间</th><th>操作</th></tr></thead><tbody>{$rows}</tbody></table>
</div>
HTML;
folio_layout('文章', '文章', $content, ['nav' => $nav, 'notices' => $notices, 'user' => $user]);
