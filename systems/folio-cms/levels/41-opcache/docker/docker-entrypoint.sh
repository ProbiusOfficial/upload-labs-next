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

mkdir -p /var/www/html/private
cat > /var/www/html/private/admin.php <<PHP
<?php
\$secret = '$FLAG';
if ((\$_SESSION['role'] ?? '') !== 'admin') {
    http_response_code(403);
    echo '需要管理员权限';
    exit;
}
echo \$secret;
PHP
chmod 444 /var/www/html/private/admin.php
chown root:root /var/www/html/private/admin.php
touch -t 202401010000 /var/www/html/private/admin.php
chmod 555 /var/www/html/private

cat > /etc/apache2/conf-enabled/folio-private.conf <<'CONF'
<Directory /var/www/html/private>
    Require all denied
</Directory>
CONF

mkdir -p /var/www/html/cache
chown -R www-data:www-data /var/www/html/cache
chmod 775 /var/www/html/cache

chmod 555 /var/www/html

exec apache2-foreground
