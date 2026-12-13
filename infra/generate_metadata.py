#!/usr/bin/env python3
"""Create Ktesis metadata and workspace links for every non-Windows level."""
from __future__ import annotations

import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
STACKS = {
    "folio-cms": ["PHP 8.3", "Apache 2.4"],
    "lantern-cloud": ["Node.js 22"],
    "anvil-ops": ["Java 17", "Tomcat 9"],
    "quire-docs": ["Python 3.12"],
    "ingot-repo": ["Rust"],
    "loom-files": ["Go"],
    "darkroom-studio": ["Ruby", "ImageMagick"],
    "prism-delivery": ["Python 3.12", "Ghostscript"],
    "nightshift-agent": ["Linux", "cron"],
    "arena": ["PHP 8.3", "Apache 2.4", "Python 3.12"],
}
MULTI = {"09", "11", "12", "13", "14", "15", "19", "37", "43"}


def scalar(value: object) -> str:
    if value is None:
        return "null"
    if isinstance(value, bool):
        return str(value).lower()
    if isinstance(value, int):
        return str(value)
    return json.dumps(value, ensure_ascii=False)


def yaml_obj(value: object, indent: int = 0) -> list[str]:
    out: list[str] = []
    for key, item in value.items():
        prefix = " " * indent + key + ":"
        if isinstance(item, dict):
            out.append(prefix)
            out.extend(yaml_obj(item, indent + 2))
        elif isinstance(item, list):
            out.append(prefix)
            out.extend(" " * (indent + 2) + "- " + scalar(x) for x in item)
        else:
            out.append(prefix + " " + scalar(item))
    return out


def title(level: Path) -> str:
    first = (level / "statement.md").read_text().splitlines()[0].lstrip("# ").strip()
    first = first.split("·", 1)[1].strip() if "·" in first else first
    first = re.sub(r"^\d{2}[A-Z]?\s+", "", first)
    return f"{level.name.split('-', 1)[0]} {first}"


def build_info(level: Path, system: str) -> tuple[str, str]:
    if system == "quire-docs":
        context = f"systems/quire-docs/levels/{level.name}"
        dockerfile = "docker/Dockerfile"
    else:
        context = f"systems/{system}"
        dockerfile = f"levels/{level.name}/docker/Dockerfile"
    return context, dockerfile


def main() -> None:
    levels = sorted(ROOT.glob("systems/*/levels/*"))
    assert len(levels) == 39
    workspace = ROOT / "challenges/jeopardy/upload-labs-next"
    workspace.mkdir(parents=True, exist_ok=True)
    for level in levels:
        system = level.parent.parent.name
        number = level.name.split("-", 1)[0]
        context, dockerfile = build_info(level, system)
        compose = (level / "docker/docker-compose.yaml").read_text()
        images = re.findall(r"(?m)^\s+image:\s*(\S+)", compose)
        image = images[0].strip('"') if images else f"upload-labs-next/{system}-{number.lower()}:1"
        ports = re.findall(r"127\.0\.0\.1:\$\{[^}]*:-(\d+)\}:\d+", compose)
        port = int(ports[0]) if ports else 80
        digest = hashlib.sha256((level / "statement.md").read_bytes()).hexdigest()
        meta = {
            "id": f"jeopardy/upload-labs-next/{level.name.lower()}",
            "title": title(level),
            "mode": "jeopardy",
            "category": "Web",
            "sourceType": "DynamicContainer",
            "specialMode": None,
            "tags": ["web/file-upload", "web"],
            "tagsPending": False,
            "score": None,
            "anchor": None,
            "difficulty": None,
            "gates": {key: None for key in ("needsCode", "needsDebugger", "chainDepth", "needsDomain", "antiAnalysis", "timeToSolve")},
            "stack": STACKS[system],
            "source": {"name": "upload-labs-next", "url": None, "license": None, "retrievedAt": None},
            "platform": {"bankId": None, "state": "local", "blockedReason": None},
            "assets": {"docker": True, "image": image, "attachments": 0, "bytes": 0, "writeup": True},
            "deploymentType": None,
            "deploymentPackageId": None,
            "layers": None,
            "targetScope": None,
            "runtime": {
                "port": port,
                "memoryMb": 512,
                "cpu": 1,
                "buildContext": context,
                "dockerfile": dockerfile,
                "flagInjection": "PALA_FLAG > FLAG > LAB_FLAG",
            },
            "provenance": {
                "archivedAt": "2026-12-08",
                "archivedBy": "upload-labs-next",
                "sourcePath": f"systems/{system}/levels/{level.name}",
                "sha256": digest,
            },
            "notes": (
                "原多服务关；singleContainer 变体见同级目录。"
                if number in MULTI else None
            ),
        }
        if number == "29":
            meta["notes"] = "按用户决定改为 check 验证攻击生效后输出 flag，平台仍走 flag 提交。"
        elif number == "36":
            meta["notes"] = "研究关；按用户决定以 check 验证后输出 flag 的方式上架。"
        (level / "meta.yaml").write_text("\n".join(yaml_obj(meta)) + "\n")
        (level / "meta.yaml").chmod(0o644)
        if number not in MULTI:
            (level / "docker/build.json").write_text(json.dumps({
                "context": context, "dockerfile": dockerfile, "image": image,
            }, ensure_ascii=False, indent=2) + "\n")
            (level / "docker/build.json").chmod(0o644)
        link = workspace / level.name.lower()
        if not link.exists() and not link.is_symlink():
            link.symlink_to(f"../../../systems/{system}/levels/{level.name}")
    print(f"generated {len(levels)} meta.yaml files and workspace links")


if __name__ == "__main__":
    main()
