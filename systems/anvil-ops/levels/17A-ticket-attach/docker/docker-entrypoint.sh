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

# 附件库与预览缓存目录
mkdir -p /opt/anvil/attachments /usr/local/tomcat/anvil-preview
chmod -R a+rwX /opt/anvil /usr/local/tomcat/anvil-preview

exec "$@"
