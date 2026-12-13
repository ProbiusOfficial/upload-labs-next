<?php
declare(strict_types=1);

/**
 * 第 39 关材料清单：元数据来自 php-src 的 php-8.5.11 / php-8.5.12 标签。
 * 摘录文件由 Dockerfile 复制到 /srv/materials，不放在 Web 根内。
 */
function lab39_files(): array
{
    return [
        'zend_alloc' => [
            'path' => 'Zend/zend_alloc.c',
            'label' => '内存分配器',
            'v811' => ['bytes' => 109313, 'sha256' => 'ad436db77a81c496a307ae127566bd7dda00340e24bf0c450a39c26fea6c1cf9'],
            'v812' => ['bytes' => 120349, 'sha256' => '082d69a789f071accdf3cc120817fcb225e29caae13141151ef7135fc42c519e'],
        ],
        'fpm_main' => [
            'path' => 'sapi/fpm/fpm/fpm_main.c',
            'label' => 'FPM 主循环',
            'v811' => ['bytes' => 59397, 'sha256' => '39ab40df3a70e1e9ae5bfb7cad5586e9e65dd189f1763df055598d695e8541c2'],
            'v812' => ['bytes' => 59397, 'sha256' => '39ab40df3a70e1e9ae5bfb7cad5586e9e65dd189f1763df055598d695e8541c2'],
        ],
        'apache_sapi' => [
            'path' => 'sapi/apache2handler/sapi_apache2.c',
            'label' => 'Apache 接口',
            'v811' => ['bytes' => 21280, 'sha256' => 'f83a02da59e68fe7d831e09470cbda687fea810175e29eb3f7c91336983491fb'],
            'v812' => ['bytes' => 21280, 'sha256' => 'f83a02da59e68fe7d831e09470cbda687fea810175e29eb3f7c91336983491fb'],
        ],
        'phpt' => [
            'path' => 'Zend/tests/oom_request_parsing.phpt',
            'label' => '新增回归测试',
            'v811' => null,
            'v812' => ['bytes' => 3989, 'sha256' => '22ea84377254dfd56f1f95f9f30f148b3acd786860f7e21e33c3592ee9840b89'],
        ],
    ];
}

function lab39_material(string $name): string
{
    $base = getenv('LAB_MATERIALS') ?: '/srv/materials';
    $path = $base . '/' . basename($name);
    return is_readable($path) ? (string)file_get_contents($path) : '';
}

function lab39_sha_prefix(string $name, int $len = 12): string
{
    return substr(hash('sha256', lab39_material($name)), 0, $len);
}

function lab39_number_lines(string $text, int $start): string
{
    $lines = preg_split('/\R/', rtrim($text, "\r\n")) ?: [];
    $out = '';
    foreach ($lines as $i => $line) {
        $out .= str_pad((string)($start + $i), 5, ' ', STR_PAD_LEFT) . '  ' . $line . "\n";
    }
    return $out;
}
