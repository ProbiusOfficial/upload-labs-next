#!/usr/bin/env python3
"""Preserve each WriteUp's evidence while arranging it into ten sections."""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SECTIONS = (
    "关卡信息", "环境与启动", "业务链路", "相关源码", "根因",
    "复现步骤", "flag 获取与验证", "修复建议", "与真实来源的差异声明", "检测与防御视角",
)


def section_of(title: str) -> int:
    title = re.sub(r"^\d+[. ]+", "", title).strip()
    if title in {"关卡信息", "关卡性质与结论先行"}: return 1
    if title == "环境与启动": return 2
    if title.startswith("业务"): return 3
    if title in {"相关源码", "材料来源与真实性"}: return 4
    if title.startswith("根因") or title == "研究问题与推理链": return 5
    if title.startswith("复现") or title == "正确记录与提交": return 6
    if title.startswith("flag") or title in {"测试", "验证与结果", "自动化覆盖", "预期结果"}: return 7
    if title.startswith("修复"): return 8
    if title in {"来源", "与真实来源的差异", "与真实来源的差异声明"}: return 9
    if title.startswith("检测") or title in {"排错", "排错记录", "验收对照"}: return 10
    raise ValueError(f"unknown WriteUp section: {title}")


def normalize(path: Path) -> None:
    text = path.read_text()
    chunks = re.split(r"(?m)^## (.+)\n", text)
    if len(chunks) < 3:
        raise ValueError(f"missing WriteUp sections: {path}")
    groups: dict[int, list[tuple[str, str]]] = {index: [] for index in range(1, 11)}
    for title, content in zip(chunks[1::2], chunks[2::2]):
        body = content.strip()
        if body == "待补充。":
            continue
        groups[section_of(title)].append((re.sub(r"^\d+[. ]+", "", title).strip(), body))
    head = chunks[0].rstrip()
    output = [head]
    for index, title in enumerate(SECTIONS, 1):
        output.append(f"## {index}. {title}")
        items = groups[index]
        if not items:
            if index == 7:
                body = "当前材料未单列 flag 获取记录；运行时由平台注入，验证以关卡检查脚本为准。"
            elif index == 10:
                body = "核对上传记录、存储文件和访问日志，确认业务操作与文件状态一致。"
            elif index == 5 and path.parent.name.startswith("39-"):
                body = "本关研究版本间请求处理行为与测试覆盖的关系。证据链见第 6 节；静态源码差异不能代替运行时漏洞复现。"
            else:
                raise ValueError(f"missing section {index} in {path}")
            output.append(body)
            continue
        for offset, (original, body) in enumerate(items):
            if offset:
                output.append(f"### {original}")
            output.append(body)
    path.write_text("\n\n".join(output).rstrip() + "\n")


def main() -> None:
    files = sorted(ROOT.glob("systems/*/levels/*/writeup.md"))
    assert len(files) == 39
    for path in files:
        normalize(path)
    print(f"normalized {len(files)} WriteUps")


if __name__ == "__main__":
    main()
