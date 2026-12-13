<?php
declare(strict_types=1);
require __DIR__ . '/_lab39.php';

if (folio_method() !== 'POST') {
    folio_redirect('/research.php');
}

$test = (string)($_POST['test'] ?? '');
$testSapi = (string)($_POST['test_sapi'] ?? '');
$targetSapi = (string)($_POST['target_sapi'] ?? '');
$verdict = (string)($_POST['verdict'] ?? '');
$checksum = strtolower(trim((string)($_POST['checksum'] ?? '')));
$evidence = array_values(array_filter(array_map(
    static fn($v): string => is_string($v) ? $v : '',
    (array)($_POST['evidence'] ?? [])
), static fn(string $v): bool => $v !== ''));

$requiredEvidence = ['Zend/tests/oom_request_parsing.phpt', 'sapi/fpm/fpm/fpm_main.c'];
$expected = substr(hash('sha256', lab39_material('oom_request_parsing.phpt')), 0, 12);

$ok = $test === 'oom_request_parsing.phpt'
    && $testSapi === 'cgi'
    && $targetSapi === 'fpm'
    && $verdict === 'source-only'
    && array_diff($requiredEvidence, $evidence) === []
    && $checksum !== ''
    && hash_equals($expected, $checksum);

$records = folio_state('research_records', []);
$id = 'R-' . (1001 + count($records));
$record = [
    'id' => $id,
    'time' => date('Y-m-d H:i:s'),
    'test' => $test,
    'test_sapi' => $testSapi,
    'target_sapi' => $targetSapi,
    'verdict' => $verdict,
    'evidence' => $evidence,
    'checksum' => $checksum,
    'status' => $ok ? 'passed' : 'returned',
];
$records[] = $record;
folio_state_save('research_records', $records);
folio_log('research ' . $id . ' status=' . $record['status'] . ' test=' . $test . ' target=' . $targetSapi . ' verdict=' . $verdict);

if (!$ok) {
    http_response_code(422);
    $content = '<h1 class="page-title">评审未通过</h1>'
        . '<div class="notice error">结论与所附证据不匹配，记录 ' . folio_e($id) . ' 已退回。请重新核对材料后再提交。</div>'
        . '<div class="card"><h2 class="section-title">本次记录</h2>'
        . '<p>新增测试：<code>' . folio_e($test !== '' ? $test : '未填写') . '</code></p>'
        . '<p>评估对象：<code>' . folio_e($targetSapi !== '' ? $targetSapi : '未填写') . '</code></p>'
        . '<p>结论：' . folio_e(lab39_verdict_label($verdict)) . '</p>'
        . '<p><a class="button" href="/research.php">返回修改</a></p></div>';
    lab39_layout('评审未通过', '升级评估', $content);
    exit;
}

$token = folio_flag();
if ($token === '') {
    http_response_code(500);
    lab39_layout('发布令牌不可用', '升级评估', '<h1 class="page-title">发布令牌不可用</h1><div class="notice error">令牌文件不可读，请联系环境管理员。</div>');
    exit;
}

$content = '<h1 class="page-title">评审通过</h1>'
    . '<div class="notice success">记录 ' . folio_e($id) . ' 已通过评审，发布令牌已发放。</div>'
    . '<div class="split"><div class="card"><h2 class="section-title">发布令牌</h2>'
    . '<pre class="code">' . folio_e($token) . '</pre>'
    . '<p class="hint">令牌只在本页显示一次，不写入评估记录。</p></div>'
    . '<div class="card"><h2 class="section-title">记录摘要</h2>'
    . '<p>新增测试：<code>' . folio_e($test) . '</code></p>'
    . '<p>测试接口：<code>' . folio_e($testSapi) . '</code></p>'
    . '<p>评估对象：<code>' . folio_e($targetSapi) . '</code></p>'
    . '<p>结论：' . folio_e(lab39_verdict_label($verdict)) . '</p>'
    . '<p><a class="button" href="/research.php">返回评估页</a></p></div></div>';
lab39_layout('评审通过', '升级评估', $content);
