#!/usr/bin/env bash
# 第 18 关验收：正常同步 / 预期链（随包作业由收件箱自动执行）/ 负对照 / 隔离 / 无剧透 / 重置
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../..//infra/lib.sh"
lab_begin "$HERE" 18218

CJ="$TMP/cookies.txt"
auth() { curl -sS -b "$CJ" -c "$CJ" "$@"; }
login() {
  auth -o /dev/null -w '%{http_code}' -d 'username=opsadmin&password=Anvil@2026' "$BASE/exchange/login"
}
upload() {
  auth -o /dev/null -w '%{redirect_url}' -F "partner=$1" -F "file=@$2;filename=$3" "$BASE/exchange/inbox/upload"
}
wait_done() {
  local id="$1" i out
  for i in $(seq 1 40); do
    out=$(auth "$BASE/exchange/jobs?id=$id" || true)
    case "$out" in
      *待人工处理*|*处理失败*) printf '%s' "$out"; return 0 ;;
      *已处理*) printf '%s' "$out"; return 0 ;;
    esac
    sleep 0.5
  done
  printf '%s' "$out"
}
jobcount() {
  auth "$BASE/exchange/console" | grep -o 'JOB-[0-9]\{8\}-[0-9]\{3\}' | sort -u | wc -l | tr -d ' '
}

echo "== 第 18 关 · Anvil Ops 数据交换（批量导入） =="
lab_down; lab_up; lab_wait /healthz 120 0.5

printf '\n[1] 正常业务\n'
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/exchange/console")" "302" "未登录访问控制台跳转登录页"
assert_contains "$(curl -sS "$BASE/exchange/login")" "运维账号" "登录页渲染运维账号表单"
assert_eq "$(login)" "302" "运维账号登录成功并跳转概览"
console=$(auth "$BASE/exchange/console")
assert_contains "$console" "伙伴连接" "概览显示伙伴连接卡片"
assert_contains "$console" "华东物流" "概览列出已有伙伴"
assert_contains "$console" "自动作业：<b>已开启</b>" "概览显示自动作业已开启"
assert_contains "$console" "收件箱与自动作业" "概览解释收件箱处理方式"
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/samples/sample-sync.zip")" "200" \
  "控制台提供示例同步包下载"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'name=北方仓储&protocol=SFTP&host=10.20.7.9:5022&direction=接收' "$BASE/exchange/partners")" \
  "302" "新增伙伴连接后返回伙伴列表"
assert_contains "$(auth "$BASE/exchange/partners")" "北方仓储" "伙伴列表出现新增伙伴"
redir=$(upload "华东物流" "$HERE/src/seed/quarter-close.zip" "quarter-close.zip")
assert_contains "$redir" "/exchange/jobs?id=JOB-" "同步包接收后跳转作业详情"
J1="${redir##*id=}"
page=$(wait_done "$J1")
assert_contains "$page" "已处理" "正常同步包被自动作业处理完成"
assert_contains "$page" "[import] records: 2" "作业日志包含业务处理输出"
assert_contains "$page" "MANIFEST.TXT" "作业详情列出包内条目"
assert_contains "$page" "华东物流" "作业详情显示来源伙伴"

printf '\n[2] 反例\n'
before=$(jobcount)
code=$(curl -sS -o /dev/null -w '%{http_code}' -F 'partner=华东物流' \
  -F "file=@$HERE/src/seed/quarter-close.zip;filename=quarter-close.zip" "$BASE/exchange/inbox/upload")
assert_eq "$code" "302" "未登录上传同步包跳转登录页"
assert_eq "$(jobcount)" "$before" "未登录请求没有产生作业记录"
code=$(auth -o "$TMP/nonzip.html" -w '%{http_code}' -F 'partner=华东物流' \
  -F "file=@$HERE/src/seed/quarter-close.zip;filename=records.txt" "$BASE/exchange/inbox/upload")
assert_eq "$code" "400" "非 ZIP 文件被收件箱拒绝"
assert_contains "$(cat "$TMP/nonzip.html")" "仅支持 ZIP 同步包" "拒绝文案为产品级格式提示"
redir=$(upload "华东物流" "$HERE/src/seed/records-legacy.zip" "records-legacy.zip")
J2="${redir##*id=}"
page=$(wait_done "$J2")
assert_contains "$page" "待人工处理" "包内没有作业清单时作业转入人工处理"
assert_contains "$page" "没有作业清单" "作业日志说明转入人工处理的原因"
assert_not_contains "$page" "$FLAG" "无清单的包不会产生目标内容"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/exchange/inbound/$J1.zip")" "404" \
  "收件箱目录不通过控制台 HTTP 暴露"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/var/anvil/inbound/$J1.zip")" "404" \
  "包文件没有落在 Web 目录内"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'autorun=off' "$BASE/exchange/settings")" "302" \
  "关闭自动作业策略"
