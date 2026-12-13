<?php
/**
 * Folio CMS 后台外壳：顶部管理条 + 左侧菜单 + 内容区。
 * 供所有 Folio CMS 关卡共用。
 */
function folio_nav_items(): array
{
    return [
        '仪表盘' => '/',
        '媒体库' => '/index.php',
        '主题' => '/module.php?m=主题',
        '插件' => '/module.php?m=插件',
        '表单' => '/module.php?m=表单',
        '用户' => '/module.php?m=用户',
        '设置' => '/module.php?m=设置',
    ];
}

/**
 * 仪表盘：站点状态、素材计数、最近文件与快捷入口。
 * 由各关的 dashboard 页调用，参数是当前站点可见的上传目录。
 */
function folio_dashboard_page(string $uploadsDir): void
{
    $files = [];
    if (is_dir($uploadsDir)) {
        foreach (scandir($uploadsDir) ?: [] as $f) {
            if ($f === '.' || $f === '..' || str_starts_with($f, '.')) {
                continue;
            }
            $files[] = $f;
        }
    }
    usort($files, static fn(string $a, string $b): int => (filemtime($uploadsDir . '/' . $b) ?: 0) <=> (filemtime($uploadsDir . '/' . $a) ?: 0));
    $recent = array_slice($files, 0, 6);
    $totalBytes = 0;
    foreach ($files as $f) {
        $totalBytes += (int)@filesize($uploadsDir . '/' . $f);
    }
    $esc = static fn(string $v): string => htmlspecialchars($v, ENT_QUOTES, 'UTF-8');
    $rows = '';
    foreach ($recent as $f) {
        $rows .= '<tr><td><a href="/uploads/' . rawurlencode($f) . '" target="_blank" rel="noopener">' . $esc($f) . '</a></td>'
            . '<td class="row-actions">' . $esc(strtoupper(pathinfo($f, PATHINFO_EXTENSION) ?: '—')) . '</td>'
            . '<td class="row-actions">' . ($totalBytes > 0 ? date('Y-m-d H:i', (int)@filemtime($uploadsDir . '/' . $f)) : '—') . '</td></tr>';
    }
    if ($rows === '') {
        $rows = '<tr><td colspan="3" class="hint">还没有上传过文件。</td></tr>';
    }
    $content = '<h1 class="page-title">仪表盘</h1>'
        . '<p class="sub">站点概况、最近素材与常用入口。</p>'
        . '<div class="stat-row">'
        . '<div class="stat"><span class="n">' . count($files) . '</span><span class="l">媒体文件</span></div>'
        . '<div class="stat"><span class="n">' . number_format($totalBytes / 1024, 0) . ' KB</span><span class="l">素材占用</span></div>'
        . '<div class="stat"><span class="n">0</span><span class="l">待审内容</span></div>'
        . '<div class="stat"><span class="n">正常</span><span class="l">站点状态</span></div>'
        . '</div>'
        . '<div class="split"><div class="card"><h2 class="section-title">最近素材</h2>'
        . '<table class="wp-list"><thead><tr><th>文件</th><th>类型</th><th>上传时间</th></tr></thead><tbody>' . $rows . '</tbody></table></div>'
        . '<div class="card"><h2 class="section-title">快捷操作</h2>'
        . '<p><a class="button button-primary" href="/media-new.php">添加新媒体</a></p>'
        . '<p><a class="button" href="/index.php">打开媒体库</a></p>'
        . '<p class="hint">站点配置与模块管理请在左侧菜单进入。发布内容前请确认素材已入库。</p>'
        . '</div></div>';
    folio_layout('仪表盘', '仪表盘', $content);
}

function folio_layout(string $title, string $active, string $content, array $opt = []): void
{
    $site = $opt['site'] ?? 'Folio 演示站点';
    $nav = $opt['nav'] ?? folio_nav_items();
    $notices = $opt['notices'] ?? [];
    $head = $opt['head'] ?? '';
    $scripts = $opt['scripts'] ?? '';
    $user = $opt['user'] ?? null;
    if (is_array($user)) {
        $userName = (string)($user['username'] ?? 'admin');
    } else {
        $userName = (string)($user ?? 'admin');
    }
    $esc = function (string $v): string {
        return function_exists('folio_e') ? folio_e($v) : htmlspecialchars($v, ENT_QUOTES, 'UTF-8');
    };
    ?>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title><?= $esc($title) ?> ‹ <?= $esc($site) ?></title>
<link rel="stylesheet" href="/_folio/assets/admin.css">
<?= $head ?>
<script src="/_folio/assets/admin.js" defer></script>
</head>
<body>
<div id="folio-adminbar">
  <span class="brand">Folio CMS</span>
  <span class="site"><?= $esc($site) ?></span>
  <span class="spacer"></span>
  <?php if ($userName !== ''): ?><span class="me">你好，<?= $esc($userName) ?></span><?php endif; ?>
  <a class="bar-link" href="/">站点首页</a>
</div>
<div id="folio-wrap">
  <nav id="folio-sidebar">
    <div class="group">站点</div>
    <ul>
    <?php foreach ($nav as $label => $href): ?>
      <li><a href="<?= $esc((string)$href) ?>" class="<?= $label === $active ? 'active' : '' ?>"><?= $esc((string)$label) ?></a></li>
    <?php endforeach; ?>
    </ul>
  </nav>
  <main id="folio-main">
    <?php foreach ($notices as $n): ?>
      <div class="notice <?= $esc((string)($n['type'] ?? '')) ?>"><?= $n['text'] ?? '' ?></div>
    <?php endforeach; ?>
    <?= $content ?>
    <footer class="folio-footer">Folio CMS 3.8.2 · 页面生成时间 <?= number_format(microtime(true) - ($_SERVER['REQUEST_TIME_FLOAT'] ?? microtime(true)), 3) ?>s</footer>
  </main>
</div>
<?= $scripts ?>
</body>
</html>
<?php
}
