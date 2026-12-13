#!/usr/bin/env bash
# 构建全部关卡镜像（按系统）
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
for d in systems/*/levels/*/; do
  if [ -f "$d/docker/docker-compose.yaml" ]; then
    f="$d/docker/docker-compose.yaml"
  elif [ -f "$d/compose.yaml" ]; then
    f="$d/compose.yaml"
  else
    continue
  fi
  printf '== 构建 %s\n' "$f"
  docker compose -f "$f" build
done