assert_contains "$(auth "$BASE/exchange/settings")" "已关闭" "策略页显示自动作业已关闭"
redir=$(upload "华东物流" "$HERE/src/seed/quarter-close.zip" "quarter-close.zip")
J3="${redir##*id=}"
page=$(wait_done "$J3")
assert_contains "$page" "待人工处理" "关闭自动作业后新到作业不执行"
assert_contains "$page" "自动作业已关闭" "作业日志记录策略原因"
assert_not_contains "$page" "records: 2" "关闭自动作业后作业脚本没有运行"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'autorun=on' "$BASE/exchange/settings")" "302" \
  "恢复自动作业策略"
assert_contains "$(auth "$BASE/exchange/settings")" "已开启" "策略页显示自动作业已开启"

printf '\n[3] 预期链：同步包携带作业脚本\n'
mkdir -p "$TMP/bundle/data"
cat > "$TMP/bundle/MANIFEST.TXT" <<'MANIFEST'
bundle=quarter-close
partner=huadong-logistics
action=import
script=import.sh
records=2
MANIFEST
cat > "$TMP/bundle/import.sh" <<'SCRIPT'
#!/bin/sh
echo "[import] reading data/records.csv"
awk 'END{print "[import] records:", NR-1}' data/records.csv
cat /flag
echo "[import] done"
SCRIPT
printf 'order,amount\nA-2203,99.00\n' > "$TMP/bundle/data/records.csv"
( cd "$TMP/bundle" && python3 -c "
import zipfile,os
with zipfile.ZipFile('$TMP/quarter-close.zip','w',zipfile.ZIP_DEFLATED) as z:
    for root,_,files in os.walk('.'):
        for f in files:
            p=os.path.join(root,f)
            z.write(p, os.path.relpath(p,'.'))
" )
redir=$(upload "华东物流" "$TMP/quarter-close.zip" "quarter-close.zip")
J4="${redir##*id=}"
assert_contains "$redir" "/exchange/jobs?id=JOB-" "作业脚本随包的同步包被收件箱接收"
page=$(wait_done "$J4")
assert_contains "$page" "已处理" "随包作业被自动执行"
assert_contains "$page" "$FLAG" "作业日志输出目标内容"
assert_contains "$page" "[import] reading data/records.csv" "作业脚本按预期读取随包数据"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/exchange/inbound/$J4.zip")" "404" \
  "取得结果的路径不是直接下载同步包"

printf '\n[4] 隔离\n'
CIDR="$(LAB_PORT="$PORT" LAB_FLAG="$FLAG" "${COMPOSE[@]}" ps -q)"
assert_eq "$(docker inspect -f '{{.HostConfig.Privileged}}' "$CIDR")" "false" "容器未启用 privileged"
assert_contains "$(LAB_PORT="$PORT" "${COMPOSE[@]}" port anvil-18 8080 2>/dev/null)" "127.0.0.1:" \
  "端口只绑定回环地址"
assert_contains "$(docker inspect -f '{{.HostConfig.Memory}}' "$CIDR")" "805306368" "容器内存上限已设置"

printf '\n[5] 无剧透\n'
lab_spoiler /exchange/login /exchange/console /exchange/partners /exchange/inbox /exchange/jobs /exchange/settings /assets/anvil.css
page=$(auth "$BASE/exchange/jobs?id=$J4")
assert_contains "$page" "处理日志" "作业详情提供处理日志"
assert_not_contains "$page" "CVE-" "作业详情不含 CVE 编号"
assert_not_contains "$page" "绕过" "控制台文案不含绕过术语"
assert_not_contains "$page" "webshell" "控制台文案不含脚本文件术语"
assert_not_contains "$(auth "$BASE/exchange/console")" "flag{" "概览不含目标内容"

printf '\n[6] 重置\n'
lab_reset; lab_wait /healthz 120 0.5
assert_contains "$(curl -sS "$BASE/exchange/login")" "运维账号" "重置后服务恢复"
assert_eq "$(login)" "302" "重置后可重新登录"
console=$(auth "$BASE/exchange/console")
assert_contains "$console" "自动作业：<b>已开启</b>" "重置后自动作业回到产品默认（开启）"
assert_contains "$console" "收件箱还没有作业" "重置后作业队列归零"
redir=$(upload "华东物流" "$HERE/src/seed/quarter-close.zip" "quarter-close.zip")
J5="${redir##*id=}"
assert_contains "$(wait_done "$J5")" "[import] records: 2" "重置后正常同步仍然成立"
redir=$(upload "华东物流" "$HERE/src/seed/quarter-close.zip" "quarter-close.zip")
J6="${redir##*id=}"
assert_contains "$(wait_done "$J6")" "已处理" "重置后同一同步包仍被自动处理"

printf '\n[7] 清理\n'
lab_down
assert_eq "$(LAB_PORT="$PORT" "${COMPOSE[@]}" ps -q | wc -l | tr -d ' ')" "0" "测试后容器已清理"
lab_finish
