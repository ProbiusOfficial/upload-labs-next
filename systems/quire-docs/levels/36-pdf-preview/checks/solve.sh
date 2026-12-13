#!/usr/bin/env bash
set -euo pipefail

LEVEL_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PORT="${LAB_PORT:-18336}"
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

printf '[*] build and start level 36\n'
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" down -v >/dev/null 2>&1 || true
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" up -d --build >/dev/null
wait_ready

# ---------- A. service and isolation ----------
printf '[*] A. service and isolation\n'
HEALTH=$(curl -sS -w '\n%{http_code}' "$BASE/healthz")
check "healthz HTTP 200" "200" "$(code_of "$HEALTH")"
LOCAL_ADDR=$(ss -tln | grep ":$PORT " | awk '{print $4}' | head -1)
check "port bound only on loopback" "127.0.0.1:$PORT" "$LOCAL_ADDR"
PRIV=$(docker inspect quire-36 --format '{{.HostConfig.Privileged}}')
check "container not privileged" "false" "$PRIV"
MEM=$(docker inspect quire-36 --format '{{.HostConfig.Memory}}')
check "memory limit 512m" "536870912" "$MEM"
CPUS=$(docker inspect quire-36 --format '{{.HostConfig.NanoCPUs}}')
check "cpu limit 0.5" "500000000" "$CPUS"
MOUNTS=$(docker inspect quire-36 --format '{{json .Mounts}}')
check_true "named data volume mounted" "$(has "$MOUNTS" '36-pdf-preview_quire-36-data')"

# ---------- B. version and sandbox verification ----------
printf '[*] B. version and sandbox verification\n'
ENGINE=$(docker exec quire-36 gs --version 2>/dev/null | tr -d '\r')
printf '[*] ghostscript version in container: %s\n' "$ENGINE"
check_true "engine version recorded" "$([ -n "$ENGINE" ] && echo 1 || echo 0)"
check_true "engine below 10.08.0 (per ledger affected range)" "$(python3 -c "
v = '$ENGINE'.split('.')
print(1 if (int(v[0]), int(v[1])) < (10, 8) else 0)")"
HEALTH_ENGINE=$(curl -sS "$BASE/healthz" | json_val "['engine']")
check "healthz reports same engine" "$ENGINE" "$HEALTH_ENGINE"
# behavioral sandbox check: same gs invocation the service uses, fed a classic escape
docker exec quire-36 sh -c "printf '%s\n' '%!PS' '(%pipe%/usr/bin/id) (r) file == flush' > /tmp/escape.ps && gs -dSAFER -dBATCH -dNOPAUSE -dQUIET -sDEVICE=png16m -o /dev/null /tmp/escape.ps >/dev/null 2>&1; echo \$?" > /tmp/gs_escape_rc 2>/dev/null || true
check "classic pipe escape blocked by sandbox (rc!=0)" "$([ "$(cat /tmp/gs_escape_rc | tr -d '\r')" != "0" ] && echo 1 || echo 0)" "1"
GS_ERR=$(docker exec quire-36 sh -c "gs -dSAFER -dBATCH -dNOPAUSE -dQUIET -sDEVICE=png16m -o /dev/null /tmp/escape.ps 2>&1 || true")
check_true "sandbox error is invalidfileaccess" "$(has "$GS_ERR" 'invalidfileaccess')"

# ---------- C. pages and shell ----------
printf '[*] C. pages and shell\n'
for pg in "/" "/upload"; do
  R=$(curl -sS -w '\n%{http_code}' "$BASE$pg")
  check "page $pg HTTP 200" "200" "$(code_of "$R")"
done
HOME_HTML=$(curl -sS "$BASE/")
check_true "sidebar rendered" "$(has "$HOME_HTML" 'qd-sidebar')"
check_true "empty jobs hint shown" "$(has "$HOME_HTML" '还没有转换作业')"
check_true "upload form present" "$(has "$(curl -sS "$BASE/upload")" 'upload-form')"
check_true "shared stylesheet served" "$(has "$(curl -sS "$BASE/static/quire.css")" '.qd-sidebar')"
LEAK=0
for pg in "/" "/upload" "/healthz" "/static/quire.css" "/static/quire.js"; do
  B=$(curl -sS "$BASE$pg")
  if grep -qiE 'CVE-|vulnerability|exploit|bypass|SAFER|flag\{|/flag' <<<"$B"; then LEAK=1; fi
