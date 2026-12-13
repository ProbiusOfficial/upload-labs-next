#!/usr/bin/env bash
# 第 14 关验收：正常缓存与刷新 / 预期链（location 前缀 + alias 目录逃逸）/ 反例 / 严格模式对照 / 无剧透 / 重置
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../..//infra/lib.sh"
lab_begin "$HERE" 8114
export LAB_CDN_PORT="${LAB_CDN_PORT:-19214}"
export LAB_STRICT_PORT="${LAB_STRICT_PORT:-19314}"
CDN="http://127.0.0.1:${LAB_CDN_PORT}"
STRICT="http://127.0.0.1:${LAB_STRICT_PORT}"

echo "== 第 14 关 · Lantern Cloud CDN 回源 =="
lab_down; lab_up; lab_wait /healthz
for _ in $(seq 1 40); do
  code=$(curl -sS -o /dev/null -w '%{http_code}' --max-time 2 "$CDN/healthz" 2>/dev/null || true)
  [ "$code" = "200" ] && break
  sleep 0.3
done

wait_page_contains() {
  local url="$1" want="$2" out=''
  for _ in $(seq 1 30); do
    out=$(curl -sS "$url" 2>/dev/null || true)
    case "$out" in *"$want"*) printf '%s' "$out"; return 0 ;; esac
    sleep 0.3
  done
  printf '%s' "$out"
}

printf '\n[1] 正常业务\n'
page=$(curl -sS "$BASE/")
assert_contains "$page" "CDN 回源" "概览显示业务名称"
assert_contains "$page" "edge-01" "概览显示边缘节点"
printf 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9Zl1sAAAAASUVORK5CYII=' | base64 -d > "$TMP/logo.png"
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -F "file=@$TMP/logo.png;type=image/png;filename=logo.png" "$BASE/api/assets" || true)
assert_contains "$redir" "/assets/a-1" "上传资产返回详情页"
page=$(curl -sS "$BASE/assets/a-1")
assert_contains "$page" "$CDN/cdn/a-1/logo.png?v=1" "详情页给出 CDN 地址与代次"
code=$(curl -sS -o "$TMP/cdn.png" -w '%{http_code}' "$CDN/cdn/a-1/logo.png?v=1" || true)
assert_eq "$code" "200" "CDN 正常提供资产"
if cmp -s "$TMP/logo.png" "$TMP/cdn.png"; then ok "CDN 内容与原始文件一致"; else bad "CDN 内容与原始文件不一致"; fi
page=$(wait_page_contains "$BASE/assets/a-1" "<dt>命中次数</dt><dd>1</dd>")
assert_contains "$page" "<dt>命中次数</dt><dd>1</dd>" "CDN 访问累计命中次数"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/cdn/a-1/logo.png")" "200" "源站副本正常返回"
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -X POST "$BASE/api/assets/a-1/refresh" || true)
assert_contains "$redir" "/assets/a-1" "刷新缓存回到详情页"
page=$(curl -sS "$BASE/assets/a-1")
assert_contains "$page" "$CDN/cdn/a-1/logo.png?v=2" "刷新后代次递增"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$CDN/cdn/a-1/logo.png?v=2")" "200" "刷新后 CDN 仍然可用"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$STRICT/cdn/a-1/logo.png")" "200" "严格模式正常提供资产"

printf '\n[2] 反例\n'
code=$(curl -sS --path-as-is -o "$TMP/app-trav.txt" -w '%{http_code}' "$BASE/cdn/../private/flag" || true)
assert_eq "$code" "404" "源站路由拒绝目录逃逸"
assert_not_contains "$(cat "$TMP/app-trav.txt")" "$FLAG" "源站路由不返回目标内容"
code=$(curl -sS --path-as-is -o "$TMP/strict-trav.txt" -w '%{http_code}' "$STRICT/cdn../private/flag" || true)
assert_eq "$code" "404" "严格模式拒绝目录边界外路径"
assert_not_contains "$(cat "$TMP/strict-trav.txt")" "$FLAG" "严格模式不返回目标内容"
printf '<?php echo 1; ?>\n' > "$TMP/probe.php"
code=$(curl -sS -o "$TMP/deny.txt" -w '%{http_code}' -F "file=@$TMP/probe.php;type=application/octet-stream;filename=probe.php" "$BASE/api/assets" || true)
assert_eq "$code" "403" "可执行扩展名资产被拒绝"
assert_contains "$(cat "$TMP/deny.txt")" "文件类型不在允许范围内" "拒绝文案为业务提示"

printf '\n[3] 无剧透（预期链之前）\n'
lab_spoiler / /assets/a-1 /logs

printf '\n[4] 预期链：/cdn 前缀匹配 + alias 目录拼接逃逸\n'
out=$(curl -sS --path-as-is "$CDN/cdn../private/flag" || true)
assert_contains "$out" "$FLAG" "边缘节点返回目录外目标内容"
logs=$("${COMPOSE[@]}" logs lantern-14-cdn 2>/dev/null || true)
assert_contains "$logs" "GET /cdn../private/flag HTTP/1.1" "边缘节点日志记录原始请求路径"
assert_contains "$logs" '" 200 ' "边缘节点以 200 返回该路径"
out2=$(curl -sS --path-as-is "$CDN/cdn%2e%2e/private/flag" || true)
assert_contains "$out2" "$FLAG" "编码点段的同类路径同样可达"

printf '\n[5] 清缓存与重置\n'
curl -sS -o /dev/null -X POST "$BASE/api/cache/clear" || true
assert_contains "$(curl -sS "$BASE/")" "还没有资产" "清缓存后资产归零"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$CDN/cdn/a-1/logo.png")" "404" "清缓存后 CDN 不再提供旧文件"
lab_reset; lab_wait /healthz
assert_contains "$(curl -sS "$BASE/")" "还没有资产" "重置后资产归零"
redir=$(curl -sS -o /dev/null -w '%{redirect_url}' -F "file=@$TMP/logo.png;type=image/png;filename=again.png" "$BASE/api/assets" || true)
assert_contains "$redir" "/assets/a-1" "重置后正常上传仍然成立"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$CDN/cdn/a-1/again.png")" "200" "重置后 CDN 正常提供资产"

lab_finish
