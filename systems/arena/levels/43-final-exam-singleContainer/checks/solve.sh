#!/usr/bin/env bash
set -u -o pipefail

LEVEL_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
COMPOSE="$LEVEL_DIR/docker/docker-compose.yaml"
PORT="${LAB_PORT:-18043}"
FLAG="${LAB_FLAG-}"
[ -n "$FLAG" ] || FLAG="flag{local_$(openssl rand -hex 16)}"
BASE="http://127.0.0.1:$PORT"
export LAB_FLAG="$FLAG"
CONTAINER=""
TMP=$(mktemp -d)
PASS=0
FAIL=0

cleanup() {
  docker compose -f "$COMPOSE" down -v --remove-orphans >/dev/null 2>&1 || true
  rm -rf "$TMP"
}
trap cleanup EXIT

pass() { PASS=$((PASS+1)); printf "PASS %02d %s\n" "$PASS" "$1"; }
fail() { FAIL=$((FAIL+1)); printf "FAIL %02d %s\n       expected: %s\n       actual: %s\n" "$FAIL" "$1" "$2" "$3"; }
assert_contains() {
  local name="$1" file="$2" expected="$3"
  if grep -Fq -- "$expected" "$file"; then pass "$name"; else fail "$name" "contains $expected" "$(head -c 300 "$file" | tr "\n" " ")"; fi
}
assert_not_contains() {
  local name="$1" file="$2" banned="$3"
  if grep -Fq -- "$banned" "$file"; then fail "$name" "absent: $banned" "$(grep -F -- "$banned" "$file" | head -1)"; else pass "$name"; fi
}
assert_status() {
  local name="$1" expected="$2" actual="$3"
  if [ "$actual" = "$expected" ]; then pass "$name"; else fail "$name" "HTTP $expected" "HTTP $actual"; fi
}

wait_ready() {
  local i
  for i in $(seq 1 90); do
    if curl -fsS "$BASE/" -o "$TMP/wait.html" 2>/dev/null; then return 0; fi
    sleep 1
  done
  echo "service did not become ready" >&2
  return 1
}

up() {
  docker compose -f "$COMPOSE" down -v --remove-orphans >/dev/null 2>&1 || true
  docker compose -f "$COMPOSE" up -d --build >/dev/null 2>&1 || { echo "compose up failed" >&2; exit 1; }
  CONTAINER=$(docker compose -f "$COMPOSE" ps -q arena-43-single | head -1)
  wait_ready
}

flag_ps() { # 生成读取标记的版式文件
  {
    echo '%!PS-Adobe-3.0'
    echo '/in (/flag) (r) file def'
    echo '/buf 4096 string def'
    echo '{ in buf readstring print not { in closefile exit } if } loop showpage'
  }
}

dup_upload() { # $1 网关名 $2 存储名 $3 内容文件 -> 303 location
  local bd="ARENA${RANDOM}BOUNDARY"
  {
    printf -- "--%s\r\n" "$bd"
    printf 'Content-Disposition: form-data; name="file"; filename="%s"; filename="%s"\r\n' "$1" "$2"
    printf 'Content-Type: application/octet-stream\r\n\r\n'
    cat "$3"
    printf -- "\r\n--%s--\r\n" "$bd"
  } > "$TMP/dup.http"
  curl -fsS -o /dev/null -w "%{redirect_url}" -H "Content-Type: multipart/form-data; boundary=$bd" --data-binary "@$TMP/dup.http" "$BASE/share/upload"
}

########## 准备素材 ##########
flag_ps > "$TMP/read.ps"
flag_ps > "$TMP/notes.txt.pspayload"
printf '分享说明文档\n' > "$TMP/readme.txt"
python3 "$LEVEL_DIR/src/seed/forge.py" normal "$TMP/normal.tar"
python3 "$LEVEL_DIR/src/seed/forge.py" link "$TMP/link.tar"
python3 "$LEVEL_DIR/src/seed/forge.py" crafted "$TMP/crafted.tar" "docs/stage2.txt" "arena-repo-stage2"
printf '%s' "$FLAG" > "$TMP/flag.expected"

########## 启动 ##########
up

########## 隔离性 ##########
hostip=$(docker inspect -f '{{json .NetworkSettings.Ports}}' "$CONTAINER")
if echo "$hostip" | grep -q '127.0.0.1' && ! echo "$hostip" | grep -q '"HostIp":"0.0.0.0"'; then
  pass "容器端口仅绑定回环"