done
check "no spoiler keywords on pages/apis" "0" "$LEAK"

# ---------- D. normal business ----------
printf '[*] D. normal business\n'
TMPDIR=$(mktemp -d)
python3 - "$TMPDIR" <<'PY'
import sys
d = sys.argv[1]
def pdf(pages):
    font_num = 3 + 2 * pages
    objs = []
    objs.append("1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n")
    kids = " ".join("%d 0 R" % (3 + 2 * i) for i in range(pages))
    objs.append("2 0 obj<</Type/Pages/Kids[%s]/Count %d>>endobj\n" % (kids, pages))
    n = 3
    for i in range(pages):
        objs.append("%d 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 300 120]/Contents %d 0 R/Resources<</Font<</F1 %d 0 R>>>>>>endobj\n" % (n, n + 1, font_num))
        stream = "BT /F1 20 Tf 30 60 Td (Page %d of the preview) Tj ET" % (i + 1)
        objs.append("%d 0 obj<</Length %d>>stream\n%s\nendstream\nendobj\n" % (n + 1, len(stream), stream))
        n += 2
    objs.append("%d 0 obj<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>endobj\n" % font_num)
    out = "%PDF-1.4\n"
    offsets = []
    for o in objs:
        offsets.append(len(out.encode()))
        out += o
    xref_pos = len(out.encode())
    out += "xref\n0 %d\n0000000000 65535 f \n" % (n + 1)
    for off in offsets:
        out += "%010d 00000 n \n" % off
    out += "trailer<</Size %d/Root 1 0 R>>\nstartxref\n%d\n%%%%EOF" % (n + 1, xref_pos)
    return out.encode()
open(d + '/one.pdf', 'wb').write(pdf(1))
open(d + '/two.pdf', 'wb').write(pdf(2))
open(d + '/corrupt.pdf', 'wb').write(b'%PDF-1.4 broken garbage')
PY
{
  echo '%!PS-Adobe-3.0'
  echo '(%pipe%/usr/bin/id) (r) file def'
} > "$TMPDIR/read.ps"
{
  echo '%!PS-Adobe-3.0'
  echo '/Helvetica findfont 24 scalefont setfont 72 720 moveto (sandbox ok) show showpage'
} > "$TMPDIR/hello.ps"
R=$(curl -sS -w '\n%{http_code}' -F "document=@$TMPDIR/one.pdf" "$BASE/api/preview")
check "one page pdf HTTP 200" "200" "$(code_of "$R")"
check "one page pdf status done" "done" "$(body_of "$R" | json_val "['status']")"
check "one page pdf pages" "1" "$(body_of "$R" | json_val "['pages']")"
JOB1=$(body_of "$R" | json_val "['job_id']")
PNG=$(curl -sS "$BASE/jobs/$JOB1/page/1.png" | head -c 8 | od -An -tx1 | tr -d ' \n')
check "page 1 is a real PNG" "89504e470d0a1a0a" "$PNG"
JOBPAGE=$(curl -sS "$BASE/jobs/$JOB1")
check_true "job page shows page count" "$(has "$JOBPAGE" '第 1 页')"
check_true "job page shows engine version" "$(has "$JOBPAGE" "$ENGINE")"
R=$(curl -sS -F "document=@$TMPDIR/two.pdf" "$BASE/api/preview")
check "two page pdf pages" "2" "$(json_val "['pages']" <<<"$R")"
JOB2=$(json_val "['job_id']" <<<"$R")
PNG2=$(curl -sS "$BASE/jobs/$JOB2/page/2.png" | head -c 8 | od -An -tx1 | tr -d ' \n')
check "page 2 is a real PNG" "89504e470d0a1a0a" "$PNG2"
check "page beyond range HTTP 404" "404" "$(code_of "$(curl -sS -w '\n%{http_code}' -o /dev/null "$BASE/jobs/$JOB2/page/3.png")")"
check_true "index lists jobs" "$(has "$(curl -sS "$BASE/")" 'one.pdf')"

