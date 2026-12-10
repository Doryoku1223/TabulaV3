#!/usr/bin/env python
"""r953：视觉字面量基线 —— 「只许降，不许升」。

背景：2026-12-10 那轮 UI 重构铺了 19 个文件才被否（`docs/HANDOFF.md` `## r952`）。
根因之一是页面里散着大量视觉字面量（`Color(0x…)` / `RoundedCornerShape(数字)`），
token 改了它们也不动 ⇒ 换肤永远"漏"。

这个脚本数出每个文件的字面量个数，写进 `docs/visual-literal-baseline.txt`。
`VisualLiteralBaselineTest` 要求**当前 ≤ 基线**：

- 新增 `Color(0x…)` 会立刻红 ⇒ 逼你用 `LqTheme.color.xxx` / `LqColor.xxx(dark)`；
- 清掉一处就该收紧基线（否则额度会被慢慢吃掉）。

用法：
    python tools/lq_visual_baseline.py            # 预览（不改文件）
    python tools/lq_visual_baseline.py --write    # 收紧到当前值
"""

import io
import os
import re
import sys

ROOT = "app/src/main/java"
BASELINE = "docs/visual-literal-baseline.txt"

# 只统计「页面/构件」层。两类是 token 的家，允许写字面量：
#   - ui/theme/：颜色 / 圆角 / 字号的定义处
#   - components/GlassShape.kt：玻璃形状令牌（r793），IconButton 的 12dp 就是它的定义
SKIP_DIR_PARTS = ("/ui/theme/",)
SKIP_FILES = ("components/GlassShape.kt",)

PATTERNS = (
    ("color", re.compile(r"Color\(0x[0-9A-Fa-f]{6,8}\)")),
    ("radius", re.compile(r"RoundedCornerShape\(\s*[0-9.]+\s*\.dp")),
)


def scan():
    counts = {}
    for dirpath, _, files in os.walk(ROOT):
        norm = dirpath.replace(os.sep, "/") + "/"
        if any(part in norm for part in SKIP_DIR_PARTS):
            continue
        for name in files:
            if not name.endswith(".kt"):
                continue
            path = os.path.join(dirpath, name)
            rel = path.replace(os.sep, "/")
            if any(skip in rel for skip in SKIP_FILES):
                continue
            text = io.open(path, encoding="utf-8", errors="replace").read()
            total = sum(len(p.findall(text)) for _, p in PATTERNS)
            if total:
                counts[rel] = total
    return counts


def load():
    if not os.path.exists(BASELINE):
        return {}
    out = {}
    for line in io.open(BASELINE, encoding="utf-8"):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) == 2:
            out[parts[0]] = int(parts[1])
    return out


def main():
    write = "--write" in sys.argv
    current = scan()
    total = sum(current.values())
    print(f"扫描到 {len(current)} 个文件，视觉字面量合计 {total} 处")

    if not write:
        base = load()
        if base:
            grew = {k: (base.get(k, 0), v) for k, v in current.items() if v > base.get(k, 0)}
            shrunk = sum(max(0, base.get(k, 0) - v) for k, v in current.items())
            print(f"基线 {sum(base.values())} 处；可收紧 {shrunk} 处")
            if grew:
                print("⚠️ 有文件比基线多（会红）：")
                for k, (b, v) in sorted(grew.items())[:20]:
                    print(f"  {k}: {b} -> {v}")
            else:
                print("✅ 没有任何文件超过基线")
        return

    lines = [
        "# r953：视觉字面量基线（只许降不许升，护栏是 VisualLiteralBaselineTest）",
        "# 格式：相对路径<TAB>个数；改小之后跑本脚本 --write 收紧，不要手改。",
        f"# 合计 {total} 处 / {len(current)} 个文件",
    ]
    for rel in sorted(current):
        lines.append(f"{rel}\t{current[rel]}")
    io.open(BASELINE, "w", encoding="utf-8", newline="\n").write("\n".join(lines) + "\n")
    print(f"已写入 {BASELINE}（{total} 处）")


if __name__ == "__main__":
    main()
