#!/bin/sh
set -e

if [ -n "${PALA_FLAG:-${FLAG:-}}" ]; then
  FLAG="${PALA_FLAG:-${FLAG:-}}"
elif [ -n "${LAB_FLAG:-}" ]; then
  FLAG="$LAB_FLAG"
else
  echo "challenge flag is not injected; refusing to start" >&2
  exit 1
fi
printf '%s\n' "$FLAG" > /flag
chmod 444 /flag
chown root:root /flag

mkdir -p /var/anvil/snapshots "$CATALINA_HOME/webapps/ROOT/WEB-INF/lib"
chmod -R a+rwX /var/anvil

# 每次启动重置现场：上一轮写入的快照与扩展包不带到新一轮（重启后自动刷新状态也应回到初始值）
rm -f /var/anvil/snapshots/*.jsp /var/anvil/snapshots/session.* 2>/dev/null || true
cp -f /opt/anvil/seed/snapshots/README.txt /var/anvil/snapshots/README.txt 2>/dev/null || true
rm -f "$CATALINA_HOME"/webapps/ROOT/WEB-INF/lib/ext-*.jar 2>/dev/null || true
chmod -R a+rX /var/anvil "$CATALINA_HOME/webapps/ROOT"

exec "$@"