# ---------- E. boundary and negative controls ----------
printf '[*] E. boundary and negative controls\n'
R=$(curl -sS -w '\n%{http_code}' -X POST "$BASE/api/preview")
check "missing file field HTTP 400" "400" "$(code_of "$R")"
check_true "missing file error is neutral" "$(has "$(body_of "$R")" '请选择要上传的 PDF 文档')"
R=$(curl -sS -w '\n%{http_code}' -F "document=@$TMPDIR/one.pdf;filename=doc.txt" "$BASE/api/preview")
check "wrong extension HTTP 400" "400" "$(code_of "$R")"
R=$(curl -sS -w '\n%{http_code}' -F "document=@/etc/hostname;filename=fake.pdf" "$BASE/api/preview")
check "non pdf magic rejected" "400" "$(code_of "$R")"
check_true "magic error is neutral" "$(has "$(body_of "$R")" '不是有效的 PDF')"
R=$(curl -sS -F "document=@$TMPDIR/corrupt.pdf" "$BASE/api/preview")
check "corrupt pdf job failed" "failed" "$(json_val "['status']" <<<"$R")"
check_true "corrupt pdf error is neutral" "$(grep -qE '渲染失败|未生成任何预览页' <<<"$R" && echo 1 || echo 0)"
R=$(curl -sS -w '\n%{http_code}' "$BASE/jobs/99999")
check "unknown job page HTTP 404" "404" "$(code_of "$R")"
R=$(curl -sS -w '\n%{http_code}' "$BASE/api/jobs/99999")
check "unknown job api HTTP 404" "404" "$(code_of "$R")"
# process observation: no ghostscript left running after jobs
GS_LEFT=$(docker exec quire-36 sh -c 'pgrep -x gs || true' 2>/dev/null)
check "no ghostscript process left after jobs" "" "$GS_LEFT"
# sandbox check -> flag（研究关判定）
R=$(curl -sS -w '\n%{http_code}' -F "sample=@$TMPDIR/read.ps" "$BASE/api/sandbox-check")
check "sandbox check blocks file access" "200" "$(code_of "$R")"
check "sandbox check returns injected flag" "$FLAG" "$(body_of "$R" | json_val "['flag']")"
R=$(curl -sS -w '\n%{http_code}' -F "sample=@$TMPDIR/hello.ps" "$BASE/api/sandbox-check")
check "sandbox check rejects normal sample" "403" "$(code_of "$R")"
check "no flag on normal sample" "0" "$(has "$(body_of "$R")" 'flag{')"
# no flag exposure
LEAK2=0
for pg in "/" "/healthz" "/jobs/$JOB1" "/api/jobs/$JOB1"; do
  if curl -sS "$BASE$pg" | grep -q 'flag{'; then LEAK2=1; fi
done
check "no flag exposed via pages/apis" "0" "$LEAK2"

# ---------- F. reset and retest ----------
printf '[*] F. reset and retest\n'
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" down -v >/dev/null
docker compose -f "$LEVEL_DIR/docker/docker-compose.yaml" up -d >/dev/null
wait_ready
check_true "jobs gone after reset" "$(has "$(curl -sS "$BASE/")" '还没有转换作业')"
R=$(curl -sS -w '\n%{http_code}' -F "document=@$TMPDIR/one.pdf" "$BASE/api/preview")
check "preview after reset HTTP 200" "200" "$(code_of "$R")"
check "preview after reset done" "done" "$(body_of "$R" | json_val "['status']")"
check "healthz after reset" "200" "$(code_of "$(curl -sS -w '\n%{http_code}' "$BASE/healthz")")"

rm -rf "$TMPDIR"
printf '\n========== summary ==========\n'
printf 'pass: %d, fail: %d\n' "$PASS" "$FAIL"
if [ "$FAIL" -gt 0 ]; then exit 1; fi
