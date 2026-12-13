#!/usr/bin/env python3
"""Folio CMS 目录同步 worker：解包站点同步包。"""
import json
import os
import sys
import tarfile


def fail(code: str) -> None:
    print(json.dumps({"ok": False, "error": code}))
    sys.exit(1)


def main() -> None:
    if len(sys.argv) != 3:
        fail("args")
    src, dest = sys.argv[1], sys.argv[2]
    try:
        tf = tarfile.open(src, "r:")
    except Exception:
        fail("open")
    members = tf.getmembers()
    if len(members) > 300:
        fail("count")
    total = 0
    for m in members:
        name = m.name
        if name.startswith("/") or ".." in name.split("/"):
            fail("path")
        total += m.size
        if total > 30 * 1024 * 1024:
            fail("size")
    os.makedirs(dest, exist_ok=True)
    try:
        tf.extractall(dest, filter="fully_trusted")
    except Exception:
        fail("extract")
    print(json.dumps({"ok": True, "entries": len(members)}))


if __name__ == "__main__":
    main()
