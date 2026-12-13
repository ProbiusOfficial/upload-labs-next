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

POLICY="${LAB_POLICY:-open}"
cp "/opt/darkroom/policy/${POLICY}.xml" /etc/ImageMagick-6/policy.xml

mkdir -p /data/darkroom/photos /data/darkroom/templates /data/darkroom/previews
if [ ! -f /data/darkroom/photos/seed-dune.png ]; then
  ruby /app/seed_photos.rb
fi
chown -R darkroom:darkroom /data/darkroom
chmod 755 /data/darkroom

exec runuser -u darkroom -- ruby /app/darkroom.rb
