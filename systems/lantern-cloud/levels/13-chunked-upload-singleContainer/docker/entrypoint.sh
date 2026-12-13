#!/bin/sh
set -eu

/usr/local/bin/lab-edge-entrypoint apache2-foreground &
node /app/server.js &
exec nginx -g 'daemon off;'
