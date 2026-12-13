#!/usr/bin/env bash
set -u -o pipefail

LEVEL_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
COMPOSE="$LEVEL_DIR/docker/docker-compose.yaml"
IMAGE="upload-labs-next/ingot-28:1"
PORT="${LAB_PORT:-18428}"
FLAG="${LAB_FLAG-}"
[ -n "$FLAG" ] || FLAG="flag{local_$(openssl rand -hex 16)}"
BASE="http://127.0.0.1:$PORT"
CONTAINER=""
export LAB_FLAG="$FLAG"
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
assert_file_eq() {
  local name="$1" expected="$2" actual="$3"
  if cmp -s "$expected" "$actual"; then pass "$name"; else fail "$name" "$(cat "$expected" | head -c 120)" "$(head -c 120 "$actual")"; fi
}

wait_ready() {
  local i
  for i in $(seq 1 120); do
    if curl -fsS "$BASE/" -o "$TMP/wait.html" 2>/dev/null; then return 0; fi
    sleep 1
  done
  echo "service did not become ready" >&2
  return 1
}

up() {
  docker compose -f "$COMPOSE" up -d --build >/dev/null 2>&1 || { echo "compose up failed" >&2; exit 1; }
  CONTAINER=$(docker compose -f "$COMPOSE" ps -q ingot-28 | head -1)
  wait_ready
}

upload() { # $1 archive -> echoes component id
  local loc
  loc=$(curl -fsS -o /dev/null -w "%{redirect_url}" -F "file=@$1" "$BASE/upload")
  basename "$loc" | sed 's/.*id=//'
}

########## 准备制品包 ##########
python3 "$LEVEL_DIR/src/seed/forge.py" normal  "$TMP/normal.tar"
python3 "$LEVEL_DIR/src/seed/forge.py" link    "$TMP/link.tar"
python3 "$LEVEL_DIR/src/seed/forge.py" crafted "$TMP/crafted.tar"
python3 "$LEVEL_DIR/src/seed/forge.py" nopax   "$TMP/nopax.tar"
printf '%s\n' "$FLAG" > "$TMP/flag.expected"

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

########## 正常业务 ##########
curl -fsS "$BASE/" -o "$TMP/index.html"
assert_contains "首页仓库表" "$TMP/index.html" "ingot-hosted"
assert_contains "首页索引概况" "$TMP/index.html" "重建索引"

cid=$(upload "$TMP/normal.tar")
[ -n "$cid" ] && pass "正常包上传后跳转准入" || fail "正常包上传后跳转准入" "版本 id" "空"
curl -fsS "$BASE/admit?id=$cid" -o "$TMP/admit_normal.html"
assert_contains "正常包准入通过" "$TMP/admit_normal.html" "准入校验通过"
assert_contains "正常包准入列出文件" "$TMP/admit_normal.html" "docs/readme.txt"
curl -fsS -o /dev/null -X POST "$BASE/reindex?id=$cid"
curl -fsS "$BASE/index?id=$cid" -o "$TMP/indexed_normal.html"
assert_contains "索引登记说明文件" "$TMP/indexed_normal.html" "docs/readme.txt"
assert_contains "索引登记源码目录" "$TMP/indexed_normal.html" "src/version.txt"
assert_contains "作业日志含重建索引" "$TMP/indexed_normal.html" "重建索引"
curl -fsS "$BASE/repository/ingot-hosted/docs/readme.txt" -o "$TMP/readme.dl"
printf '%s\n' "Ingot Repo release bundle." > "$TMP/readme.expected"
assert_file_eq "正常包下载内容一致" "$TMP/readme.expected" "$TMP/readme.dl"
curl -fsS "$BASE/browse" -o "$TMP/browse.html"
assert_contains "列表显示已索引" "$TMP/browse.html" "已索引"
curl -fsS "$BASE/search?q=readme" -o "$TMP/search_normal.html"
assert_contains "搜索找到正常条目" "$TMP/search_normal.html" "docs/readme.txt"

########## 负对照 ##########
cid2=$(upload "$TMP/link.tar")
curl -fsS "$BASE/admit?id=$cid2" -o "$TMP/admit_link.html"
assert_contains "含链接包准入拒绝" "$TMP/admit_link.html" "准入校验未通过"
code=$(curl -s -o "$TMP/reindex_link.html" -w "%{http_code}" -X POST "$BASE/reindex?id=$cid2")
assert_status "准入未过禁止重建" "409" "$code"
assert_not_contains "拒绝文案不含机制提示" "$TMP/reindex_link.html" "PAX"

cid3=$(upload "$TMP/nopax.tar")
curl -fsS "$BASE/admit?id=$cid3" -o "$TMP/admit_nopax.html"
assert_contains "无 PAX 对照包准入拒绝" "$TMP/admit_nopax.html" "准入校验未通过"
assert_contains "无 PAX 对照包准入见链接" "$TMP/admit_nopax.html" "符号链接"
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$BASE/reindex?id=$cid3")
assert_status "无 PAX 对照包禁止重建" "409" "$code"

code=$(curl -s -o /dev/null -w "%{http_code}" -F "file=@$TMP/normal.tar;filename=x.zip" "$BASE/upload")
assert_status "非 tar 后缀拒绝" "400" "$code"
head -c 512 /dev/zero > "$TMP/bad.tar"
code=$(curl -s -o /dev/null -w "%{http_code}" -F "file=@$TMP/bad.tar" "$BASE/upload")
assert_status "无效归档拒绝" "400" "$code"
code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/repository/ingot-hosted/no/such.bin")
assert_status "不存在的下载路径 404" "404" "$code"
code=$(curl -s --path-as-is -o /dev/null -w "%{http_code}" "$BASE/repository/ingot-hosted/../secret")
assert_status "穿越路径 400" "400" "$code"

