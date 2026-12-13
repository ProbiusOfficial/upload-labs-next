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
printf '%s' "$FLAG" > /flag
chmod 444 /flag
chown root:root /flag

mkdir -p /data/nightshift/tasks /data/nightshift/reports
chown -R nightshift:nightshift /data/nightshift
chmod 755 /data/nightshift

# 调度守护（cronie）与调度代理（root）
cron
sh /app/syncd.sh &

exec runuser -u nightshift -- python3 /app/panel.py