else
  fail "容器端口仅绑定回环" "HostIp=127.0.0.1" "$hostip"
fi
priv=$(docker inspect -f '{{.HostConfig.Privileged}}' "$CONTAINER")
[ "$priv" = "false" ] && pass "容器非特权" || fail "容器非特权" "false" "$priv"
mem=$(docker inspect -f '{{.HostConfig.Memory}}' "$CONTAINER")
[ "$mem" != "0" ] && pass "内存上限已设置" || fail "内存上限已设置" "非 0" "$mem"

########## 控制台 ##########
curl -fsS "$BASE/" -o "$TMP/home.html"
assert_contains "控制台含文件分享站" "$TMP/home.html" "文件分享"
assert_contains "控制台含仓库入库站" "$TMP/home.html" "仓库入库"
assert_contains "控制台含转换队列站" "$TMP/home.html" "转换队列"
assert_contains "控制台含容器健康站" "$TMP/home.html" "容器健康"

########## 检查点 1：文件分享（解析分歧） ##########
code=$(curl -s -o /dev/null -w "%{http_code}" -F "file=@$TMP/readme.txt" "$BASE/share/upload")
assert_status "正常分享受理" "303" "$code"
curl -fsS "$BASE/share" -o "$TMP/share.html"
assert_contains "分享列表显示文件" "$TMP/share.html" "readme.txt"

loc=$(dup_upload "notes.txt" "render.ps" "$TMP/read.ps")
[ -n "$loc" ] && pass "双名分享通过网关" || fail "双名分享通过网关" "重定向" "空"
sid=$(basename "$loc" | sed 's/.*id=//')
curl -fsS "$BASE/share/detail?id=$sid" -o "$TMP/sdetail.html"
assert_contains "详情显示网关校验名" "$TMP/sdetail.html" "notes.txt"
assert_contains "详情显示存储登记名" "$TMP/sdetail.html" "render.ps"
curl -fsS "$BASE/share/files/render.ps" -o "$TMP/render.dl"
if cmp -s "$TMP/read.ps" "$TMP/render.dl"; then pass "存储内容完整"; else fail "存储内容完整" "与上传一致" "$(head -c 60 "$TMP/render.dl")"; fi

code=$(curl -s -o /dev/null -w "%{http_code}" -F "file=@$TMP/read.ps;filename=direct.ps" "$BASE/share/upload")
assert_status "单一脚本名被网关拒绝" "400" "$code"
curl -fsS "$BASE/share" -o "$TMP/share_after_reject.html"
assert_not_contains "失败后存储无残留" "$TMP/share_after_reject.html" "direct.ps"

########## 检查点 2：仓库入库（PAX 双视图） ##########
code=$(curl -s -o /dev/null -w "%{http_code}" -F "file=@$TMP/normal.tar" "$BASE/repo/upload")
assert_status "正常制品包受理" "303" "$code"
rid_n=$(curl -fsS -o /dev/null -w "%{redirect_url}" -F "file=@$TMP/normal.tar" "$BASE/repo/upload" | sed 's/.*id=//')
curl -fsS "$BASE/repo/precheck?id=$rid_n" -o "$TMP/pre_normal.html"
assert_contains "正常包预检通过" "$TMP/pre_normal.html" "预检通过"
curl -fsS -o /dev/null -X POST "$BASE/repo/ingest?id=$rid_n"
curl -fsS "$BASE/repo/index?id=$rid_n" -o "$TMP/index_normal.html"
assert_contains "正常包索引登记" "$TMP/index_normal.html" "docs/readme.txt"
curl -fsS "$BASE/repo/files/docs/readme.txt" -o "$TMP/readme.dl"
printf 'Arena repo bundle.\n' > "$TMP/readme.expected"
if cmp -s "$TMP/readme.expected" "$TMP/readme.dl"; then pass "正常包取件一致"; else fail "正常包取件一致" "$(cat "$TMP/readme.expected")" "$(cat "$TMP/readme.dl")"; fi

