#!/usr/bin/env bash
# 第 41 关验收：正常预热 / 预期解（缓存条目泄露脚本字面量）/ 反例 / 无剧透 / 重置
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../..//infra/lib.sh"
lab_begin "$HERE" 8141

echo "== 第 41 关 · Folio CMS 缓存预热 =="
lab_down; lab_up; lab_wait /healthz.php

printf '\n[1] 正常业务\n'
page=$(curl -sS "$BASE/index.php")
assert_contains "$page" "缓存预热" "缓存管理页可访问"
assert_contains "$page" "缓存条目" "页面有缓存条目列表"
assert_not_contains "$page" "private/admin.php.bin" "预热前没有管理页缓存条目"
code=$(curl -sS -o "$TMP/admin-body" -w '%{http_code}' "$BASE/private/admin.php" || true)
assert_eq "$code" "403" "后台目录被直接访问时拒绝"
assert_not_contains "$(cat "$TMP/admin-body")" "flag{" "拒绝响应不含目标内容"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/index.php")" "200" "缓存管理页保持可访问"

printf '\n[2] 预期解（预热后的缓存条目）\n'
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -d "target=private/admin.php" "$BASE/warmup.php" || true)
assert_contains "$redir" "warmed=private%2Fadmin.php" "管理首页加入预热队列"
page=''
for _ in $(seq 1 40); do
  page=$(curl -sS "$BASE/index.php")
  case "$page" in *private/admin.php.bin*) break;; esac
  sleep 0.25
done
assert_contains "$page" "private/admin.php.bin" "缓存列表出现管理首页条目"
href=$(printf '%s' "$page" | grep -oE '/cache/[^"]+private/admin\.php\.bin' | head -1)
assert_eq "$(test -n "$href" && echo yes || echo no)" "yes" "缓存条目有可访问链接"
curl -sS -o "$TMP/cache.bin" "$BASE$href" || true
flag=$(grep -aoE 'flag\{[^}]+\}' "$TMP/cache.bin" | head -1)
assert_eq "$flag" "$FLAG" "从缓存条目中提取到 flag"
code=$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/private/admin.php" || true)
assert_eq "$code" "403" "管理首页本身仍未授权访问"

printf '\n[3] 反例\n'
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -d "target=../etc/passwd" "$BASE/warmup.php" || true)
assert_contains "$redir" "error=target" "预热目标超出范围被拒绝"
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -d "target=private/../index.php" "$BASE/warmup.php" || true)
assert_contains "$redir" "error=target" "带路径穿越的目标被拒绝"
assert_not_contains "$(curl -sS "$BASE/index.php")" "passwd" "页面没有记录被拒绝的目标"
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -d "target=index.php" "$BASE/warmup.php" || true)
assert_contains "$redir" "warmed=index.php" "普通页面也可以预热"
page=$(curl -sS "$BASE/index.php")
href2=$(printf '%s' "$page" | grep -oE '/cache/[^"]+index\.php\.bin' | head -1)
if [ -n "$href2" ]; then
  curl -sS -o "$TMP/cache2.bin" "$BASE$href2" || true
  if grep -aqF "$FLAG" "$TMP/cache2.bin"; then
    bad "普通页面的缓存条目不包含目标内容"
  else
    ok "普通页面的缓存条目不包含目标内容"
  fi
else
  bad "普通页面缓存条目未生成"
fi

printf '\n[4] 无剧透\n'
lab_spoiler / /index.php /_folio/assets/admin.js
page=$(curl -sS "$BASE/index.php")
assert_not_contains "$page" "OPcache" "页面不含缓存引擎名称"
assert_not_contains "$page" "字节码" "页面不含字节码术语"
assert_not_contains "$page" "CVE-" "页面不含 CVE 编号"

printf '\n[5] 重置\n'
lab_reset; lab_wait /healthz.php
page=$(curl -sS "$BASE/index.php")
assert_not_contains "$page" "private/admin.php.bin" "重置后没有管理页缓存条目"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/private/admin.php")" "403" "重置后后台目录仍被拒绝"
curl -sS -o /dev/null -d "target=private/admin.php" "$BASE/warmup.php"
page=''
for _ in $(seq 1 40); do
  page=$(curl -sS "$BASE/index.php")
  case "$page" in *private/admin.php.bin*) break;; esac
  sleep 0.25
done
href=$(printf '%s' "$page" | grep -oE '/cache/[^"]+private/admin\.php\.bin' | head -1)
curl -sS -o "$TMP/cache.bin" "$BASE$href" || true
flag=$(grep -aoE 'flag\{[^}]+\}' "$TMP/cache.bin" | head -1)
assert_eq "$flag" "$FLAG" "重置后同一缓存链路仍然成立"

lab_finish
