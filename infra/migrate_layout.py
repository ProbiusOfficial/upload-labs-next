#!/usr/bin/env python3
"""Move the remaining level directories into the Ktesis-facing layout."""
from __future__ import annotations

import json
import re
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LEVELS = ROOT / "systems"

CANON = [
    "关卡信息",
    "环境与启动",
    "业务链路",
    "相关源码",
    "根因",
    "复现步骤",
    "flag 获取",
    "修复建议",
    "与真实来源的差异声明",
    "检测与防御视角",
]


def move(src: Path, dst: Path) -> None:
    if dst.exists():
        raise SystemExit(f"target exists: {dst}")
    shutil.move(str(src), str(dst))


def rewrite_compose(path: Path, level: Path) -> None:
    text = path.read_text()
    name = level.name
    text = text.replace("context: ../..", "context: ../../..")
    text = text.replace(f"dockerfile: levels/{name}/", f"dockerfile: levels/{name}/docker/")
    text = text.replace("dockerfile: waf.Dockerfile", "dockerfile: levels/" + name + "/docker/Dockerfile.waf")
    for old, new in (("./nginx/", "../nginx/"),):
        text = text.replace(old, new)
    if re.search(r"^\s+build: \.$", text, re.M):
        text = text.replace("build: .", "build:\n      context: ../..\n      dockerfile: docker/Dockerfile", 1)
    if re.search(r"^\s+context: \.$", text, re.M):
        text = text.replace("context: .", "context: ../..", 1)
        text = text.replace("dockerfile: waf.Dockerfile", "dockerfile: docker/Dockerfile.waf")
    path.write_text(text)


def rewrite_dockerfile(path: Path, level: Path) -> None:
    text = path.read_text()
    name = level.name
    text = text.replace(f"levels/{name}/app/", f"levels/{name}/src/")
    text = text.replace(f"COPY app/", "COPY src/")
    text = text.replace(f"COPY wheels/", "COPY wheels/")
    text = text.replace(f"levels/{name}/docker-entrypoint.sh", f"levels/{name}/docker/docker-entrypoint.sh")
    text = re.sub(rf"levels/{name}/(?!src/|docker/)(\S+)", rf"levels/{name}/src/\1", text)
    path.write_text(text)


def rewrite_solve(path: Path) -> None:
    text = path.read_text()
    text = text.replace('$HERE/seed/', '$HERE/src/seed/')
    text = text.replace('$LEVEL_DIR/seed/', '$LEVEL_DIR/src/seed/')
    text = text.replace('"$HERE/compose.yaml"', '"$HERE/docker/docker-compose.yaml"')
    text = text.replace('$HERE/compose.yaml', '$HERE/docker/docker-compose.yaml')
    text = text.replace('"$LEVEL_DIR/compose.yaml"', '"$LEVEL_DIR/docker/docker-compose.yaml"')
    text = text.replace('$LEVEL_DIR/compose.yaml', '$LEVEL_DIR/docker/docker-compose.yaml')
    text = text.replace('source "$HERE/../../../..//infra/lib.sh"', 'source "$HERE/../../../../infra/lib.sh"')
    path.write_text(text)


def rewrite_references(path: Path, level: Path) -> None:
    text = path.read_text()
    name = level.name
    text = text.replace(f"levels/{name}/app/", f"levels/{name}/src/")
    text = text.replace(f"levels/{name}/seed/", f"levels/{name}/src/seed/")
    text = text.replace(f"levels/{name}/Dockerfile", f"levels/{name}/docker/Dockerfile")
    text = text.replace(f"levels/{name}/compose.yaml", f"levels/{name}/docker/docker-compose.yaml")
    text = text.replace(f"levels/{name}/solve.sh", f"levels/{name}/checks/solve.sh")
    path.write_text(text)


