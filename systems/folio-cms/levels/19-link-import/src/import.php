<?php
/**
 * Folio CMS · 从合作图库导入封面
 */
require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';

const PARTNER_HOSTS = ['folio-19-partner'];
const UPLOAD_DIR = '/var/www/html/uploads';
const MAX_FETCH_BYTES = 4 * 1024 * 1024;

function import_allowed(string $url): bool
{
    $p = parse_url($url);
    if (!is_array($p) || !in_array(strtolower((string)($p['scheme'] ?? '')), ['http', 'https'], true)) {
        return false;
    }
    return in_array(strtolower((string)($p['host'] ?? '')), PARTNER_HOSTS, true);
}

function import_absolute(string $base, string $location): string
{
    if (preg_match('#^https?://#i', $location)) {
        return $location;
    }
    $p = parse_url($base);
    $origin = ($p['scheme'] ?? 'http') . '://' . ($p['host'] ?? '') . (isset($p['port']) ? ':' . $p['port'] : '');
    if (str_starts_with($location, '/')) {
        return $origin . $location;
    }
    $dir = rtrim(dirname((string)($p['path'] ?? '/')), '/');
    return $origin . $dir . '/' . $location;
}

/**
 * @return array{body:string,url:string,status:int}
 */
function import_fetch(string $url): array
{
    $current = $url;
    for ($hop = 0; $hop < 4; $hop++) {
        $ctx = stream_context_create([
            'http' => ['method' => 'GET', 'timeout' => 5, 'ignore_errors' => true, 'follow_location' => 0],
            'https' => ['method' => 'GET', 'timeout' => 5, 'ignore_errors' => true, 'follow_location' => 0],
        ]);
        $body = @file_get_contents($current, false, $ctx);
        $headers = $http_response_header ?? [];
        $status = 0;
        $location = '';
        foreach ($headers as $h) {
            if (preg_match('#^HTTP/\S+\s+(\d+)#', $h, $m)) {
                $status = (int)$m[1];
            }
            if (stripos($h, 'Location:') === 0) {
                $location = trim(substr($h, 9));
            }
        }
        if ($status >= 300 && $status < 400 && $location !== '') {
            $current = import_absolute($current, $location);
            continue;
        }
        return ['body' => is_string($body) ? $body : '', 'url' => $current, 'status' => $status];
    }
    return ['body' => '', 'url' => $current, 'status' => 508];
}

function import_back(string $query): void
{
    header('Location: /import.php?' . $query, true, 302);
    exit;
}

$user = folio_require_login('author');
$nav = folio_nav_items();
$nav['文章'] = '/index.php';
$articles = folio_state('articles', []);
$id = (string)($_GET['article'] ?? $_POST['article'] ?? '');
$index = -1;
foreach ($articles as $i => $a) {
    if ((string)$a['id'] === $id) {
        $index = $i;
        break;
    }
}
if ($index < 0) {
    http_response_code(404);
    folio_layout('文章不存在', '文章', '<h1 class="page-title">文章不存在</h1><p class="sub"><a href="/index.php">返回文章列表</a></p>', ['nav' => $nav, 'user' => $user]);
    exit;
}
$article = $articles[$index];

$errors = [
    'empty' => '请填写图库地址。',
    'host' => '该地址不在合作图库范围内。',
    'fetch' => '图库没有返回可用的封面内容。',
    'save' => '封面保存失败，请稍后重试。',
];
$notices = [];
if (isset($_GET['imported'])) {
    $notices[] = ['type' => 'success', 'text' => '封面「' . folio_e((string)$_GET['imported']) . '」已导入。'];
}
if (isset($_GET['error']) && isset($errors[$_GET['error']])) {
    $notices[] = ['type' => 'error', 'text' => $errors[$_GET['error']]];
}

if (folio_method() === 'POST') {
    $url = trim((string)($_POST['url'] ?? ''));
    if ($url === '') {
        import_back('article=' . rawurlencode($id) . '&error=empty');
    }
    if (!import_allowed($url)) {
        import_back('article=' . rawurlencode($id) . '&error=host');
    }
    $result = import_fetch($url);
    if ($result['status'] !== 200 || $result['body'] === '' || strlen($result['body']) > MAX_FETCH_BYTES) {
        import_back('article=' . rawurlencode($id) . '&error=fetch');
    }
    $path = (string)(parse_url($result['url'], PHP_URL_PATH) ?: '/cover');
    $name = basename($path);
    $name = preg_replace('/[^A-Za-z0-9._-]/', '_', $name) ?? 'cover';
    if ($name === '' || $name === '.' || $name === '..') {
        $name = 'cover';
    }
    if (!is_dir(UPLOAD_DIR)) {
        @mkdir(UPLOAD_DIR, 0775, true);
    }
    if (file_put_contents(UPLOAD_DIR . '/' . $name, $result['body']) === false) {
        import_back('article=' . rawurlencode($id) . '&error=save');
    }
    @chmod(UPLOAD_DIR . '/' . $name, 0644);
    $articles[$index]['cover'] = '/uploads/' . $name;
    $articles[$index]['updated'] = date('Y-m-d H:i');
    folio_state_save('articles', $articles);
    folio_log('cover import ' . $id . ' ' . $url . ' -> ' . $result['url'] . ' ' . $name);
    import_back('article=' . rawurlencode($id) . '&imported=' . rawurlencode($name));
}

$currentCover = (string)($article['cover'] ?? '');
$preview = $currentCover !== ''
    ? '<img src="' . folio_e($currentCover) . '" alt="" style="max-width:280px;border:1px solid #c3c4c7;border-radius:3px">'
    : '<p class="hint">当前文章还没有封面。</p>';
$content = <<<HTML
<div class="page-header"><h1 class="page-title">导入封面</h1><a class="button" href="/index.php">返回文章列表</a></div>
<p class="sub">《{$article['title']}》 · 从合作图库选择封面，导入后立即生效。</p>
<div class="split">
  <div class="card">
    <h2 class="section-title">图库地址</h2>
    <form method="post" action="/import.php">
      <input type="hidden" name="article" value="{$id}">
      <div class="field"><label for="url">封面地址</label>
        <input id="url" type="text" name="url" style="width:100%" value="http://folio-19-partner:8080/cover.svg" placeholder="http://folio-19-partner:8080/cover.svg" required>
        <div class="hint">仅支持合作图库 folio-19-partner 的地址。</div>
      </div>
      <div class="field"><button class="button button-primary" type="submit">导入封面</button></div>
    </form>
    <h2 class="section-title">合作图库</h2>
    <p class="hint">常用封面：<code>http://folio-19-partner:8080/cover.svg</code></p>
    <p class="hint">季节专题：<code>http://folio-19-partner:8080/seasonal-cover</code></p>
  </div>
  <div class="card"><h2 class="section-title">当前封面</h2>{$preview}</div>
</div>
HTML;
folio_layout('导入封面', '文章', $content, ['nav' => $nav, 'notices' => $notices, 'user' => $user]);
