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

mkdir -p /var/www/html/site /var/www/html/uploads /var/www/html/var/state /var/www/html/var/logs
chown -R www-data:www-data /var/www/html/site /var/www/html/uploads /var/www/html/var
chmod 775 /var/www/html/site /var/www/html/uploads

exec apache2-foreground
