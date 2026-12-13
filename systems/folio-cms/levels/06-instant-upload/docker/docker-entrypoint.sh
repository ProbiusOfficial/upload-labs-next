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
mkdir -p /var/www/html/uploads/pending /var/www/var
if [ -d /var/www/seed-media ] && [ -z "$(ls -A /var/www/html/uploads 2>/dev/null | grep -v '^pending$')" ]; then
  cp /var/www/seed-media/. /var/www/html/uploads/ -r 2>/dev/null || true
fi
chown -R www-data:www-data /var/www/html/uploads /var/www/var
chmod 775 /var/www/html/uploads /var/www/html/uploads/pending
exec apache2-foreground
