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
mkdir -p /srv/private
printf '%s\n' "$FLAG" > /srv/private/flag
chmod 755 /srv/private
chmod 444 /srv/private/flag
chown root:root /srv/private/flag

exec /docker-entrypoint.sh "$@"
