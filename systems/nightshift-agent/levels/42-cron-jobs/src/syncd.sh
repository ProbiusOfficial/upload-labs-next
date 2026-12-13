#!/bin/sh
# 调度代理：把面板提交的任务配置安装到 /etc/cron.d（root 所有），并清理已删除的任务
SRC=/data/nightshift/tasks
DST=/etc/cron.d
mkdir -p "$SRC"
while :; do
  for f in "$SRC"/*.cron; do
    [ -e "$f" ] || continue
    base=$(basename "$f" .cron)
    target="$DST/nightshift-$base"
    if ! cmp -s "$f" "$target" 2>/dev/null; then
      cp "$f" "$target"
      chown root:root "$target"
      chmod 644 "$target"
    fi
  done
  for f in "$DST"/nightshift-*; do
    [ -e "$f" ] || continue
    base=$(basename "$f" | sed 's/^nightshift-//')
    if [ ! -e "$SRC/$base.cron" ]; then
      rm -f "$f"
    fi
  done
  sleep 2
done
