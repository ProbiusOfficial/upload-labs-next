#!/usr/bin/env bash
# upload-labs-next 通用验收库。
# 用法：在 solve.sh 中
#   HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
#   source "$HERE/../../../..//infra/lib.sh"
#   lab_begin "$HERE" 8083
#   lab_up; lab_wait /healthz.php
#   ... 断言 ...
#   lab_finish

lab_begin() {
  HERE="$1"
  local default_port="${2:-8081}"
  PORT="${LAB_PORT:-$default_port}"
  BASE="http://127.0.0.1:${PORT}"
  FLAG="${LAB_FLAG-}"
  [ -n "$FLAG" ] || FLAG="flag{local_$(openssl rand -hex 16)}"
  if [ -f "$HERE/docker/docker-compose.yaml" ]; then
    COMPOSE=(docker compose -f "$HERE/docker/docker-compose.yaml")
  else
    COMPOSE=(docker compose -f "$HERE/compose.yaml")
  fi
  TMP="$(mktemp -d)"
  pass=0
  failn=0
  trap 'rm -rf "$TMP"' EXIT
}

ok() {
  pass=$((pass + 1))
  printf '  ok   %s\n' "$1"
}

bad() {
  failn=$((failn + 1))
  printf '  FAIL %s\n' "$1"
}

assert_contains() {
  local hay="$1" needle="$2" what="$3"
  case "$hay" in
    *"$needle"*) ok "$what" ;;
    *) bad "$what（期望包含：$needle）" ;;
  esac
}

assert_not_contains() {
  local hay="$1" needle="$2" what="$3"
  case "$hay" in
    *"$needle"*) bad "$what（不应包含：$needle）" ;;
    *) ok "$what" ;;
  esac
}

assert_eq() {
  local got="$1" want="$2" what="$3"
  if [ "$got" = "$want" ]; then ok "$what"; else bad "$what（期望 $want，实际 $got）"; fi
}

assert_status() {
  local url="$1" want="$2" what="$3"
  local got
  got="$(curl -sS -o /dev/null -w '%{http_code}' "$url" 2>/dev/null || true)"
  assert_eq "$got" "$want" "$what"
}

lab_up() {
  LAB_PORT="$PORT" LAB_FLAG="$FLAG" "${COMPOSE[@]}" up -d --build --quiet-pull >/dev/null 2>&1
}

lab_down() {
  "${COMPOSE[@]}" down -v >/dev/null 2>&1 || true
}

lab_reset() {
  lab_down
  lab_up
}

# lab_wait <path> [tries] [sleep]
lab_wait() {
  local path="${1:-/healthz.php}"
  local tries="${2:-60}"
  local nap="${3:-0.5}"
  local i
  for i in $(seq 1 "$tries"); do
    if curl -fsS --max-time 2 "$BASE$path" >/dev/null 2>&1; then
      return 0
    fi
    sleep "$nap"
  done
  printf 'FAIL: 容器在 %s 秒内未就绪（%s%s）\n' "$(awk "BEGIN{printf \"%.1f\", $tries*$nap}")" "$BASE" "$path" >&2
  exit 1
}

# lab_spoiler <path...>：扫描玩家可见页面的机制关键词。
lab_spoiler() {
  local spoil='CVE-|CWE-|漏洞|绕过|bypass|webshell|payload|exploit|WAF|flag\{|phpinfo|提权|攻击链'
  local page body hits
  for page in "$@"; do
    body="$(curl -sS "$BASE$page" 2>/dev/null || true)"
    hits="$(printf '%s' "$body" | grep -Eo "$spoil" | sort -u | tr '\n' ' ' || true)"
    if [ -z "$hits" ]; then
      ok "$page 无机制关键词"
    else
      bad "$page 命中关键词：$hits"
    fi
  done
}

lab_finish() {
  lab_down
  printf '\n结果：%d 项通过，%d 项失败\n' "$pass" "$failn"
  [ "$failn" -eq 0 ]
}
