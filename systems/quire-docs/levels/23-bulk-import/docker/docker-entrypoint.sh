#!/bin/sh
set -e

mkdir -p /data/uploads /data/import_tmp /data/seed

FLAG_FILE="${FLAG_FILE:-/flag}"
if [ -n "${PALA_FLAG:-${FLAG:-}}" ]; then
  printf '%s\n' "${PALA_FLAG:-${FLAG:-}}" > "$FLAG_FILE"
elif [ -n "${LAB_FLAG:-}" ]; then
  printf '%s\n' "$LAB_FLAG" > "$FLAG_FILE"
else
  echo "challenge flag is not injected; refusing to start" >&2
  exit 1
fi
chmod 644 "$FLAG_FILE"

python /app/app.py &
PID=$!

trap 'kill $PID' TERM INT
wait $PID
