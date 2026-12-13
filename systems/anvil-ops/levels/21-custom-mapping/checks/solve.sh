#!/usr/bin/env bash
# 第 21 关验收：正常发布与映射核对 / 预期链（自定义映射让静态扩展名按页面执行）/ 负对照 / 隔离 / 无剧透 / 重置 / 清理
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$HERE/../../../..//infra/lib.sh"
lab_begin "$HERE" 18221

CJ="$TMP/cookies.txt"
auth() { curl -sS -b "$CJ" -c "$CJ" "$@"; }
login() {
  auth -o /dev/null -w '%{http_code}' -d 'username=appdev&password=Anvil@2026' "$BASE/manager/html/login"
}
publish() {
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
detail() {
  auth "$BASE/manager/html/app?war=$1"
}
pack() {
  # $1 模式：mapped | plain | withpage；$2 输出 WAR
  local mode="$1" out="$2" dir
  dir="$TMP/pkg-$mode"
  rm -rf "$dir"; mkdir -p "$dir/WEB-INF"
  cat > "$dir/render.txt" <<'JSP'
<%@ page contentType="text/html;charset=UTF-8" %><%@ page import="java.nio.file.*" %><%
  String v = new String(Files.readAllBytes(Paths.get("/flag")), "UTF-8").trim();
%>组件渲染输出：<%= v %>
JSP
  if [ "$mode" = "mapped" ]; then
    cat > "$dir/WEB-INF/web.xml" <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
  <servlet>
    <servlet-name>jsp</servlet-name>
    <servlet-class>org.apache.jasper.servlet.JspServlet</servlet-class>
    <load-on-startup>3</load-on-startup>
  </servlet>
  <servlet-mapping>
    <servlet-name>jsp</servlet-name>
    <url-pattern>*.txt</url-pattern>
  </servlet-mapping>
</web-app>
XML
  elif [ "$mode" = "withpage" ]; then
    echo 'placeholder' > "$dir/index.jsp"
    cat > "$dir/WEB-INF/web.xml" <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1"/>
XML
  else
    cat > "$dir/WEB-INF/web.xml" <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1"/>
XML
  fi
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

echo "== 第 21 关 · Anvil Ops 组件管理台 =="
lab_down; lab_up; lab_wait /healthz 120 0.5

printf '\n[1] 正常业务\n'
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/manager/html")" "302" "未登录访问管理台跳转登录页"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' -d 'username=appdev&password=nope' "$BASE/manager/html/login")" "401" "错误口令被拒绝"
assert_eq "$(login)" "302" "组件开发账号登录成功"
console=$(auth "$BASE/manager/html")
assert_contains "$console" "Components" "管理台渲染组件表分区"
assert_contains "$console" "/apps/report" "组件表列出种子组件"
assert_contains "$console" "部署描述" "组件表提供部署描述入口"
assert_contains "$console" "包审计" "发布区说明包审计规则"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/apps/report/")" "200" "种子组件可访问"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/apps/report/LEGAL.txt")" "200" "种子组件的文本附件可访问"
d=$(detail "apps%23report.war")
assert_contains "$d" "*.txt" "部署描述列出 URL 映射"
assert_contains "$d" "org.apache.catalina.servlets.DefaultServlet" "部署描述列出声明的 servlet 类"
assert_contains "$d" "apps#report.war" "组件详情显示组件包名"

printf '\n[2] 预期利用\n'
pack mapped "$TMP/apps#render.war"
assert_eq "$(publish "$TMP/apps#render.war" "apps#render.war")" "302" "组件发布后返回管理台"
assert_eq "$(wait_app "$BASE/apps/render/render.txt" 200)" "200" "发布的组件按 /apps/ 路径可访问"
body=$(curl -sS "$BASE/apps/render/render.txt")
assert_contains "$body" "组件渲染输出" "被映射的扩展名按页面执行"
assert_contains "$body" "$FLAG" "执行结果取得目标内容"
d=$(detail "apps%23render.war")
assert_contains "$d" "org.apache.jasper.servlet.JspServlet" "部署描述显示组件声明的映射目标"
assert_contains "$(auth "$BASE/manager/html")" "/apps/render" "组件表出现新发布的路径"

printf '\n[3] 负对照\n'
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' -F "deployWar=@$TMP/apps#render.war" "$BASE/manager/html/upload")" "401" "未登录发布被拒绝"
assert_eq "$(publish "$TMP/apps#render.war" "render.war")" "403" "/apps/ 命名空间以外的发布被拒绝"
assert_contains "$(auth "$BASE/manager/html")" "仅允许发布到 /apps/ 命名空间" "拒绝文案为产品级提示"
assert_eq "$(wait_app "$BASE/render/" 404)" "404" "被拒绝的组件没有落地路径"
assert_eq "$(publish "$TMP/apps#render.war" "apps#..#escape.war")" "400" "包名含上级目录被拒绝"
pack withpage "$TMP/apps#blocked.war"
code=$(publish "$TMP/apps#blocked.war" "apps#blocked.war")
assert_eq "$code" "403" "含页面文件的组件包被审计拒绝"
assert_contains "$(auth "$BASE/manager/html")" "组件包不得包含页面文件" "审计拒绝文案说明规则"
assert_eq "$(wait_app "$BASE/apps/blocked/" 404)" "404" "被审计拒绝的组件没有落地"
pack plain "$TMP/apps#plain.war"
assert_eq "$(publish "$TMP/apps#plain.war" "apps#plain.war")" "302" "无映射的纯静态组件可以发布"
assert_eq "$(wait_app "$BASE/apps/plain/render.txt" 200)" "200" "无映射的文本文件按静态资源返回"
plain=$(curl -sS "$BASE/apps/plain/render.txt")
assert_contains "$plain" "<%@ page" "无映射时返回的是文件原文而不是执行结果"
assert_not_contains "$plain" "$FLAG" "无映射时取不到目标内容"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=ROOT.war' "$BASE/manager/html/undeploy")" "403" "根应用不可通过本台卸载"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=../../etc/passwd' "$BASE/manager/html/reload")" "400" "非法包名在生命周期操作上被拒绝"

printf '\n[4] 隔离与生命周期\n'
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/flag")" "404" "目标文件不在 Web 根下"
assert_eq "$(auth -o /dev/null -w '%{http_code}' "$BASE/apps/render/WEB-INF/web.xml")" "404" "组件的部署描述不可直接读取"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=apps#render.war' "$BASE/manager/html/reload")" "302" "重载组件返回管理台"
assert_eq "$(wait_app "$BASE/apps/render/render.txt" 200)" "200" "重载后组件仍按映射执行"
assert_contains "$(curl -sS "$BASE/apps/render/render.txt")" "$FLAG" "重载后仍可取得目标内容"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/apps/report/")" "200" "其它组件不受影响"
assert_eq "$(auth -o /dev/null -w '%{http_code}' -d 'war=apps#render.war' "$BASE/manager/html/undeploy")" "302" "卸载组件返回管理台"
assert_eq "$(wait_app "$BASE/apps/render/" 404)" "404" "卸载后组件路径不再存在"
assert_not_contains "$(auth "$BASE/manager/html")" 'href="/apps/render/"' "组件表不再列出已卸载组件"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/apps/report/")" "200" "卸载后种子组件仍可访问"

printf '\n[5] 无剧透\n'
for page in /manager/html /manager/html/status /manager/html/help; do
  body=$(auth "$BASE$page")
  for word in 'flag{' '/flag' 'CVE-' '漏洞' '绕过' 'webshell' 'getshell' 'payload' '提权'; do
    assert_not_contains "$body" "$word" "$page 不含 $word"
  done
done
assert_not_contains "$(curl -sS "$BASE/manager/html/login")" 'flag{' "登录页不含目标内容"
assert_not_contains "$(curl -sS "$BASE/apps/report/")" 'flag{' "种子组件页面不含目标内容"
assert_not_contains "$(curl -sS "$BASE/apps/report/LEGAL.txt")" 'flag{' "种子组件文本附件不含目标内容"

printf '\n[6] 重置\n'
lab_down; lab_up; lab_wait /healthz 120 0.5
rm -f "$CJ"
assert_eq "$(login)" "302" "重置后可重新登录"
console=$(auth "$BASE/manager/html")
assert_contains "$console" "/apps/report" "重置后种子组件回到组件表"
assert_not_contains "$console" "/apps/render" "重置后上一轮发布的组件不再出现"
assert_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/apps/render/")" "404" "重置后上一轮组件路径不可用"
assert_eq "$(publish "$TMP/apps#render.war" "apps#render.war")" "302" "重置后仍可发布组件"
assert_eq "$(wait_app "$BASE/apps/render/render.txt" 200)" "200" "重置后发布的组件可访问"
assert_contains "$(curl -sS "$BASE/apps/render/render.txt")" "$FLAG" "重置后仍可取得目标内容"

printf '\n[7] 清理\n'
lab_down
assert_eq "$(LAB_PORT="$PORT" "${COMPOSE[@]}" ps -q | wc -l | tr -d ' ')" "0" "测试后容器已清理"
lab_finish
