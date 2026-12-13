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

mkdir -p /var/www/html/sessions
mkdir -p /var/www/html/var/state /var/www/html/var/logs
chown -R www-data:www-data /var/www/html/sessions /var/www/html/var
chmod 700 /var/www/html/sessions

exec apache2-foreground
