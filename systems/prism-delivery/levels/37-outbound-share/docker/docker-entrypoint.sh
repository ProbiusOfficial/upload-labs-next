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

mkdir -p /data/prism/jobs
chown -R prism:prism /data/prism
chmod 755 /data/prism

exec runuser -u prism -- python3 /app/prism.py
