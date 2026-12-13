#!/bin/sh
set -eu
/usr/local/bin/folio-entrypoint &
exec python3 /opt/waf.py
