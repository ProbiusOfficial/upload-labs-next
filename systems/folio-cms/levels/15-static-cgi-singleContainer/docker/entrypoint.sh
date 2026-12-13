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

mkdir -p /srv/folio/cgi-bin /srv/folio/static /var/www/html/var /run/php
chown -R www-data:www-data /srv/folio/static /var/www/html/var
chmod 755 /srv/folio/cgi-bin /srv/folio/static

cat > /srv/folio/cgi-bin/env.cgi <<'CGI'
#!/bin/sh
printf 'Content-Type: text/plain\r\n\r\n'
echo 'Folio static node'
echo "server=$SERVER_SOFTWARE"
echo "document_root=$DOCUMENT_ROOT"
echo "remote_addr=$REMOTE_ADDR"
CGI
chmod 755 /srv/folio/cgi-bin/env.cgi

php-fpm -F &
exec /usr/local/bin/httpd-2.4.49 -DFOREGROUND
