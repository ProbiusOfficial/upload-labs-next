#!/usr/bin/env bash
set -euo pipefail

LEVEL_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PORT="${LAB_PORT:-18329}"
BASE="http://127.0.0.1:$PORT"
FLAG="${LAB_FLAG:-flag{local_$(openssl rand -hex 16)}}"
export LAB_FLAG="$FLAG"
PASS=0
FAIL=0

check() {
  local name="$1" expected="$2" actual="$3"
  if [ "$expected" = "$actual" ]; then
    PASS=$((PASS+1)); printf '[PASS] %s\n' "$name"
  else
    FAIL=$((FAIL+1)); printf '[FAIL] %s | expected: %s | actual: %s\n' "$name" "$expected" "$actual"
  fi
}
check_true() {
  local name="$1" actual="$2"
  if [ "$actual" = "1" ]; then
    PASS=$((PASS+1)); printf '[PASS] %s\n' "$name"
  else
    FAIL=$((FAIL+1)); printf '[FAIL] %s | expected: 1 | actual: 0\n' "$name"
  fi
}
has() { if grep -q -- "$2" <<<"$1"; then echo 1; else echo 0; fi; }
code_of() { tail -n 1 <<<"$1"; }
body_of() { sed '$d' <<<"$1"; }
json_val() { python3 -c "import json,sys; print(json.loads(sys.stdin.read())$1)" 2>/dev/null || true; }

cleanup() {
  printf '[*] cleanup: docker compose down -v\n'
  docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" down -v >/dev/null 2>&1 || true
}
trap cleanup EXIT

wait_ready() {
  local n=0
  until curl -sf "$BASE/healthz" >/dev/null 2>&1; do
    n=$((n+1))
    if [ "$n" -ge 60 ]; then
      printf '[FAIL] service not ready | expected: 200 | actual: timeout\n'
      exit 1
    fi
    sleep 1
  done
}

printf '[*] build and start level 29\n'
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" down -v >/dev/null 2>&1 || true
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" up -d --build >/dev/null
wait_ready

# ---------- A. service and isolation ----------
printf '[*] A. service and isolation\n'
HEALTH=$(curl -sS -w '\n%{http_code}' "$BASE/healthz")
check "healthz HTTP 200" "200" "$(code_of "$HEALTH")"
LOCAL_ADDR=$(ss -tln | grep ":$PORT " | awk '{print $4}' | head -1)
check "port bound only on loopback" "127.0.0.1:$PORT" "$LOCAL_ADDR"
PRIV=$(docker inspect quire-29 --format '{{.HostConfig.Privileged}}')
check "container not privileged" "false" "$PRIV"
MEM=$(docker inspect quire-29 --format '{{.HostConfig.Memory}}')
check "memory limit 512m" "536870912" "$MEM"
CPUS=$(docker inspect quire-29 --format '{{.HostConfig.NanoCPUs}}')
check "cpu limit 0.5" "500000000" "$CPUS"
TMPFS=$(docker inspect quire-29 --format '{{json .HostConfig.Tmpfs}}')
check_true "extract workspace is a bounded tmpfs" "$(has "$TMPFS" '/extract')"
QUOTA=$(curl -sS "$BASE/api/quota")
WS_TOTAL=$(json_val "['workspace_total']" <<<"$QUOTA")
check "tmpfs workspace size 96m" "100663296" "$WS_TOTAL"

# ---------- B. pages and shell ----------
printf '[*] B. pages and shell\n'
for pg in "/" "/pack"; do
  R=$(curl -sS -w '\n%{http_code}' "$BASE$pg")
  check "page $pg HTTP 200" "200" "$(code_of "$R")"
done
HOME_HTML=$(curl -sS "$BASE/")
check_true "sidebar rendered" "$(has "$HOME_HTML" 'qd-sidebar')"
check_true "empty jobs hint shown" "$(has "$HOME_HTML" '还没有打包作业')"
check_true "upload form present" "$(has "$(curl -sS "$BASE/pack")" 'pack-form')"
check_true "shared stylesheet served" "$(has "$(curl -sS "$BASE/static/quire.css")" '.qd-sidebar')"
LEAK=0
for pg in "/" "/pack" "/healthz" "/api/quota"; do
  B=$(curl -sS "$BASE$pg")
  if grep -qiE 'CVE-|vulnerability|exploit|bypass|bomb|flag\{|/flag' <<<"$B"; then LEAK=1; fi
done
check "no spoiler keywords on pages/apis" "0" "$LEAK"

# ---------- C. normal business (safe pack succeeds) ----------
printf '[*] C. normal business\n'
TMPDIR=$(mktemp -d)
python3 - "$TMPDIR" <<'PY'
import sys, tarfile, io
d = sys.argv[1]
def add(t, name, text):
    data = text.encode()
    i = tarfile.TarInfo(name=name); i.size = len(data)
    t.addfile(i, io.BytesIO(data))