########## 预期利用：双视图差异入库 ##########
cid4=$(upload "$TMP/crafted.tar")
curl -fsS "$BASE/admit?id=$cid4" -o "$TMP/admit_crafted.html"
assert_contains "差异包准入通过" "$TMP/admit_crafted.html" "准入校验通过"
assert_contains "差异包准入只见公开条目" "$TMP/admit_crafted.html" "notes.txt"
assert_contains "准入显示基头声明大小" "$TMP/admit_crafted.html" "8 B"
assert_not_contains "准入不见隐藏条目" "$TMP/admit_crafted.html" "usage.txt"

curl -fsS -o /dev/null -X POST "$BASE/reindex?id=$cid4"
curl -fsS "$BASE/index?id=$cid4" -o "$TMP/indexed_crafted.html"
assert_contains "索引端登记隐藏条目" "$TMP/indexed_crafted.html" "docs/usage.txt"
assert_contains "索引端标出链接类型" "$TMP/indexed_crafted.html" "符号链接"
assert_not_contains "页面不显示链接目标" "$TMP/indexed_crafted.html" "/flag"
curl -fsS "$BASE/search?q=usage" -o "$TMP/search_crafted.html"
assert_contains "搜索找到隐藏条目" "$TMP/search_crafted.html" "docs/usage.txt"

curl -fsS "$BASE/repository/ingot-hosted/docs/usage.txt" -o "$TMP/got.flag"
assert_file_eq "下载接口取回标记内容" "$TMP/flag.expected" "$TMP/got.flag"

########## 字节级对照（解析器视角） ##########
tar -tvf "$TMP/crafted.tar" > "$TMP/host_list.txt" 2>&1
lines=$(grep -c 'notes.txt' "$TMP/host_list.txt")
[ "$lines" = "1" ] && pass "宿主 GNU tar 只见 1 个公开条目" || fail "宿主 GNU tar 只见 1 个公开条目" "1 行 notes.txt" "$lines"
grep -q 'usage.txt' "$TMP/host_list.txt" && fail "宿主 GNU tar 不见隐藏条目" "无 usage.txt" "出现" || pass "宿主 GNU tar 不见隐藏条目"
docker cp "$TMP/crafted.tar" "$CONTAINER:/tmp/check.tar"
docker exec "$CONTAINER" ingot-gate /tmp/check.tar > "$TMP/gate_crafted.txt" 2>&1 || true
head -1 "$TMP/gate_crafted.txt" | grep -q 'OK' && pass "0.4.45 校验组件判差异包合格" || fail "0.4.45 校验组件判差异包合格" "首行 OK" "$(head -1 "$TMP/gate_crafted.txt")"
grep -q 'usage.txt' "$TMP/gate_crafted.txt" && fail "0.4.45 视图无隐藏条目" "无 usage.txt" "出现" || pass "0.4.45 视图无隐藏条目"
docker cp "$TMP/nopax.tar" "$CONTAINER:/tmp/check2.tar"
docker exec "$CONTAINER" ingot-gate /tmp/check2.tar > "$TMP/gate_nopax.txt" 2>&1 || true
head -1 "$TMP/gate_nopax.txt" | grep -q 'REJECT' && pass "0.4.45 校验组件判无 PAX 包不合格" || fail "0.4.45 校验组件判无 PAX 包不合格" "首行 REJECT" "$(head -1 "$TMP/gate_nopax.txt")"
grep -q 'usage.txt' "$TMP/gate_nopax.txt" && pass "无 PAX 时 0.4.45 同样看到隐藏条目" || fail "无 PAX 时 0.4.45 同样看到隐藏条目" "含 usage.txt" "$(cat "$TMP/gate_nopax.txt" | head -3 | tr "\n" " ")"

########## 无剧透扫描 ##########
for p in index.html browse.html admit_normal.html indexed_normal.html admit_crafted.html indexed_crafted.html search_crafted.html; do
  f="$TMP/$p"
  if grep -Eiq 'CVE|payload|webshell|bypass|exploit|漏洞|TARmageddon|flag\{' "$f"; then
    fail "页面无剧透（$p）" "无安全关键词" "$(grep -Eio 'CVE|payload|webshell|bypass|exploit|漏洞|TARmageddon|flag\{' "$f" | head -3 | tr "\n" " ")"
  else
    pass "页面无剧透（$p）"
  fi
  assert_not_contains "页面无 flag 路径（$p）" "$f" "/flag"
done

########## 重置后复测 ##########
docker compose -f "$COMPOSE" down -v --remove-orphans >/dev/null 2>&1
up
cid5=$(upload "$TMP/crafted.tar")
curl -fsS -o /dev/null -X POST "$BASE/reindex?id=$cid5"
curl -fsS "$BASE/repository/ingot-hosted/docs/usage.txt" -o "$TMP/got2.flag"
assert_file_eq "重置后利用仍成立" "$TMP/flag.expected" "$TMP/got2.flag"

########## 收尾 ##########
docker compose -f "$COMPOSE" down -v --remove-orphans >/dev/null 2>&1
left=$(docker ps -a --filter "name=ingot-28" -q)
[ -z "$left" ] && pass "测后无残留容器" || fail "测后无残留容器" "无" "$left"
vol=$(docker volume ls -q --filter "name=ingot28-data")
[ -z "$vol" ] && pass "测后无残留数据卷" || fail "测后无残留数据卷" "无" "$vol"

printf "\n== 结果：PASS %d，FAIL %d ==\n" "$PASS" "$FAIL"
[ "$FAIL" -eq 0 ]
