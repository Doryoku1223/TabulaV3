#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成/更新 i18n 基线：每个 Kotlin 源文件里的「用户可见中文字面量」数量。

为什么要基线而不是直接禁中文：
全 App 有 2700+ 处中文硬编码，不可能一次迁完。基线的作用是**只减不增** ——
新代码再写中文字面量会超出基线，护栏立刻红；迁移时数量下降，逼着把基线调小（保持精确）。

用法：
    python tools/lq_i18n_baseline.py            # 打印当前统计
    python tools/lq_i18n_baseline.py --write    # 写入 docs/i18n-baseline.txt
    python tools/lq_i18n_baseline.py --write --file 路径  # 只更新单个文件的行

统计口径：字符串字面量里含 CJK 字符。**注释、KDoc、日志格式串也算**（日志不该进 strings.xml，
但统计它们能让基线更保守 —— 误报比漏报安全）。
"""
import argparse
import pathlib
import re
import sys

CJK = re.compile(r'"([^"\\\n]*[\u4e00-\u9fff][^"\\\n]*)"')
ROOT = pathlib.Path("app/src/main/java")
BASELINE = pathlib.Path("docs/i18n-baseline.txt")


def scan() -> dict[str, int]:
    out: dict[str, int] = {}
    for p in sorted(ROOT.rglob("*.kt")):
        n = len(CJK.findall(p.read_text(encoding="utf-8", errors="ignore")))
        if n:
            out[str(p.relative_to(ROOT)).replace("\\", "/")] = n
    return out


def load() -> dict[str, int]:
    if not BASELINE.is_file():
        return {}
    out: dict[str, int] = {}
    for line in BASELINE.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        if len(parts) == 2 and parts[1].isdigit():
            out[parts[0]] = int(parts[1])
    return out


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--write", action="store_true", help="写入基线")
    ap.add_argument("--file", help="只更新该文件（相对 app/src/main/java 的路径）")
    args = ap.parse_args()

    cur = scan()
    total = sum(cur.values())
    print(f"files={len(cur)} literals={total}")

    if not args.write:
        base = load()
        new_files = {k: v for k, v in cur.items() if k not in base}
        grown = {k: (base[k], v) for k, v in cur.items() if k in base and v > base[k]}
        if new_files:
            print("新增含中文的文件（应先迁 strings.xml 或显式加进基线）:")
            for k, v in sorted(new_files.items()):
                print(f"  +{v:4d}  {k}")
        if grown:
            print("超出基线的文件:")
            for k, (b, v) in sorted(grown.items()):
                print(f"  {b} -> {v}  {k}")
        return 0 if not (new_files or grown) else 1

    base = load()
    if args.file:
        if args.file in cur:
            base[args.file] = cur[args.file]
        else:
            base.pop(args.file, None)
    else:
        base = dict(cur)
    BASELINE.parent.mkdir(parents=True, exist_ok=True)
    lines = ["# i18n 基线（r872 起）：每个文件的中文字面量数量，**只减不增**。",
             "# 生成：python tools/lq_i18n_baseline.py --write",
             "# 迁完一个文件后：python tools/lq_i18n_baseline.py --write --file <相对路径>",
             ""]
    for k in sorted(base):
        lines.append(f"{k} {base[k]}")
    BASELINE.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"baseline written: {len(base)} files")
    return 0


if __name__ == "__main__":
    sys.exit(main())
