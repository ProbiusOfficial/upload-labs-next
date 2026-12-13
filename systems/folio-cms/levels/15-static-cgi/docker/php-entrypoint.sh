#!/bin/sh
set -e

mkdir -p /srv/folio/static /var/www/html/var
chown -R www-data:www-data /srv/folio/static /var/www/html/var 2>/dev/null || true

exec docker-php-entrypoint php-fpm