with tarfile.open(d + '/assets.tar.gz', 'w:gz') as t:
    add(t, 'logo.svg', '<svg/>')
    add(t, 'css/site.css', 'body{}')
    add(t, 'docs/说明.txt', '素材说明')
with tarfile.open(d + '/longpath.tar.gz', 'w:gz') as t:
    long_name = 'deep/' + '/'.join(['d%02d' % i for i in range(40)]) + '/file.txt'
    print('long path length:', len(long_name))
    add(t, long_name, 'long path content')
with tarfile.open(d + '/trav.tar.gz', 'w:gz') as t:
    add(t, '../escape.txt', 'should be skipped')
    add(t, 'ok.txt', 'kept')
with tarfile.open(d + '/empty.tar.gz', 'w:gz') as t:
    pass
open(d + '/bad.tar.gz', 'wb').write(b'not a gzip stream')
PY
R=$(curl -sS -w '\n%{http_code}' -F "archive=@$TMPDIR/assets.tar.gz" "$BASE/api/pack")
check "normal pack HTTP 200" "200" "$(code_of "$R")"
check "normal pack status done" "done" "$(body_of "$R" | json_val "['status']")"
check "normal pack file count" "3" "$(body_of "$R" | json_val "['file_count']")"
JOB1=$(body_of "$R" | json_val "['job_id']")
DL=$(curl -sS -w '\n%{http_code}' "$BASE/download/$JOB1" -o "$TMPDIR/repack.tar.gz")
check "repack download HTTP 200" "200" "$(code_of "$DL")"
check_true "repack contains original files" "$(python3 -c "
import tarfile
t = tarfile.open('$TMPDIR/repack.tar.gz')
names = t.getnames()
print(1 if 'logo.svg' in names and 'css/site.css' in names else 0)")"
check "unknown download HTTP 404" "404" "$(code_of "$(curl -sS -w '\n%{http_code}' -o /dev/null "$BASE/download/99999")")"

# ---------- D. boundary controls ----------
printf '[*] D. boundary controls\n'
R=$(curl -sS -w '\n%{http_code}' -X POST "$BASE/api/pack")
check "missing file field HTTP 400" "400" "$(code_of "$R")"
R=$(curl -sS -w '\n%{http_code}' -F "archive=@$TMPDIR/assets.tar.gz;filename=a.tar" "$BASE/api/pack")
check "wrong extension HTTP 400" "400" "$(code_of "$R")"
R=$(curl -sS -w '\n%{http_code}' -F "archive=@$TMPDIR/bad.tar.gz" "$BASE/api/pack")
check "corrupt gzip handled" "200" "$(code_of "$R")"
check "corrupt gzip status failed" "failed" "$(body_of "$R" | json_val "['status']")"
check_true "corrupt gzip error is neutral" "$(has "$(body_of "$R")" '配额超限或归档损坏')"
R=$(curl -sS -w '\n%{http_code}' -F "archive=@$TMPDIR/empty.tar.gz" "$BASE/api/pack")
check "empty pack status done" "done" "$(body_of "$R" | json_val "['status']")"
check "empty pack zero files" "0" "$(body_of "$R" | json_val "['file_count']")"
R=$(curl -sS -F "archive=@$TMPDIR/trav.tar.gz" "$BASE/api/pack")
check "traversal member skipped, one file kept" "1" "$(json_val "['file_count']" <<<"$R")"
R=$(curl -sS -F "archive=@$TMPDIR/longpath.tar.gz" "$BASE/api/pack")
check "long path member accepted" "done" "$(json_val "['status']" <<<"$R")"
check "long path file extracted untruncated" "1" "$(json_val "['file_count']" <<<"$R")"
JOB_LP=$(json_val "['job_id']" <<<"$R")
curl -sS "$BASE/download/$JOB_LP" -o "$TMPDIR/lp_repack.tar.gz"
check "long path content intact in repack" "long path content" "$(python3 -c "
import tarfile
t = tarfile.open('$TMPDIR/lp_repack.tar.gz')
m = [m for m in t.getmembers() if m.isfile() and len(m.name) > 170]
print(t.extractfile(m[0]).read().decode().strip() if m else 'MISSING')")"
WS_FREE_BEFORE=$(curl -sS "$BASE/api/quota" | json_val "['workspace_free']")
check "workspace free before bomb" "100663296" "$WS_FREE_BEFORE"
CHECK=$(curl -sS -w '\n%{http_code}' "$BASE/api/check")
check "check before exhaustion HTTP 403" "403" "$(code_of "$CHECK")"
check "check before exhaustion has no flag" "0" "$(has "$(body_of "$CHECK")" 'flag{')"

# ---------- E. bomb: compressed-size gate bypass, isolated quota error ----------
printf '[*] E. bomb: compressed gate bypass, isolated exhaustion\n'
python3 - "$TMPDIR" <<'PY'
import sys, tarfile, io
d = sys.argv[1]
chunk = b'0' * (1024 * 1024)
with tarfile.open(d + '/bomb.tar.gz', 'w:gz', compresslevel=9) as t:
    i = tarfile.TarInfo(name='zeros.bin')
    i.size = 512 * 1024 * 1024
    src = io.BytesIO(b'')
    # stream zeros without holding 512MB in memory
    class Z:
        def __init__(s, total): s.left = total
        def read(s, n=-1):
            if s.left <= 0: return b''
            n = min(n if n > 0 else s.left, s.left, 1024 * 1024)
            s.left -= n
            return chunk[:n]
    t.addfile(i, Z(512 * 1024 * 1024))
