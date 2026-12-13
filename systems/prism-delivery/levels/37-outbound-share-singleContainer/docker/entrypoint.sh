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
printf '%s' "$FLAG" > /flag
chmod 444 /flag
chown root:root /flag

for site in print mail wiki lab; do
  mkdir -p "/data/prism/$site/jobs"
done
chown -R prism:prism /data/prism
chmod 755 /data/prism

# 四站点同镜像四进程，各自独立数据目录；网关统一入口并剥掉路径前缀
runuser -u prism -- env HOST_TYPE=print PRISM_PORT=8081 PRISM_DATA=/data/prism/print \
  BASE_PATH=/print GS_MODE=legacy python3 /app/prism.py &
runuser -u prism -- env HOST_TYPE=mail PRISM_PORT=8082 PRISM_DATA=/data/prism/mail \
  BASE_PATH=/mail GS_MODE=legacy python3 /app/prism.py &
runuser -u prism -- env HOST_TYPE=wiki PRISM_PORT=8083 PRISM_DATA=/data/prism/wiki \
  BASE_PATH=/wiki GS_MODE=legacy python3 /app/prism.py &
runuser -u prism -- env HOST_TYPE=gradio PRISM_PORT=8084 PRISM_DATA=/data/prism/lab \
  BASE_PATH=/lab GS_MODE=legacy python3 /app/prism.py &

runuser -u prism -- python3 /app/gateway.py &
GW=$!
trap 'kill 0' TERM INT
wait "$GW"
