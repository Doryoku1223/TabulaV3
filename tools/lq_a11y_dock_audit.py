#!/usr/bin/env python3
"""底部浮层 / 底栏的 a11y 塌陷风险普查（只读静态扫描，**不是护栏**）。

# task: a11y-audit

背景（task: a11y-720dp 真机实测）：edge-to-edge 窗口里无障碍根节点报的高度会比
`mAppBounds` 少整整一条状态栏（实测 `[0,116][1080,2229]` vs a11y 根 `[0,0][1080,2113]`），
于是**屏幕最下方 `状态栏高度` 那一条在无障碍树里是不可见的**：
节点的矩形整块落进这条带，uiautomator / TalkBack 就读到 `[0,0][0,0]`。
720dp 配置下状态栏约 77dp（116px / 1.5），所以「触点底边离屏底 < 77dp」的浮层都有风险。

这个脚本只回答一件事：**每个底部锚定的浮层，底边离屏底大概多少 dp、有没有算导航栏**。
它不模拟 Compose 的 inset 消费、不量真实高度、不认自定义 token —— 静态扫描必然误报漏报，
所以**别拿它当 CI 门禁**，只在「下次谁又加了一个贴底浮层」时用来拉清单。

用法：
    python tools/lq_a11y_dock_audit.py                  # 扫工作区
    python tools/lq_a11y_dock_audit.py --src <app/src/main>   # 扫 HEAD 快照
    python tools/lq_a11y_dock_audit.py --nav 24         # 假设导航栏 inset 24dp（默认）
    python tools/lq_a11y_dock_audit.py --min-risk 中     # 只看中风险及以上

判定口径（保守：宁可把导航栏当 0，把浮层判得更危险）：
    gap_min = 底部 padding + 0          （导航栏 inset 可能被上层 consume 掉 → 0）
    gap_max = 底部 padding + --nav      （导航栏 inset 正常时）
    risk    = gap_min <= 24 → 高 / <= 48 → 中 / <= 80 → 低 / 其余 安全
    in_band = gap_min <= 77             （720dp 配置下会进入被裁带）

注意「进带」≠「整块塌」：还要自身高度够高，才不会整块落在带内。脚本把 padding 报出来，
高度自己去代码里看（比顶部锚一点的位置也行）。
"""
from __future__ import annotations

import argparse
import os
import re
import sys
from dataclasses import dataclass

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# 720dp / 1080px（density 1.5）实测状态栏 116px ≈ 77dp；810dp 一档按 86dp 算。
STATUS_BAR_720 = 77
STATUS_BAR_810 = 86

ANCHOR = re.compile(r"\.\s*align\(\s*(?:androidx\.compose\.ui\.)?Alignment\.BottomCenter\s*\)")
NAV_PAD = re.compile(r"\.\s*navigationBarsPadding\(\s*\)")
# padding(bottom = 24.dp) / padding(vertical = 10.dp) / PaddingValues(bottom = 96.dp)
BOTTOM_DP = re.compile(r"\bbottom\s*=\s*([\d.]+)\s*\.\s*dp")
VERTICAL_DP = re.compile(r"\bvertical\s*=\s*([\d.]+)\s*\.\s*dp")
BOTTOM_TOKEN = re.compile(r"\bbottom\s*=\s*([A-Za-z_][\w.]*(?:\.[\w]+)*(?:\([^)]*\))?)")
PADDING_CALL = re.compile(r"\b(?:padding|PaddingValues)\s*\(")


@dataclass
class Hit:
    path: str
    line: int          # 锚点所在行（1 起）
    pad_line: int      # padding 所在行
    pad_dp: float | None   # None = 用了 token / 计算式，需人工看
    nav: bool
    kind: str          # "浮层(BottomCenter)" 或 "底栏(nav inset)"
    snippet: str
    note: str = ""

    @property
    def gap_min(self) -> float:
        return self.pad_dp if self.pad_dp is not None else -1.0

    @property
    def risk(self) -> str:
        if self.pad_dp is None:
            return "待确认"
        g = self.gap_min
        if g <= 24:
            return "高"
        if g <= 48:
            return "中"
        if g <= 80:
            return "低"
        return "安全"

    @property
    def in_band(self) -> str:
        if self.pad_dp is None:
            return "?"
        return "是" if self.gap_min <= STATUS_BAR_720 else "否"


RISK_ORDER = {"高": 0, "中": 1, "低": 2, "待确认": 3, "安全": 4}


def _padding_near(lines: list[str], start: int, end: int) -> tuple[int, float | None, str]:
    """在 [start, end) 行里找第一个 `padding(...)`，返回 (行号, dp 值, 备注)。"""
    for i in range(max(0, start), min(len(lines), end)):
        if not PADDING_CALL.search(lines[i]):
            continue
        # padding 可能跨行：把到右括号为止的若干行拼起来（最多 6 行）
        blob = "".join(lines[i:min(len(lines), i + 6)])
        m = BOTTOM_DP.search(blob)
        if m:
            return i + 1, float(m.group(1)), ""
        m = VERTICAL_DP.search(blob)
        if m:
            return i + 1, float(m.group(1)), "取自 vertical"
        if BOTTOM_TOKEN.search(blob):
            expr = BOTTOM_TOKEN.search(blob).group(1)
            return i + 1, None, f"bottom={expr}"
        return i + 1, None, "该链没有 padding(bottom=...)"
    return start + 1, None, "该链没有 padding(bottom=...)"