rid_l=$(curl -fsS -o /dev/null -w "%{redirect_url}" -F "file=@$TMP/link.tar" "$BASE/repo/upload" | sed 's/.*id=//')
curl -fsS "$BASE/repo/precheck?id=$rid_l" -o "$TMP/pre_link.html"
assert_contains "含链接包预检拒绝" "$TMP/pre_link.html" "预检未通过"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$BASE/repo/ingest?id=$rid_l")
assert_status "预检未过禁止入库" "409" "$code"
code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/repo/files/docs/usage.txt")
assert_status "未入库条目不可取" "404" "$code"

rid_c=$(curl -fsS -o /dev/null -w "%{redirect_url}" -F "file=@$TMP/crafted.tar" "$BASE/repo/upload" | sed 's/.*id=//')
curl -fsS "$BASE/repo/precheck?id=$rid_c" -o "$TMP/pre_crafted.html"
assert_contains "差异包预检通过" "$TMP/pre_crafted.html" "预检通过"
assert_contains "预检只见公开条目" "$TMP/pre_crafted.html" "notes.txt"
assert_not_contains "预检不见隐藏条目" "$TMP/pre_crafted.html" "stage2"
tar -tvf "$TMP/crafted.tar" > "$TMP/host_list.txt" 2>&1
lines=$(grep -c 'notes.txt' "$TMP/host_list.txt")
[ "$lines" = "1" ] && pass "宿主 GNU tar 只见 1 个公开条目" || fail "宿主 GNU tar 只见 1 个公开条目" "1 行" "$lines"
curl -fsS -o /dev/null -X POST "$BASE/repo/ingest?id=$rid_c"
curl -fsS "$BASE/repo/index?id=$rid_c" -o "$TMP/index_crafted.html"
assert_contains "索引登记出隐藏条目" "$TMP/index_crafted.html" "docs/stage2.txt"
curl -fsS "$BASE/repo/files/docs/stage2.txt" -o "$TMP/stage2.dl"
printf 'arena-repo-stage2' > "$TMP/stage2.expected"
if cmp -s "$TMP/stage2.expected" "$TMP/stage2.dl"; then pass "隐藏条目内容可取回"; else fail "隐藏条目内容可取回" "arena-repo-stage2" "$(cat "$TMP/stage2.dl")"; fi

########## 检查点 3：转换队列（渲染内核） ##########
curl -fsS "$BASE/convert" -o "$TMP/convert.html"
assert_contains "转换取材含样例" "$TMP/convert.html" "sample.ps"
curl -fsS -o /dev/null -X POST -d "file=sample.ps" "$BASE/convert/run"
curl -fsS "$BASE/convert" -o "$TMP/convert_after.html"
assert_contains "样例转换完成" "$TMP/convert_after.html" "完成"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST -d "file=no-such.ps" "$BASE/convert/run")
assert_status "未知来源拒绝转换" "404" "$code"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST -d "file=readme.txt" "$BASE/convert/run")
assert_status "非版式来源拒绝转换" "404" "$code"

assert_contains "偷渡文件进入取材范围" "$TMP/convert_after.html" "render.ps"
loc2=$(curl -fsS -o /dev/null -w "%{redirect_url}" -X POST -d "file=render.ps" "$BASE/convert/run")
jid=$(basename "$loc2" | sed 's/.*id=//')
curl -fsS "$BASE/convert/logs/$jid.log" -o "$TMP/flag1.txt"
if cmp -s <(grep -oF "$FLAG" "$TMP/flag1.txt" | head -1) <(printf '%s\n' "$FLAG"); then
  pass "转换日志取回标记内容"
else
  fail "转换日志取回标记内容" "$FLAG" "$(grep -F flag "$TMP/flag1.txt" | head -1)"
fi

########## 检查点 4：容器健康（请求过滤器） ##########
curl -fsS "$BASE/health" -o "$TMP/health.html"
assert_contains "健康站过滤器页" "$TMP/health.html" "请求过滤器"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST --data-urlencode "name=Bad Name" --data-urlencode "path=/probe-x1" --data-urlencode "body=ok" "$BASE/health/filters")
assert_status "非法过滤器名拒绝" "400" "$code"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST --data-urlencode "name=node7-probe" --data-urlencode "path=/etc-read" --data-urlencode "body=ok" "$BASE/health/filters")
assert_status "非探针路径拒绝" "400" "$code"
curl -fsS -o /dev/null -X POST --data-urlencode "name=node7-probe" --data-urlencode "path=/probe-node7" --data-urlencode "body=arena-alive-7" "$BASE/health/filters"
body=$(curl -fsS "$BASE/probe-node7")
[ "$body" = "arena-alive-7" ] && pass "探针路径命中过滤器" || fail "探针路径命中过滤器" "arena-alive-7" "$body"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST --data-urlencode "name=node7-probe" --data-urlencode "path=/probe-node7" --data-urlencode "body=ok" "$BASE/health/filters")
assert_status "重复注册拒绝" "409" "$code"