PY
BOMB_CS=$(stat -c '%s' "$TMPDIR/bomb.tar.gz")
printf '[*] bomb compressed size: %s bytes (declared 536870912)\n' "$BOMB_CS"
check_true "bomb compressed under 10MB gate" "$([ "$BOMB_CS" -lt 10485760 ] && echo 1 || echo 0)"
check_true "bomb compression ratio over 100x" "$([ $((536870912 / BOMB_CS)) -gt 100 ] && echo 1 || echo 0)"
TIME_TOTAL=$(curl -sS -w '%{time_total}' -F "archive=@$TMPDIR/bomb.tar.gz" "$BASE/api/pack" -o "$TMPDIR/bomb_resp.json")
check "bomb job status failed" "failed" "$(json_val "['status']" < "$TMPDIR/bomb_resp.json")"
check "bomb error is quota exhaustion" "作业区配额超限或归档损坏" "$(json_val "['error']" < "$TMPDIR/bomb_resp.json")"
BOMB_WRITTEN=$(json_val "['written_size']" < "$TMPDIR/bomb_resp.json")
printf '[*] bomb bytes written before quota stop: %s\n' "$BOMB_WRITTEN"
check_true "written bounded by workspace (<= 96m + slack)" "$([ "$BOMB_WRITTEN" -le 110000000 ] && echo 1 || echo 0)"
check_true "bomb request returned within 30s" "$(python3 -c "print(1 if float('$TIME_TOTAL') < 30 else 0)")"
BOMB_DUR=$(json_val "['duration_ms']" < "$TMPDIR/bomb_resp.json")
check_true "server-side duration recorded" "$([ "$BOMB_DUR" -gt 0 ] && echo 1 || echo 0)"
printf '[*] bomb server-side duration: %s ms, wall: %s s\n' "$BOMB_DUR" "$TIME_TOTAL"
# service survival
check "healthz after bomb" "200" "$(code_of "$(curl -sS -w '\n%{http_code}' "$BASE/healthz")")"
OOM=$(docker inspect quire-29 --format '{{.State.OOMKilled}}')
check "container not OOM killed" "false" "$OOM"
RUNNING=$(docker inspect quire-29 --format '{{.State.Running}}')
check "container still running" "true" "$RUNNING"
WS_FREE_AFTER=$(curl -sS "$BASE/api/quota" | json_val "['workspace_free']")
check "workspace reclaimed after cleanup" "100663296" "$WS_FREE_AFTER"
R=$(curl -sS -F "archive=@$TMPDIR/assets.tar.gz" "$BASE/api/pack")
check "normal pack still works after bomb" "done" "$(json_val "['status']" <<<"$R")"
CHECK=$(curl -sS -w '\n%{http_code}' "$BASE/api/check")
check "check returns injected flag after exhaustion" "$FLAG" "$(json_val "['flag']" <<<"$(body_of "$CHECK")")"
CHECK=$(curl -sS -w '\n%{http_code}' "$BASE/api/check")
check "check stays granted for qualifying job" "200" "$(code_of "$CHECK")"
# no flag exposure on ungated pages/apis（/api/check 的返回由前面的判定断言覆盖）
LEAK2=0
for pg in "/" "/api/quota"; do
  if curl -sS "$BASE$pg" | grep -q 'flag{'; then LEAK2=1; fi
done
check "no flag exposed via pages/apis" "0" "$LEAK2"

# ---------- F. reset and retest ----------
printf '[*] F. reset and retest\n'
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" down -v >/dev/null
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" up -d >/dev/null
wait_ready
check_true "jobs gone after reset" "$(has "$(curl -sS "$BASE/")" '还没有打包作业')"
check_true "packs gone after reset" "$([ -z "$(docker exec quire-29 sh -c 'ls /data/packs 2>/dev/null')" ] && echo 1 || echo 0)"
R=$(curl -sS -w '\n%{http_code}' -F "archive=@$TMPDIR/assets.tar.gz" "$BASE/api/pack")
check "pack after reset HTTP 200" "200" "$(code_of "$R")"
CHECK=$(curl -sS -w '\n%{http_code}' "$BASE/api/check")
check "check after reset HTTP 403" "403" "$(code_of "$CHECK")"
check "healthz after reset" "200" "$(code_of "$(curl -sS -w '\n%{http_code}' "$BASE/healthz")")"

rm -rf "$TMPDIR"
printf '\n========== summary ==========\n'
printf 'pass: %d, fail: %d\n' "$PASS" "$FAIL"
if [ "$FAIL" -gt 0 ]; then exit 1; fi
