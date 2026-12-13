#!/usr/bin/env bash
set -euo pipefail
port="${LAB_PORT:-8081}"
curl --fail --silent --show-error --max-time 5 "http://127.0.0.1:${port}/healthz.php" >/dev/null
curl --fail --silent --show-error --max-time 5 "http://127.0.0.1:${port}/" >/dev/null