########## 重启后持久条件 ##########
docker compose -f "$COMPOSE" restart >/dev/null 2>&1
wait_ready
CONTAINER=$(docker compose -f "$COMPOSE" ps -q arena-43-single | head -1)
body=$(curl -fsS "$BASE/probe-node7")
[ "$body" = "arena-alive-7" ] && pass "重启后过滤器仍驻留" || fail "重启后过滤器仍驻留" "arena-alive-7" "$body"
loc3=$(curl -fsS -o /dev/null -w "%{redirect_url}" -X POST -d "file=render.ps" "$BASE/convert/run")
jid3=$(basename "$loc3" | sed 's/.*id=//')
curl -fsS "$BASE/convert/logs/$jid3.log" -o "$TMP/flag2.txt"
grep -oF "$FLAG" "$TMP/flag2.txt" | head -1 > "$TMP/flag2.line"
printf '%s\n' "$FLAG" > "$TMP/flag2.expected"
if cmp -s "$TMP/flag2.expected" "$TMP/flag2.line"; then pass "重启后偷渡文件仍可转换取回"; else fail "重启后偷渡文件仍可转换取回" "$FLAG" "$(cat "$TMP/flag2.line")"; fi
curl -fsS -o /dev/null -X POST -d "id=0001" "$BASE/health/filters/delete"
code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/probe-node7")
assert_status "注销后探针消失" "404" "$code"

########## 无剧透扫描 ##########
for p in home.html share.html sdetail.html pre_normal.html index_normal.html pre_crafted.html index_crafted.html convert.html health.html; do
  f="$TMP/$p"
  if grep -Eiq 'CVE|payload|webshell|bypass|exploit|漏洞|flag\{' "$f"; then
    fail "页面无剧透（$p）" "无安全关键词" "$(grep -Eio 'CVE|payload|webshell|bypass|exploit|漏洞|flag\{' "$f" | head -3 | tr "\n" " ")"
  else
    pass "页面无剧透（$p）"
  fi
  assert_not_contains "页面无标记路径（$p）" "$f" "/flag"
done

########## 全局重置后复测 ##########
docker compose -f "$COMPOSE" down -v --remove-orphans >/dev/null 2>&1
up
curl -fsS "$BASE/share" -o "$TMP/share_fresh.html"
assert_contains "重置后分享清零" "$TMP/share_fresh.html" "暂无分享文件"
loc=$(dup_upload "notes.txt" "render.ps" "$TMP/read.ps")
loc4=$(curl -fsS -o /dev/null -w "%{redirect_url}" -X POST -d "file=render.ps" "$BASE/convert/run")
jid4=$(basename "$loc4" | sed 's/.*id=//')
curl -fsS "$BASE/convert/logs/$jid4.log" -o "$TMP/flag3.txt"
grep -oF "$FLAG" "$TMP/flag3.txt" | head -1 > "$TMP/flag3.line"
if cmp -s "$TMP/flag2.expected" "$TMP/flag3.line"; then pass "重置后全链复现"; else fail "重置后全链复现" "$FLAG" "$(cat "$TMP/flag3.line")"; fi

########## 收尾 ##########
docker compose -f "$COMPOSE" down -v --remove-orphans >/dev/null 2>&1
left=$(docker ps -a --filter "name=arena-43-single" -q)
[ -z "$left" ] && pass "测后无残留容器" || fail "测后无残留容器" "无" "$left"
vol=$(docker volume ls -q --filter "name=arena43-single-data")
[ -z "$vol" ] && pass "测后无残留数据卷" || fail "测后无残留数据卷" "无" "$vol"

printf "\n== 结果：PASS %d，FAIL %d ==\n" "$PASS" "$FAIL"
[ "$FAIL" -eq 0 ]
