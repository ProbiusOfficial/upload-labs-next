#!/usr/bin/env bash
# Rebuild local Ktesis workspace links; the open-source repository does not track challenges/.
set -euo pipefail
shopt -s nullglob

repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
links="$repo/challenges/jeopardy/upload-labs-next"
mkdir -p "$links"
count=0

for level in "$repo"/systems/*/levels/*/; do
    level=${level%/}
    system=$(basename "$(dirname "$(dirname "$level")")")
    name=$(basename "$level")
    id=${name%%-*}
    link="$links/${id,,}-${name#*-}"
    target="../../../systems/$system/levels/$name"

    if [[ -L "$link" ]]; then
        [[ $(readlink "$link") == "$target" ]] && continue
        rm -- "$link"
    elif [[ -e "$link" ]]; then
        printf 'Refusing to replace existing path: %s\n' "$link" >&2
        exit 1
    fi

    ln -s "$target" "$link"
    ((count += 1))
done

printf 'Rebuilt %d Ktesis challenge links.\n' "$count"
