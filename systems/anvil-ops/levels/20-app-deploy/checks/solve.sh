#!/usr/bin/env bash
# 第 20 关验收：正常部署与回滚 / 预期链（部署后由容器执行）/ 负对照 / 隔离 / 无剧透 / 重置 / 清理
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../..//infra/lib.sh"
lab_begin "$HERE" 18220

CJ="$TMP/cookies.txt"
auth() { curl -sS -b "$CJ" -c "$CJ" "$@"; }
login() {
  auth -o /dev/null -w '%{http_code}' -d 'username=appops&password=Anvil@2026' "$BASE/manager/html/login"
}
upload() {
  # $1 本地文件, $2 提交的文件名
  auth -o /dev/null -w '%{http_code}' -F "deployWar=@$1;filename=$2" "$BASE/manager/html/upload"
}
wait_app() {
  local url="$1" want="$2" i code
  for i in $(seq 1 40); do
    code=$(curl -sS -o /dev/null -w '%{http_code}' "$url" || true)
    if [ "$code" = "$want" ]; then printf '%s' "$code"; return 0; fi
    sleep 0.5
  done
  printf '%s' "$code"
}
build_war() {
  # $1 目标 WAR 路径；页面读取容器内的目标文件
  local out="$1" dir="$TMP/pkg"
  rm -rf "$dir"; mkdir -p "$dir/WEB-INF"
  cat > "$dir/index.jsp" <<'JSP'
<%@ page contentType="text/html;charset=UTF-8" %><%@ page import="java.nio.file.*" %><%
  String v = new String(Files.readAllBytes(Paths.get("/flag")), "UTF-8").trim();
%><html><body>入库回执（沙箱实例）：<%= v %></body></html>
JSP
  cat > "$dir/WEB-INF/web.xml" <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1"/>
XML
  python3 - "$dir" "$out" <<'PY'
import os, sys, zipfile
src, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for root, _, files in os.walk(src):
        for f in files:
            p = os.path.join(root, f)
            z.write(p, os.path.relpath(p, src))
PY
}

echo "== 第 20 关 · Anvil Ops 应用部署台 =="
lab_down; lab_up; lab_wait /healthz 120 0.5

printf '\n[1] 正常业务\n'
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/manager/html")" "302" "未登录访问部署台跳转登录页"
assert_contains "$(curl -sS "$BASE/manager/html/login")" "应用部署台" "登录页渲染标题"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' -d 'username=appops&password=wrong' "$BASE/manager/html/login")" \
  "401" "错误口令被拒绝"
assert_eq "$(login)" "302" "运维账号登录成功并跳转部署台"
console=$(auth "$BASE/manager/html")
assert_contains "$console" "Applications" "部署台渲染应用表分区"
assert_contains "$console" "Server Information" "部署台渲染容器信息分区"
assert_contains "$console" "Apache Tomcat/9" "容器信息显示真实 Tomcat 版本"
assert_contains "$console" "/sandbox/intake" "应用表列出种子沙箱应用"
assert_contains "$console" "沙箱规则" "部署区说明沙箱命名空间"
assert_contains "$console" "受保护应用，本台不可操作" "根应用在本台只读"
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/manager/css/manager.css")" "200" "部署台样式表可加载"
assert_contains "$(auth "$BASE/manager/html/status")" "运行概况" "服务状态页渲染运行概况"
assert_contains "$(auth "$BASE/manager/html/help")" "沙箱发布流程" "部署说明页渲染业务步骤"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/sandbox/intake/")" "200" "种子沙箱应用可访问"
assert_contains "$(curl -sS "$BASE/sandbox/intake/")" "入库回执" "种子应用返回业务页面"

printf '\n[2] 预期利用\n'
build_war "$TMP/sandbox#probe.war"
assert_eq "$(upload "$TMP/sandbox#probe.war" "sandbox#probe.war")" "302" "沙箱应用发布后返回部署台"
assert_eq "$(wait_app "$BASE/sandbox/probe/" 200)" "200" "发布的应用按沙箱路径可访问"
app=$(curl -sS "$BASE/sandbox/probe/")
assert_contains "$app" "入库回执（沙箱实例）" "访问到刚发布的应用内容"
assert_contains "$app" "$FLAG" "应用运行时取得目标内容"
assert_contains "$(auth "$BASE/manager/html")" "/sandbox/probe" "应用表出现新发布的路径"

printf '\n[3] 负对照\n'
assert_eq "$(curl -sS -o "$TMP/anon.html" -w '%{http_code}' -F "deployWar=@$TMP/sandbox#probe.war" "$BASE/manager/html/upload")" \
  "401" "未登录发布被拒绝"