def normalize_headings(path: Path) -> None:
    lines = path.read_text().splitlines()
    out: list[str] = []
    for line in lines:
        if line.startswith("## "):
            body = line[3:].strip()
            if re.match(r"^\d+[ .]", body):
                body = re.sub(r"^\d+[ .]+", "", body).strip()
            if body in {"复现", "复现步骤（按独立验收标准执行）"}:
                body = "复现步骤"
            if body in {"测试", "验证与结果", "自动化覆盖", "排错记录"}:
                body = "验证与结果"
            if body.startswith("修复建议"):
                body = "修复建议"
            if body in {"与真实来源的差异", "来源"}:
                body = "与真实来源的差异声明"
            if body in {"检测视角", "检测/防御视角", "检测与防御视角"}:
                body = "检测与防御视角"
            if body in {"flag", "flag 获取", "正确记录与提交", "预期结果"}:
                body = "flag 获取"
            if body.startswith("根因"):
                body = "根因"
            if body == "业务与页面":
                body = "业务链路"
            if body == "材料来源与真实性":
                body = "相关源码"
            if body == "研究问题与推理链":
                body = "复现步骤"
            if body == "验收对照":
                body = "验证与结果"
            out.append(f"## {body}")
        else:
            out.append(line)
    # keep original section order but ensure all canonical sections exist at the end
    text = "\n".join(out).rstrip() + "\n"
    for heading in CANON:
        if f"## {heading}" not in text:
            text += f"\n## {heading}\n\n待补充。\n"
    path.write_text(text)


def migrate(level: Path) -> None:
    if (level / "docker").is_dir():
        return
    (level / "docker").mkdir()
    (level / "checks").mkdir()
    (level / "attachments").mkdir()
    if (level / "app").is_dir():
        move(level / "app", level / "src")
    if (level / "seed").is_dir():
        (level / "src" / "seed").parent.mkdir(exist_ok=True)
        move(level / "seed", level / "src" / "seed")
    for extra in ("materials", "refcheck", "gate", "wheels"):
        if (level / extra).is_dir():
            move(level / extra, level / "src" / extra)
    if (level / "policy").is_dir():
        move(level / "policy", level / "src" / "policy")
    for extra in ("nginx", "partner"):
        if (level / extra).is_dir():
            move(level / extra, level / "docker" / extra)
    for pattern in ("Dockerfile", "Dockerfile.*", "*.Dockerfile", "*.conf"):
        for f in sorted(level.glob(pattern)):
            if f.is_file() and f.name not in {"compose.yaml"}:
                move(f, level / "docker" / f.name)
    for f in sorted(level.glob("*entrypoint*.sh")) + sorted(level.glob("*.py")):
        if f.is_file():
            move(f, level / "docker" / f.name)
    if (level / "compose.yaml").exists():
        move(level / "compose.yaml", level / "docker" / "docker-compose.yaml")
    if (level / "solve.sh").exists():
        move(level / "solve.sh", level / "checks" / "solve.sh")

    for path in (level / "docker").glob("*"):
        if path.is_file() and path.suffix in {".yaml", ".yml"}:
            rewrite_compose(path, level)
        elif path.is_file() and (path.name.startswith("Dockerfile") or path.name.endswith(".Dockerfile")):
            rewrite_dockerfile(path, level)
    for path in (level / "checks").glob("*.sh"):
        rewrite_solve(path)
    for path in (level / "writeup.md", level / "statement.md"):
        rewrite_references(path, level)
    normalize_headings(level / "writeup.md")


def main() -> None:
    levels = sorted(LEVELS.glob("*/levels/*"))
    assert len(levels) == 39
    for level in levels:
        migrate(level)
        for directory in ("docker", "checks", "attachments", "src"):
            (level / directory).mkdir(exist_ok=True)
            (level / directory).chmod(0o755)
    for path in (ROOT / "systems").glob("*/levels/*/checks/solve.sh"):
        path.chmod(0o755)
    print(json.dumps({"migrated": len(levels)}, ensure_ascii=False))


if __name__ == "__main__":
    main()
