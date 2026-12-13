#!/usr/bin/env bash
# 逐关跑 solve.sh，端口从 8081 递增
set -uo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
port=8081
fails=0
ran=0
for d in systems/*/levels/*/; do
  if [ -f "$d/checks/solve.sh" ]; then
    solve="$d/checks/solve.sh"
  elif [ -f "$d/solve.sh" ]; then
    solve="$d/solve.sh"
  else
    continue
  fi
  ran=$((ran+1))
  printf '\n=== %s（端口 %d）\n' "$d" "$port"
  if ! LAB_PORT="$port" bash "$solve"; then
    printf '!!! 失败：%s\n' "$d"
    fails=$((fails+1))
  fi
  port=$((port+1))
done
printf '\n共 %d 关，失败 %d 关\n' "$ran" "$fails"
[ "$fails" -eq 0 ]
