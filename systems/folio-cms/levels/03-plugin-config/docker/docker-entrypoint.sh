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
mkdir -p /var/www/html/plugins/seo-toolkit/assets
if [ -z "$(ls -A /var/www/html/plugins/seo-toolkit/assets 2>/dev/null)" ]; then
  cat > /var/www/html/plugins/seo-toolkit/assets/settings.json <<'JSON'
{"title":"SEO Toolkit","sitemap":true,"robots":"index,follow"}
JSON
fi
chown -R www-data:www-data /var/www/html/plugins
chmod -R 775 /var/www/html/plugins
exec apache2-foreground
