#!/usr/bin/env python3
"""中英资源体检（只读，不改任何文件）。

默认扫工作区；`--src <app/src/main>` 可指向任意目录（例如 `git archive` 出来的 HEAD 快照），
用来在并行任务改到一半时体检**出货态**而不是在途态。

检查项：
 1. 键集合成对：values/ 与 values-en/ 同名文件键集相等
 2. 占位符一致：同一键中英两侧的格式符集合（含位置序号）相同；`<plurals>` 按各 item 取并集比较
 3. 英文漏翻：values-en 的值里出现 CJK
 4. 同值清单：中英完全相同的键（品牌/符号/数字属正常）
 5. 长度风险：键名像顶栏/按钮/标签/短标题，且英文超过中文 1.8 倍并 >16 字符
 6. 复数候选：英文含 %d 且带 s 结尾名词（lint PluralsCandidate 同源）
 7. 死键：`app/src/main` 全域（kt/java/xml/manifest）没有 `R.string.<name>` / `@string/<name>`

用法：
    python tools/lq_i18n_audit.py                       # 扫工作区
    python tools/lq_i18n_audit.py --src /tmp/head/src/main
    python tools/lq_i18n_audit.py --section len
"""
from __future__ import annotations

import argparse
import os
import re
import sys
import xml.etree.ElementTree as ET

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

PLACEHOLDER = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]")
CJK = re.compile(r"[\u4e00-\u9fff]")
# 只认「短控件」类键名；subtitle / detail / desc / note / message 是长文案，天然该更长。
SHORT_KEY = re.compile(
    r"_(action|btn|button|topbar|top_bar|tab|label|chip|badge|toolbar|title|short|name)$", re.I
)
LONG_KEY = re.compile(r"(subtitle|detail|desc|note|message|body|explain|tip)", re.I)


def read_values(path: str) -> dict[str, str]:
    """返回 name -> 占位符/文本的扁平表示；plurals 把各 item 拼在一起。"""
    tree = ET.parse(path)
    out: dict[str, str] = {}
    for node in tree.getroot():
        name = node.get("name")
        if not name:
            continue
        if node.tag == "string":
            out[name] = "".join(node.itertext())
        elif node.tag in ("plurals", "string-array"):
            out[name] = "|".join("".join(c.itertext()) for c in node)
    return out


def collect(src_main: str) -> tuple[dict[str, dict[str, str]], dict[str, dict[str, str]]]:
    res = os.path.join(src_main, "res")
    zh: dict[str, dict[str, str]] = {}
    en: dict[str, dict[str, str]] = {}
    for d, target in (("values", zh), ("values-en", en)):
        folder = os.path.join(res, d)
        if not os.path.isdir(folder):
            continue
        for fn in sorted(os.listdir(folder)):
            if fn.startswith("strings") and fn.endswith(".xml"):
                target[fn] = read_values(os.path.join(folder, fn))
    return zh, en


def blob(src_main: str) -> str:
    chunks = []
    for base, _dirs, files in os.walk(src_main):
        for fn in files:
            if fn.endswith((".kt", ".java", ".xml")):
                try:
                    chunks.append(open(os.path.join(base, fn), encoding="utf-8", errors="ignore").read())
                except OSError:
                    pass
    return "\n".join(chunks)


def ph_set(value: str) -> set[str]:
    return set(PLACEHOLDER.findall(value))


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", default=os.path.join(REPO, "app", "src", "main"))
    ap.add_argument("--section", default="all",
                    choices=["all", "parity", "placeholder", "cjk", "same", "len", "plural", "dead"])
    args = ap.parse_args()

    zh, en = collect(args.src)
    problems = 0

    only_zh = sorted(set(zh) - set(en))
    only_en = sorted(set(en) - set(zh))
    print(f"[parity] 中文资源文件 {len(zh)} 个 / 英文 {len(en)} 个")
    if only_zh:
        print("  只在中文侧:", ", ".join(only_zh))
    if only_en:
        print("  只在英文侧:", ", ".join(only_en))
    for fn in sorted(set(zh) & set(en)):
        a, b = set(zh[fn]), set(en[fn])
        if a != b:
            problems += 1
            print(f"  {fn}: 缺英文 {sorted(a - b)[:5]} / 多英文 {sorted(b - a)[:5]}")

    ph_bad = []
    for fn in sorted(set(zh) & set(en)):
        for k, zv in zh[fn].items():
            ev = en[fn].get(k)
            if ev is not None and ph_set(zv) != ph_set(ev):
                ph_bad.append((fn, k, sorted(ph_set(zv)), sorted(ph_set(ev))))
    print(f"[placeholder] 不一致 {len(ph_bad)} 条")
    for fn, k, a, b in ph_bad[:20]:
        print(f"  {fn} {k}: zh={a} en={b}")
    problems += len(ph_bad)

    cjk_bad = [(fn, k, v) for fn, m in en.items() for k, v in m.items() if CJK.search(v)]
    print(f"[cjk] 英文侧含中文 {len(cjk_bad)} 条")
    for fn, k, v in cjk_bad[:20]:
        print(f"  {fn} {k} = {v[:40]}")
    problems += len(cjk_bad)

    same = [(fn, k, v) for fn in sorted(set(zh) & set(en))
            for k, v in zh[fn].items() if en[fn].get(k) == v]
    print(f"[same] 中英完全相同的键 {len(same)} 条")
    for fn, k, v in same[:25]:
        print(f"  {fn} {k} = {v[:36]}")

    risky = []
    for fn in sorted(set(zh) & set(en)):
        for k, zv in zh[fn].items():
            ev = en[fn].get(k)
            if not ev or not SHORT_KEY.search(k) or LONG_KEY.search(k):
                continue
            zl = len(re.sub(r"[\s%]", "", zv))
            el = len(ev)
            if zl and el > max(16, zl * 1.8):
                risky.append((el - zl, fn, k, zv, ev))
    risky.sort(reverse=True)
    print(f"[len] 短控件键里英文明显更长的 {len(risky)} 条")
    for _, _fn, k, zv, ev in risky[:20]:
        print(f"  {k}: {zv} → {ev}")

    plur = [(fn, k, v) for fn, m in en.items() for k, v in m.items()
            if re.search(r"%\d*\$?d", v) and re.search(r"\b\w+s\b", v)]
    print(f"[plural] 英文 %d + 复数名词（<plurals> 候选）{len(plur)} 条")

    text = blob(args.src)
    dead = []
    for fn, m in zh.items():
        for k in m:
            # 词边界：`common_confirm` 会被 `deck_gallery_common_confirm` 的子串匹配骗过
            if re.search(rf"R\.string\.{re.escape(k)}(?![\w])", text):
                continue
            if re.search(rf"@string/{re.escape(k)}(?![\w])", text):
                continue
            dead.append((fn, k))
    print(f"[dead] 无引用键 {len(dead)} 条")
    for fn, k in dead[:20]:
        print(f"  {fn} {k}")

    print(f"\n硬问题：parity {len(only_zh) + len(only_en)} / placeholder {len(ph_bad)} / cjk {len(cjk_bad)}")
    return 0 if problems == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
