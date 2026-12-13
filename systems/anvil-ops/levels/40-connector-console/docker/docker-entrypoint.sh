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

# 每次启动重置连接器现场：上一轮的连接器目录不带到新一轮（过滤器驻留也随重启消失）
rm -rf "$CATALINA_HOME"/webapps/connectors#* 2>/dev/null || true
chmod -R a+rX "$CATALINA_HOME/webapps"

exec "$@"
