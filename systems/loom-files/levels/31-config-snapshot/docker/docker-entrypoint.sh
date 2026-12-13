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
printf %s\n "$FLAG" > /flag
chmod 444 /flag
chown root:root /flag

mkdir -p /data/loom
if [ ! -f /data/loom/secret.txt ]; then
  head -c 32 /dev/urandom | od -An -tx1 | tr -d " \n" > /data/loom/secret.txt
fi
chmod 700 /data/loom
chmod 600 /data/loom/secret.txt
chown -R loom:loom /data/loom /home/loom
exec su-exec loom "$@"
