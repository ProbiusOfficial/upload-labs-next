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

mkdir -p /opt/anvil/seed /opt/anvil/quarantine "$CATALINA_HOME/webapps"
chmod -R a+rwX /opt/anvil

# 每次启动重置组件现场：删掉上一轮发布的组件，再放入种子组件
rm -rf "$CATALINA_HOME"/webapps/apps#* 2>/dev/null || true
for d in /opt/anvil/seed/*/; do
  [ -d "$d" ] || continue
  name=$(basename "$d")
  ( cd "$d" && find . -type f | sed 's|^\./||' | xargs jar cf "$CATALINA_HOME/webapps/apps#${name}.war" )
done
chmod a+r "$CATALINA_HOME"/webapps/*.war 2>/dev/null || true

exec "$@"
