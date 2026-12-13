#!/usr/bin/env bash
# 第 39 关验收：正常材料页 / 评审反例 / 正确记录取令牌 / 无剧透 / 重置
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../..//infra/lib.sh"
lab_begin "$HERE" 8139

echo "== 第 39 关 · Folio CMS 系统更新（研究关）=="
lab_down; lab_up; lab_wait /healthz.php

CHECKSUM='22ea84377254'
post_case() {
  local t="$1" ts="$2" tg="$3" v="$4" c="$5"
  shift 5
  local args=(--data-urlencode "test=$t" --data-urlencode "test_sapi=$ts"
    --data-urlencode "target_sapi=$tg" --data-urlencode "verdict=$v"
    --data-urlencode "checksum=$c")
  local e
  for e in "$@"; do args+=(--data-urlencode "evidence[]=$e"); done
  curl -sS -o "$TMP/resp" -w '%{http_code}' "${args[@]}" "$BASE/submit.php" || true
}
correct_case() {
  post_case oom_request_parsing.phpt cgi fpm source-only "$CHECKSUM" \
    'Zend/tests/oom_request_parsing.phpt' 'sapi/fpm/fpm/fpm_main.c'
}

printf '\n[1] 正常业务：材料页可读且可回查\n'
page=$(curl -sS "$BASE/index.php")
assert_contains "$page" "系统更新" "概览显示业务名称"
assert_contains "$page" "8.5.11" "概览显示当前版本"
assert_contains "$page" "8.5.12" "概览显示候选版本"
assert_contains "$page" "nginx + php-fpm" "概览显示生产集群接口"
assert_contains "$page" "运行时镜像未随靶场提供" "概览声明无运行时镜像"
page=$(curl -sS "$BASE/versions.php")
assert_contains "$page" "材料清单" "版本页包含材料清单"
assert_contains "$page" "Zend/zend_alloc.c" "版本页列出分配器源码"
assert_contains "$page" "Zend/tests/oom_request_parsing.phpt" "版本页列出新增测试"
assert_contains "$page" "22ea84377254dfd56f1f95f9f30f148b3acd786860f7e21e33c3592ee9840b89" "版本页给出测试文件 SHA256"
page=$(curl -sS "$BASE/diff.php?f=zend_alloc")
assert_contains "$page" "@@ -392,31 +404,160 @@" "diff 页保留上游 hunk 行号"
assert_contains "$page" "zend_mm_hard_limit_error" "diff 页含硬上限分支"
assert_contains "$page" "082d69a789f071accdf3cc120817fcb225e29caae13141151ef7135fc42c519e" "diff 页给出 8.5.12 校验和"
assert_contains "$page" "ad436db77a81c496a307ae127566bd7dda00340e24bf0c450a39c26fea6c1cf9" "diff 页给出 8.5.11 校验和"
page=$(curl -sS "$BASE/diff.php?f=fpm_main")
assert_contains "$page" "字节一致" "FPM 页面标注两版一致"
assert_contains "$page" "39ab40df3a70e1e9ae5bfb7cad5586e9e65dd189f1763df055598d695e8541c2" "FPM 页面给出两版共同校验和"
assert_contains "$page" "php_request_startup" "FPM 页面展示请求启动分支"
assert_contains "$page" "FPM_EXIT_SOFTWARE" "FPM 页面展示启动失败返回值"
page=$(curl -sS "$BASE/tests.php")
assert_contains "$page" "新增清单" "测试页包含新增清单"
assert_contains "$page" "TEST_PHP_CGI_EXECUTABLE" "测试原文暴露实际驱动接口"
assert_contains "$page" "Request parsing doesn't reach hard limit" "测试原文包含用例说明"
page=$(curl -sS "$BASE/sapi.php")
assert_contains "$page" "部署清单" "接口页包含部署清单"
assert_contains "$page" "站点渲染" "接口页标注生产集群角色"
assert_contains "$page" "本次评估" "接口页标注评估范围"
assert_contains "$(curl -sS "$BASE/research.php")" "还没有提交过升级评估" "初始评估记录为空"

printf '\n[2] 反例：与材料不一致的记录被退回\n'
code=$(post_case oom_request_parsing.phpt fpm fpm source-only "$CHECKSUM" \
  'Zend/tests/oom_request_parsing.phpt' 'sapi/fpm/fpm/fpm_main.c')
assert_eq "$code" "422" "测试接口填 fpm 被拒绝"
assert_not_contains "$(cat "$TMP/resp")" "$FLAG" "退回响应不包含令牌"
code=$(post_case oom_request_parsing.phpt cgi fpm covered "$CHECKSUM" \
  'Zend/tests/oom_request_parsing.phpt' 'sapi/fpm/fpm/fpm_main.c')
assert_eq "$code" "422" "结论填已覆盖被拒绝"
code=$(post_case oom_request_parsing.phpt cgi fpm source-only '000000000000' \
  'Zend/tests/oom_request_parsing.phpt' 'sapi/fpm/fpm/fpm_main.c')
assert_eq "$code" "422" "校验和不匹配被拒绝"
code=$(post_case oom_request_parsing.phpt cgi fpm source-only "$CHECKSUM" \
  'Zend/tests/oom_request_parsing.phpt')
assert_eq "$code" "422" "证据缺少 FPM 源码被拒绝"
assert_contains "$(curl -sS "$BASE/research.php")" "已退回" "退回记录保存在评估页"

printf '\n[3] 正确记录：评审通过并给出发布令牌\n'
code=$(correct_case)
assert_eq "$code" "200" "与材料一致的记录通过评审"
body=$(cat "$TMP/resp")
assert_contains "$body" "评审通过" "通过页显示评审结论"
assert_contains "$body" "$FLAG" "通过页给出容器内目标内容"
if printf '%s' "$body" | grep -Eq '记录 R-[0-9]+ 已通过评审'; then
  ok "通过页给出记录编号"
else
  bad "通过页给出记录编号（未找到 R-<数字>）"
fi
page=$(curl -sS "$BASE/research.php")
assert_contains "$page" "已通过" "评估页保留通过状态"
assert_not_contains "$page" "$FLAG" "评估页不回显令牌"

printf '\n[4] 边界：材料与目标内容不可直接下载\n'
assert_status "$BASE/flag" "404" "/flag 不在 Web 根内"
assert_status "$BASE/materials/oom_request_parsing.phpt" "404" "材料目录不在 Web 根内"
assert_status "$BASE/_materials/oom_request_parsing.phpt" "404" "材料下划线目录不存在"
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' "$BASE/submit.php" || true)
assert_contains "$redir" "/research.php" "GET 评审接口回到评估页"

printf '\n[5] 无剧透\n'
lab_spoiler / /index.php /versions.php '/diff.php?f=zend_alloc' '/diff.php?f=fpm_main' \
  '/diff.php?f=apache_sapi' /tests.php /sapi.php /research.php

printf '\n[6] 重置\n'
lab_reset; lab_wait /healthz.php
assert_contains "$(curl -sS "$BASE/research.php")" "还没有提交过升级评估" "重置后评估记录清空"
code=$(correct_case)
assert_eq "$code" "200" "重置后同一记录仍然通过"
assert_contains "$(cat "$TMP/resp")" "$FLAG" "重置后仍可获得目标内容"

lab_finish