def scan_file(path: str) -> list[Hit]:
    with open(path, encoding="utf-8", errors="replace") as f:
        lines = f.readlines()
    text = "".join(lines)
    if "BottomCenter" not in text and "navigationBarsPadding" not in text:
        return []

    rel = os.path.relpath(path, REPO)
    hits: list[Hit] = []
    consumed_anchors: set[int] = set()

    # ---- 第一遍：align(Alignment.BottomCenter) 之后的那条 modifier 链 ----
    for i, line in enumerate(lines):
        m = ANCHOR.search(line)
        if not m:
            continue
        # 链最多看到锚点后 12 行；nav 也可能写在锚点之前 2 行内
        window_start = i - 2
        window_end = i + 13
        seg = "".join(lines[max(0, window_start):min(len(lines), window_end)])
        nav = bool(NAV_PAD.search(seg))
        # padding 只看锚点之后（前面的 padding 属于外层容器）
        pad_line, pad_dp, note = _padding_near(lines, i + 1, i + 13)
        # 壳子自带内边距的常见情况：调用点没有 padding，真正的位移在组件里。
        # 往回找「ActionBar(」/「ActionBar {」但遇到独占一行的 `}` 就停（那是上一个 composable 的结尾）。
        head_lines: list[str] = []
        for j in range(i - 1, max(-1, i - 26), -1):
            if lines[j].strip() == "}":
                break
            head_lines.append(lines[j])
        head = "".join(reversed(head_lines)) + "".join(lines[i:min(len(lines), i + 5)])
        if pad_dp is None and re.search(r"\b\w*ActionBar\b\s*[({]", head):
            pad_line, pad_dp = i + 1, 10.0
            note = "外壳自带 nav+10dp（BatchActionItem.kt:122）"
        hits.append(Hit(rel, i + 1, pad_line, pad_dp, nav, "浮层(BottomCenter)",
                        lines[i].strip(), note))
        consumed_anchors.add(i)

    # ---- 第二遍：没有 BottomCenter 的「屏内底栏」（BatchActionBar / 固定行）----
    for i, line in enumerate(lines):
        if not NAV_PAD.search(line):
            continue
        if any(abs(i - a) <= 6 for a in consumed_anchors):
            continue
        pad_line, pad_dp, note = _padding_near(lines, i + 1, i + 8)
        if pad_dp is None and note.startswith("该链没有"):
            continue
        hits.append(Hit(rel, i + 1, pad_line, pad_dp, True, "底栏(nav inset)",
                        lines[i].strip(), note + "；" if note else ""))
    return hits


def collect(src_main: str) -> list[Hit]:
    hits: list[Hit] = []
    for root, _dirs, files in os.walk(src_main):
        for fn in files:
            if fn.endswith(".kt"):
                hits.extend(scan_file(os.path.join(root, fn)))
    hits.sort(key=lambda h: (RISK_ORDER.get(h.risk, 9), h.pad_dp if h.pad_dp is not None else 999,
                             h.path, h.line))
    return hits


def main() -> int:
    ap = argparse.ArgumentParser(description="底部浮层 a11y 塌陷风险普查（只读）")
    ap.add_argument("--src", default=os.path.join(REPO, "app", "src", "main"),
                    help="扫描根目录（默认 app/src/main）")
    ap.add_argument("--nav", type=float, default=24.0, help="假设的导航栏 inset dp（默认 24）")
    ap.add_argument("--min-risk", default="低", choices=["高", "中", "低", "待确认", "安全"],
                    help="只显示该等级及以上")
    args = ap.parse_args()

    if not os.path.isdir(args.src):
        print(f"找不到目录：{args.src}", file=sys.stderr)
        return 2

    hits = collect(args.src)
    floor = RISK_ORDER[args.min_risk]
    shown = [h for h in hits if RISK_ORDER.get(h.risk, 9) <= floor]

    print(f"扫描 {os.path.relpath(args.src, REPO)}：命中 {len(hits)} 处，列出 {len(shown)} 处"
          f"（状态栏基线 {STATUS_BAR_720}dp @720dp / {STATUS_BAR_810}dp @810dp，导航栏假设 {args.nav:g}dp）")
    print()
    header = f"{'风险':<4} {'进带':<4} {'padding':>8} {'gap':>12} {'nav':<3} {'位置':<62} 说明"
    print(header)
    print("-" * len(header))
    for h in shown:
        pad = "token" if h.pad_dp is None else f"{h.pad_dp:g}dp"
        gap = "?" if h.pad_dp is None else f"{h.pad_dp:g}~{h.pad_dp + args.nav:g}dp"
        loc = f"{h.path}:{h.pad_line}"
        print(f"{h.risk:<4} {h.in_band:<4} {pad:>8} {gap:>12} {'是' if h.nav else '否':<3} "
              f"{loc:<62} {h.kind} {h.note}")

    print()
    print("提示：")
    print(" 1. 「进带=是」表示 720dp 下浮层底边会落进无障碍被裁带；是否整块塌还看自身高度。")
    print(" 2. padding 报的是**底边离屏底的最小值**（导航栏按 0 算）；实际还要加导航栏 inset，")
    print("    但 inset 可能被上层 statusBarsPadding/navigationBarsPadding 消费成 0，所以按最小算。")
    print(" 3. `token/计算式` 的几处（deckToggleBottomPadding 之类）要人工看当前实现。")
    print(" 4. 这不是护栏：静态扫描不认 Compose 窗口层级，ModalBottomSheet / Dialog 里的命中多半是误报。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
