#!/bin/sh
set -eu

printf '%s\n' '127.0.0.1 folio-19-partner folio-19-app' >> /etc/hosts
nginx
exec /usr/local/bin/folio-entrypoint
