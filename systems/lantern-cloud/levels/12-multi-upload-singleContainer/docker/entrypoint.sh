#!/bin/sh
set -eu

/usr/local/bin/lab-edge-entrypoint apache2-foreground &
node /app/server.js &
exec node /opt/gateway.js
