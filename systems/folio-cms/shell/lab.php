<?php
/**
 * Folio CMS 共用运行库：会话、状态文件、上传、日志。
 * 产品运行时代码，不包含关卡说明。
 */
declare(strict_types=1);

function folio_boot(): void
{
    if (session_status() !== PHP_SESSION_ACTIVE) {
        session_name('folio_sid');
        session_start();
    }
}

function folio_var_dir(): string
{
    $dir = getenv('LAB_VAR') ?: '/var/www/var';
    if (!is_dir($dir)) {
        @mkdir($dir, 0770, true);
    }
    return $dir;
}

function folio_flag(): string
{
    $path = getenv('LAB_FLAG_FILE') ?: '/flag';
    return is_readable($path) ? trim((string)file_get_contents($path)) : '';
}

function folio_user(): ?array
{
    folio_boot();
    $user = $_SESSION['user'] ?? null;
    return is_array($user) ? $user : null;
}

function folio_login(string $username, string $role = 'admin', array $extra = []): void
{
    folio_boot();
    $_SESSION['user'] = array_merge(['username' => $username, 'role' => $role], $extra);
    session_regenerate_id(true);
}

function folio_logout(): void
{
    folio_boot();
    $_SESSION = [];
    if (ini_get('session.use_cookies')) {
        $p = session_get_cookie_params();
        setcookie(session_name(), '', time() - 42000, $p['path'], $p['domain'], $p['secure'], $p['httponly']);
    }
    session_destroy();
}

function folio_require_login(?string $role = null): array
{
    $user = folio_user();
    if ($user === null) {
        folio_redirect('/login.php?next=' . rawurlencode($_SERVER['REQUEST_URI'] ?? '/'));
    }
    if ($role !== null && ($user['role'] ?? '') !== $role && ($user['role'] ?? '') !== 'admin') {
        http_response_code(403);
        header('Content-Type: text/html; charset=utf-8');
        echo '<!doctype html><meta charset="utf-8"><title>无权限</title><p>当前账号没有访问该页面的权限。</p>';
        exit;
    }
    return $user;
}

function folio_e(string $value): string
{
    return htmlspecialchars($value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

function folio_state(string $name, array $default = []): array
{
    $file = folio_var_dir() . '/state/' . preg_replace('/[^a-z0-9_-]/i', '', $name) . '.json';
    if (!is_file($file)) {
        return $default;
    }
    $data = json_decode((string)file_get_contents($file), true);
    return is_array($data) ? $data : $default;
}

function folio_state_save(string $name, array $data): void
{
    $dir = folio_var_dir() . '/state';
    if (!is_dir($dir)) {
        @mkdir($dir, 0770, true);
    }
    $file = $dir . '/' . preg_replace('/[^a-z0-9_-]/i', '', $name) . '.json';
    file_put_contents($file, json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES), LOCK_EX);
}

function folio_log(string $line): void
{
    $dir = folio_var_dir() . '/logs';
    if (!is_dir($dir)) {
        @mkdir($dir, 0770, true);
    }
    $line = str_replace(["\r", "\n"], ' ', $line);
    file_put_contents($dir . '/audit.log', '[' . date('c') . '] ' . $line . PHP_EOL, FILE_APPEND | LOCK_EX);
}

/**
 * @return array{name:string,type:string,tmp_name:string,error:int,size:int}|null
 */
function folio_upload(string $field): ?array
{
    if (!isset($_FILES[$field]) || !is_array($_FILES[$field])) {
        return null;
    }
    $f = $_FILES[$field];
    if (($f['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_OK) {
        return null;
    }
    return $f;
}

function folio_safe_name(string $name): string
{
    $name = str_replace(["\0", '/', '\\'], '_', $name);
    $name = preg_replace('/[^\p{L}\p{N}._ -]/u', '_', $name) ?? 'file';
    $name = trim($name, " .\t\n\r\0\x0B");
    if ($name === '' || $name === '.' || $name === '..') {
        $name = 'file';
    }
    return $name;
}

function folio_mime(string $path): string
{
    $ext = strtolower(pathinfo($path, PATHINFO_EXTENSION));
    $map = [
        'png' => 'image/png', 'jpg' => 'image/jpeg', 'jpeg' => 'image/jpeg',
        'gif' => 'image/gif', 'webp' => 'image/webp', 'svg' => 'image/svg+xml',
        'txt' => 'text/plain; charset=utf-8', 'html' => 'text/html; charset=utf-8',
        'css' => 'text/css; charset=utf-8', 'js' => 'application/javascript; charset=utf-8',
        'json' => 'application/json', 'pdf' => 'application/pdf', 'xml' => 'application/xml',
        'zip' => 'application/zip', 'tar' => 'application/x-tar', 'gz' => 'application/gzip',
        'php' => 'text/plain; charset=utf-8', 'md' => 'text/markdown; charset=utf-8',
    ];
    return $map[$ext] ?? 'application/octet-stream';
}

/**
 * @return string[] 文件名列表（不含 . 与 ..）
 */
function folio_files(string $dir): array
{
    if (!is_dir($dir)) {
        return [];
    }
    $out = [];
    foreach (scandir($dir) ?: [] as $f) {
        if ($f === '.' || $f === '..' || str_starts_with($f, '.')) {
            continue;
        }
        $out[] = $f;
    }
    sort($out, SORT_NATURAL | SORT_FLAG_CASE);
    return $out;
}

function folio_redirect(string $to): never
{
    header('Location: ' . $to, true, 302);
    exit;
}

function folio_json(mixed $data, int $status = 200): never
{
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function folio_method(): string
{
    return strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET');
}

function folio_path(): string
{
    return parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
}

function folio_query(string $key, string $default = ''): string
{
    return is_string($_GET[$key] ?? null) ? (string)$_GET[$key] : $default;
}
