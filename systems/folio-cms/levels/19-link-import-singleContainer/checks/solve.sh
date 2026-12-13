#!/usr/bin/env bash
# 第 19 关验收：正常业务 / 预期解（302 后不再校验来源 + 文件名落盘）/ 反例 / 无剧透 / 重置
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../../infra/lib.sh"
lab_begin "$HERE" 18019
COOKIE="$TMP/cookies"

login() {
  curl -sS -o /dev/null -c "$COOKIE" -w '%{redirect_url}' \
    -d 'username=author' -d 'password=folio2025' "$BASE/login.php" || true
}

echo "== 第 19 关 · Folio CMS 链接导入（单容器） =="
lab_down; lab_up; lab_wait /healthz.php

printf '\n[1] 登录与正常业务\n'
redir=$(login)
assert_contains "$redir" "/index.php" "作者账号登录成功并进入文章列表"
page=$(curl -sS -b "$COOKIE" "$BASE/index.php")
assert_contains "$page" "秋季新品预览" "文章列表保留业务内容"
assert_contains "$page" "未设置" "文章初始没有封面"
redir=$(curl -sS -o /dev/null -b "$COOKIE" -w '%{redirect_url}' \
  -d 'article=1001' -d 'url=http://folio-19-partner:8080/cover.svg' "$BASE/import.php" || true)
assert_contains "$redir" "imported=cover.svg" "合作图库封面导入成功"
page=$(curl -sS -b "$COOKIE" "$BASE/index.php")
assert_contains "$page" "/uploads/cover.svg" "文章列表引用导入后的封面"
assert_contains "$(curl -sS "$BASE/uploads/cover.svg")" "<svg" "封面文件可直接打开"
assert_contains "$(curl -sS "$BASE/partner/")" "Lumen Stock" "合作图库预览页可访问"
assert_contains "$(curl -sS "$BASE/partner/cover.svg")" "<svg" "图库预览路径可取得素材"

printf '\n[2] 反例\n'
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' \
  -d 'article=1001' -d 'url=http://folio-19-partner:8080/cover.svg' "$BASE/import.php" || true)
assert_contains "$redir" "login.php" "未登录不能导入封面"
redir=$(curl -sS -o /dev/null -b "$COOKIE" -w '%{redirect_url}' \
  -d 'article=1001' -d 'url=http://example.invalid/cover.svg' "$BASE/import.php" || true)
assert_contains "$redir" "error=host" "非合作图库地址被拒绝"
redir=$(curl -sS -o /dev/null -b "$COOKIE" -w '%{redirect_url}' \
  -d 'article=1001' -d 'url=http://folio-19-partner:8080/missing.svg' "$BASE/import.php" || true)
assert_contains "$redir" "error=fetch" "图库不存在的资源被拒绝"
assert_not_contains "$(curl -sS -b "$COOKIE" "$BASE/index.php")" "example.invalid" "页面没有记录被拒绝的来源"

printf '\n[3] 预期解（302 后的最终资源未再校验）\n'
redir=$(curl -sS -o /dev/null -b "$COOKIE" -w '%{redirect_url}' \
  -d 'article=1001' -d 'url=http://folio-19-partner:8080/seasonal-cover' "$BASE/import.php" || true)
assert_contains "$redir" "imported=cover.php" "季节专题返回的最终资源被保存为封面"
page=$(curl -sS -b "$COOKIE" "$BASE/index.php")
assert_contains "$page" "/uploads/cover.php" "文章列表引用最终资源名"
out=$(curl -sS "$BASE/uploads/cover.php?0=cat%20/flag" || true)
assert_contains "$out" "$FLAG" "被导入的资源在媒体目录中执行并读到 flag"

printf '\n[4] 无剧透\n'
lab_spoiler /login.php /_folio/assets/admin.js /partner/
page=$(curl -sS -b "$COOKIE" "$BASE/index.php")
assert_not_contains "$page" "CVE-" "文章列表不含 CVE 编号"
assert_not_contains "$page" "302" "文章列表不含跳转细节"
assert_not_contains "$page" "白名单" "文章列表不含校验术语"
import_page=$(curl -sS -b "$COOKIE" "$BASE/import.php?article=1001")
assert_not_contains "$import_page" "类型校验" "导入页不含类型校验说明"
assert_not_contains "$import_page" "重定向" "导入页不含跳转说明"

printf '\n[5] 重置\n'
lab_reset; lab_wait /healthz.php
login >/dev/null
page=$(curl -sS -b "$COOKIE" "$BASE/index.php")
assert_contains "$page" "未设置" "重置后文章封面归零"
redir=$(curl -sS -o /dev/null -b "$COOKIE" -w '%{redirect_url}' \
  -d 'article=1001' -d 'url=http://folio-19-partner:8080/seasonal-cover' "$BASE/import.php" || true)
assert_contains "$redir" "imported=cover.php" "重置后导入链路仍然成立"
out=$(curl -sS "$BASE/uploads/cover.php?0=cat%20/flag" || true)
assert_contains "$out" "$FLAG" "重置后仍能读到 flag"

lab_finish
