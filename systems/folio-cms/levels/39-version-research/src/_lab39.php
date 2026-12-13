<?php
declare(strict_types=1);

require __DIR__ . '/_folio/lab.php';
require __DIR__ . '/_folio/layout.php';
require __DIR__ . '/data/materials.php';

function lab39_nav(): array
{
    return [
        '系统更新' => '/index.php',
        '版本与材料' => '/versions.php',
        '回归测试' => '/tests.php',
        '运行接口' => '/sapi.php',
        '升级评估' => '/research.php',
    ];
}

function lab39_layout(string $title, string $active, string $content, array $opt = []): void
{
    $opt['nav'] = lab39_nav();
    $opt['site'] = $opt['site'] ?? 'Folio CMS · 运行时维护';
    folio_layout($title, $active, $content, $opt);
}

function lab39_status_badge(string $status): string
{
    if ($status === 'passed') {
        return '<span class="badge ok">已通过</span>';
    }
    return '<span class="badge bad">已退回</span>';
}

function lab39_verdict_label(string $verdict): string
{
    return [
        'covered' => '已由新增回归测试覆盖',
        'source-only' => '仅源码分析，未经该接口回归测试覆盖',
        'not-applicable' => '不适用，无需评估',
    ][$verdict] ?? '—';
}