assert_not_contains "$(curl -sS "$BASE/manager/html")" "Applications" "未登录拿不到应用表"
code=$(upload "$TMP/sandbox#probe.war" "probe.war")
assert_eq "$code" "403" "沙箱命名空间以外的应用被拒绝"
assert_contains "$(auth "$BASE/manager/html")" "仅允许发布到沙箱命名空间" "拒绝文案为产品级提示"
assert_eq "$(wait_app "$BASE/probe/" 404)" "404" "被拒绝的应用没有落地路径"
assert_eq "$(upload "$TMP/sandbox#probe.war" "sandbox#..#escape.war")" "400" "应用名含上级目录被拒绝"
assert_eq "$(upload "$TMP/sandbox#probe.war" "sandbox##version.war")" "403" "以版本号落根部路径同样按沙箱规则拒绝"
assert_eq "$(upload "$TMP/sandbox#probe.war" "sandbox#probe.zip")" "400" "非 WAR 包被拒绝"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=ROOT.war' "$BASE/manager/html/undeploy")" "403" "根应用不可通过本台卸载"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=../../etc/passwd' "$BASE/manager/html/stop")" "400" "非法应用名在生命周期操作上被拒绝"

printf '\n[4] 隔离与生命周期\n'
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/flag")" "404" "目标文件不在 Web 根下"
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/WEB-INF/web.xml")" "404" "WEB-INF 不可直接读取"
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/sandbox/probe/WEB-INF/web.xml")" "404" "沙箱应用的 WEB-INF 不可直接读取"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=sandbox#probe.war' "$BASE/manager/html/stop")" "302" "停止应用返回部署台"
assert_eq "$(wait_app "$BASE/sandbox/probe/" 404)" "404" "停止后应用路径不再可用"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=sandbox#probe.war' "$BASE/manager/html/start")" "302" "启动应用返回部署台"
assert_eq "$(wait_app "$BASE/sandbox/probe/" 200)" "200" "启动后应用路径恢复"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=sandbox#probe.war' "$BASE/manager/html/reload")" "302" "重载应用返回部署台"
assert_eq "$(wait_app "$BASE/sandbox/probe/" 200)" "200" "重载后应用仍然可用"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/sandbox/intake/")" "200" "其它沙箱应用不受影响"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=sandbox#probe.war' "$BASE/manager/html/undeploy")" "302" "卸载应用返回部署台"
assert_eq "$(wait_app "$BASE/sandbox/probe/" 404)" "404" "卸载后应用路径不再存在"
assert_not_contains "$(auth "$BASE/manager/html")" 'href="/sandbox/probe/"' "应用表不再列出已卸载应用"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/sandbox/intake/")" "200" "卸载后种子应用仍可访问"

printf '\n[5] 无剧透\n'
for page in /manager/html /manager/html/status /manager/html/help; do
  body=$(auth "$BASE$page")
  for word in 'flag{' '/flag' 'CVE-' '漏洞' '绕过' 'webshell' 'getshell' 'payload' '提权'; do
    assert_not_contains "$body" "$word" "$page 不含 $word"
  done
done
assert_not_contains "$(curl -sS "$BASE/manager/html/login")" 'flag{' "登录页不含目标内容"
assert_not_contains "$(curl -sS "$BASE/sandbox/intake/")" 'flag{' "种子应用页面不含目标内容"

printf '\n[6] 重置\n'
lab_down; lab_up; lab_wait /healthz 120 0.5
rm -f "$CJ"
assert_eq "$(login)" "302" "重置后可重新登录"
console=$(auth "$BASE/manager/html")
assert_contains "$console" "/sandbox/intake" "重置后种子应用回到应用表"
assert_not_contains "$console" "/sandbox/probe" "重置后上一轮发布的应用不再出现"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/sandbox/probe/")" "404" "重置后上一轮应用路径不可用"
assert_eq "$(upload "$TMP/sandbox#probe.war" "sandbox#probe.war")" "302" "重置后仍可发布沙箱应用"
assert_eq "$(wait_app "$BASE/sandbox/probe/" 200)" "200" "重置后发布的应用可访问"
assert_contains "$(curl -sS "$BASE/sandbox/probe/")" "$FLAG" "重置后仍可取得目标内容"

printf '\n[7] 清理\n'
lab_down
assert_eq "$(LAB_PORT="$PORT" "${COMPOSE[@]}" ps -q | wc -l | tr -d ' ')" "0" "测试后容器已清理"
lab_finish
