<?php
/**
 * Folio CMS · 作者登录
 */
require __DIR__ . '/_folio/lab.php';

$error = '';
if (folio_method() === 'POST') {
    $username = trim((string)($_POST['username'] ?? ''));
    $password = (string)($_POST['password'] ?? '');
    $users = ['author' => 'folio2025', 'editor' => 'folio2025'];
    if (isset($users[$username]) && hash_equals($users[$username], $password)) {
        folio_login($username, $username === 'editor' ? 'editor' : 'author');
        folio_redirect('/index.php');
    }
    $error = '账号或密码不正确。';
}
$esc = static fn(string $v): string => htmlspecialchars($v, ENT_QUOTES, 'UTF-8');
?>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>登录 ‹ Folio CMS</title>
<link rel="stylesheet" href="/_folio/assets/admin.css">
<style>
body{background:#f0f0f1;display:flex;align-items:center;justify-content:center;min-height:100vh}
.login{width:340px;background:#fff;border:1px solid #c3c4c7;border-radius:4px;padding:26px 24px;box-shadow:0 1px 3px rgba(0,0,0,.04)}
.login h1{font-size:20px;font-weight:600;margin:0 0 4px;text-align:center}
.login p.sub{text-align:center;margin:0 0 18px}
.login .field input{width:100%}
.login .button-primary{width:100%;margin-top:6px}
.login .demo{margin-top:16px;padding-top:12px;border-top:1px solid #dcdcde;font-size:12px;color:#646970}
</style>
</head>
<body>
<div class="login">
  <h1>Folio CMS</h1>
  <p class="sub">作者工作台</p>
  <?php if ($error !== ''): ?><div class="notice error"><?= $esc($error) ?></div><?php endif; ?>
  <form method="post" action="/login.php">
    <div class="field"><label for="u">账号</label><input id="u" type="text" name="username" autocomplete="username" required></div>
    <div class="field"><label for="p">密码</label><input id="p" type="password" name="password" autocomplete="current-password" required></div>
    <div class="field"><button class="button button-primary" type="submit">登录</button></div>
  </form>
  <div class="demo">演示账号：author / folio2025</div>
</div>
</body>
</html>
