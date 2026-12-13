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

mkdir -p /data/ingot
chown -R ingot:ingot /data/ingot
chmod 755 /data/ingot

exec runuser -u ingot -- "$@"
