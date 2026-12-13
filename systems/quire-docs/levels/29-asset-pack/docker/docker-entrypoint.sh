#!/bin/sh
set -e

mkdir -p /data/packs /extract

if [ -n "${PALA_FLAG:-${FLAG:-}}" ]; then
  printf '%s' "${PALA_FLAG:-${FLAG:-}}" > /flag
elif [ -n "${LAB_FLAG:-}" ]; then
  printf '%s' "$LAB_FLAG" > /flag
else
  echo "challenge flag is not injected; refusing to start" >&2
  exit 1
fi
chmod 444 /flag
chown root:root /flag

exec python /app/app.py
