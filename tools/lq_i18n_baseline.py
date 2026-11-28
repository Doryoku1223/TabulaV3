#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成/更新 i18n 基线：每个 Kotlin 源文件里的「用户可见中文字面量」数量。

为什么要基线而不是直接禁中文：
全 App 有 2700+ 处中文硬编码，不可能一次迁完。基线的作用是**只减不增** ——
新代码再写中文字面量会超出基线，护栏立刻红；迁移时数量下降，逼着把基线调小（保持精确）。

用法：
    python tools/lq_i18n_baseline.py            # 打印当前统计
    python tools/lq_i18n_baseline.py --write    # 写入 docs/i18n-baseline.txt + docs/i18n-baseline-a11y.txt
    python tools/lq_i18n_baseline.py --write --file 路径  # 只更新单个文件的行（两份基线都更新）

统计口径：字符串字面量里含 CJK 字符。**注释、KDoc、日志格式串也算**（日志不该进 strings.xml，
但统计它们能让基线更保守 —— 误报比漏报安全）。

## 三个数字（别再只看 literals）

`literals` 是「全仓还剩多少中文字面量」，不是「还要迁多少」。其中相当一部分**根本不该进
strings.xml**（contains/startsWith 判据、NAS 服务端路径、Log/error/require 开发者消息、
必须走 locale 格式器的日期模式串）。`docs/i18n-locked.txt` 按文件登记这些处数，本脚本扣掉后
才输出：

    files=56  literals=391
    locked=301  (D 判据/路径 209 + E 开发者消息 75 + F 日期格式 17)
    migratable=90   ← 这个才是真债

（r911 起点是 392 / 303 / 89；本轮把 `LqDateFormat` 的「yyyy年M月d日」换成
`ofLocalizedDate(MEDIUM)`，literals -1、F -2，剩下的「时间未知」转入 migratable ⇒ 90。）

## 第四个数字：a11y（`contentDescription`）

`literals` 只认 CJK，于是 `contentDescription` 有一整类写法完全隐形：

    contentDescription = "GitHub"        // 一个中文字都没有 ⇒ 上一条口径看不见
    contentDescription = stringResource(R.string.x)  // 正确写法

也就是说「a11y 文案必须进资源」这件事，只靠 CJK 计数守不住（英文硬编码永远 0 处）。
所以另起一条独立口径：**任何语种的 `contentDescription = "字面量"`**，按文件计数，
基线 `docs/i18n-baseline-a11y.txt`，同样「只减不增」——
新增文件只要写了一句硬编码 contentDescription 就红，必须改成 `stringResource(...)` 或 `null`。
品牌名这类两语同形的（`GitHub` / `TaTa`）显式留在基线里，属于已审过的例外。

不统计 `contentDescription = null`（装饰图，本就该 null）与 `contentDescription = variable`
（值从资源/状态来，源头另有基线管）。

**漂移检测**：某文件的实际处数 ≠ 登记处数就报警并退出 1。白名单过期时这两个数字必然
失真（可能把 303 里的某几条又算成债，也可能反过来把真债藏进 locked），所以宁可红。
"""
import argparse
import pathlib
import re
import sys

def strip_comments(src: str) -> str:
    """
    剥掉 // 与 /* */ 注释，但**保留字符串字面量**（字符串里的 `//` 不是注释）。

    为什么必须剥：注释里也常有引号，例如 `// 叠一条"每侧至少 16dp"` —— 不剥的话
    这句会被当成一个中文字面量计数，基线虚高（r876 实测：修前 2696，修后显著下降）。
    统计口径要"只数真正会进 UI 的字符串"。

    ------------------------------------------------------------------
    ## 已知限制（r8xx 复核，**有意不修**，别重复踩）

    这是一个「只有 in_str / in_block 两个布尔」的状态机，**不认**：
      ① 三引号原始字符串（源码里连续三个双引号）—— 会被读成 开→关→开，整段身体被当成字符串
      ② `${...}` 里的嵌套引号（`${if (g) "A" else "B"}` 的花括号表达式）
      ③ 字符字面量 `'\"'`（里面的双引号会被当成字符串开头）
      ④ 嵌套块注释 `/* /* */ */`

    **触发计数偏差的条件很苛刻**：必须是「奇数个引号跨行泄漏」——例如三引号身体里
    出现一个落单的 `"`，状态机在行尾停在 in_str，于是**后面紧跟的那段 // 注释被当成
    正文保留**，注释里带引号的中文就被数成一处字面量（实测假阳性 +1）。
    注意：`"x=${if (g) "A" else "B"}"` 这种常见写法**引号数是偶数，行尾自愈，计数不变**
    —— 上一轮把它当成 bug 是误判（口径混淆，不是解析错误）。

    **全仓实测（2026-11-27 时点 346 个 .kt，含 12 处三引号、13 行 `${...带引号`）：
    逐文件计数差异 0，忽略空白后 strip 输出逐字节相同，`literals` 391 = 391。当前零影响，故不修。**
    复现/比对脚本：`.shots/_repro_i18n_equiv.py`（跑一次应输出「归一化后仍不同的
    文件数 = 0 / 全部」）；最小用例 `.shots/_repro_i18n_minimal.py`。
    （`.shots/` 不入库，脚本可能不在，但名字留在这里以便重建。）

    **真要修的话：现在是最便宜的时刻** —— 换用正确的 Kotlin 字符串解析后基线**零行变化**
    （实测 391 = 391），`docs/i18n-baseline.txt` 不用动。但必须**同时**改
    `app/src/test/java/com/tabula/v3/ui/components/I18nBaselineTest.kt` 里那份逐行复刻的
    `stripComments`：两处口径必须逐字节一致，否则「脚本数 20、测试数 21」直接红。
    再往后一旦有文件漂移，修它就得和一次全量基线刷新混在一起 review。

    ⚠️ 反过来说：这份限制是「双份自洽」的 —— 脚本与测试用同一套错算法，所以即使哪天
    真的数错，CI 也不会红。它是**静默错**，不会制造误报，只会在 `migratable` 数字上失真。
    """
    out = []
    i = 0
    n = len(src)
    in_str = False
    in_block = False
    while i < n:
        c = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if in_block:
            if c == "*" and nxt == "/":
                in_block = False
                i += 2
                continue
            out.append("\n" if c == "\n" else " ")
            i += 1
            continue
        if in_str:
            out.append(c)
            if c == "\\":
                if i + 1 < n:
                    out.append(nxt)
                i += 2
                continue
            if c == '"':
                in_str = False
            i += 1
            continue
        if c == '"':
            in_str = True
            out.append(c)
            i += 1
            continue
        if c == "/" and nxt == "/":
            while i < n and src[i] != "\n":
                i += 1
            continue
        if c == "/" and nxt == "*":
            in_block = True
            i += 2
            continue
        out.append(c)
        i += 1
    return "".join(out)


CJK = re.compile(r'"([^"\\\n]*[\u4e00-\u9fff][^"\\\n]*)"')
ROOT = pathlib.Path("app/src/main/java")
BASELINE = pathlib.Path("docs/i18n-baseline.txt")
# a11y 口径：硬编码的 contentDescription 字面量（任何语种，空串不算）。
A11Y_LITERAL = re.compile(r'contentDescription\s*=\s*"([^"\\\n]+)"')
A11Y_BASELINE = pathlib.Path("docs/i18n-baseline-a11y.txt")
LOCKED = pathlib.Path("docs/i18n-locked.txt")
LOCK_LINE = re.compile(r"^(?P<path>[^:#\s][^:]*):(?P<n>\d+)\s*(?:#.*)?$")
LOCK_SECTION = re.compile(r"^#\s*@@\s*(?P<cls>[A-Za-z]+)\s*(?P<name>.*)$")


def scan() -> dict[str, int]:
    out: dict[str, int] = {}
    for p in sorted(ROOT.rglob("*.kt")):
        n = len(CJK.findall(strip_comments(p.read_text(encoding="utf-8", errors="ignore"))))
        if n:
            out[str(p.relative_to(ROOT)).replace("\\", "/")] = n
    return out


def scan_a11y() -> dict[str, int]:
    """按文件统计硬编码 contentDescription 字面量（口径见文件头「第四个数字」）。"""
    out: dict[str, int] = {}
    for p in sorted(ROOT.rglob("*.kt")):
        src = strip_comments(p.read_text(encoding="utf-8", errors="ignore"))
        n = sum(1 for m in A11Y_LITERAL.finditer(src) if m.group(1).strip())
        if n:
            out[str(p.relative_to(ROOT)).replace("\\", "/")] = n
    return out


def load_a11y() -> dict[str, int]:
    if not A11Y_BASELINE.is_file():
        return {}
    out: dict[str, int] = {}
    for line in A11Y_BASELINE.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        if len(parts) == 2 and parts[1].isdigit():
            out[parts[0]] = int(parts[1])
    return out


def report_a11y(cur: dict[str, int]) -> int:
    """打印 a11y 口径并与基线比对，返回问题条数。"""
    base = load_a11y()
    total = sum(cur.values())
    print(f"a11y={total}  (硬编码 contentDescription 字面量；基线 {sum(base.values())} 处 / {len(base)} 文件)")
    problems = []
    for path, count in sorted(cur.items()):
        allowed = base.get(path)
        if allowed is None:
            problems.append(f"  {path}: 新增 {count} 处硬编码 contentDescription（基线里没有这个文件）")
        elif count > allowed:
            problems.append(f"  {path}: {allowed} -> {count}（多了 {count - allowed}）")
        elif count < allowed:
            problems.append(f"  {path}: {allowed} -> {count}（少了 {allowed - count}，请 --write 调小基线）")
    for path in sorted(set(base) - set(cur)):
        problems.append(f"  {path}: 基线登记 {base[path]} 处，实际已归零（--write 删行）")
    if problems:
        print("[a11y] 与基线不一致（硬编码 contentDescription 只减不增，应改 stringResource/null）：")
        for line in problems:
            print(line)
    return len(problems)


def write_a11y(base: dict[str, int]) -> None:
    A11Y_BASELINE.parent.mkdir(parents=True, exist_ok=True)
    lines = ["# a11y 基线（r929 起）：每个文件里硬编码的 contentDescription 字面量，**只减不增**。",
             "# 口径：contentDescription = \"字面量\"，任何语种都算（contentDescription = null 不算）。",
             "# 生成：python tools/lq_i18n_baseline.py --write",
             "# 品牌名这类两语同形的例外才允许留在基线里；新代码请用 stringResource 或 null。",
             ""]
    for k in sorted(base):
        lines.append(f"{k} {base[k]}")
    A11Y_BASELINE.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"a11y baseline written: {len(base)} files")


def load_locked() -> tuple[dict[str, int], dict[str, tuple[str, int]]]:
    """
    读 docs/i18n-locked.txt，返回：
      per_file: 路径 -> 登记处数（同一文件若在多个分区出现会累加，便于整文件比对）
      classes:  分区名 -> (说明, 处数)
    """
    per_file: dict[str, int] = {}
    classes: dict[str, tuple[str, int]] = {}
    if not LOCKED.is_file():
        return per_file, classes
    cls: str | None = None
    for raw in LOCKED.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line:
            continue
        if line.startswith("#"):
            m = LOCK_SECTION.match(line)
            if m:
                cls = m.group("cls")
                classes.setdefault(cls, (m.group("name").strip(), 0))
            continue
        m = LOCK_LINE.match(line)
        if not m:
            print(f"[lock] 无法解析的行：{raw}", file=sys.stderr)
            continue
        path, n = m.group("path").strip(), int(m.group("n"))
        per_file[path] = per_file.get(path, 0) + n
        if cls is not None:
            name, total_n = classes[cls]
            classes[cls] = (name, total_n + n)
    return per_file, classes


def report_locked(cur: dict[str, int]) -> int:
    """打印 locked / migratable，返回漂移条数。"""
    locked, classes = load_locked()
    total = sum(cur.values())
    locked_total = sum(locked.values())

    print(f"files={len(cur)} literals={total}")
    if not locked:
        print("locked=0  (缺 docs/i18n-locked.txt —— migratable 会把判据/日志全算成债)")
    else:
        parts = [f"{c} {name} {n}" for c, (name, n) in sorted(classes.items())]
        print(f"locked={locked_total}  (" + " + ".join(parts) + ")")
    if locked_total > total:
        print(f"  !! 锁定 {locked_total} > 实际 {total}：白名单必然过期")
    print(f"migratable={total - locked_total}   ← 这个才是真债")

    # 漂移检测：整文件比对。少 => 登记了已经不存在的处数（迁走了 / 文件拆分）；
    # 多 => 锁定的文件里又写进了中文字面量（新判据？新日志？都该人工看一眼）。
    drifted = []
    for path, want in sorted(locked.items()):
        got = cur.get(path, 0)
        if got != want:
            drifted.append((path, want, got))
    zeroed = [path for path, _want, got in drifted if got == 0]
    if drifted:
        print(f"\n[drift] 白名单过期 {len(drifted)} 个文件（实际处数 ≠ 登记处数）：")
        for path, want, got in drifted:
            if got == 0:
                print(f"  {path}: 登记 {want} -> 实际 0（已迁走或文件已拆分/改名）")
            else:
                mark = "少了" if got < want else "多了"
                print(f"  {path}: 登记 {want} -> 实际 {got}（{mark} {abs(got - want)}）")
        print("  → 改 docs/i18n-locked.txt（或确认真债又长了），不要改基线来消警")
        print(f"  → migratable={total - locked_total} 在漂移修好前不可信"
              f"（其中 {len(zeroed)} 个文件已归零）")
    return len(drifted)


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
    drift = report_locked(cur)
    a11y = scan_a11y()
    a11y_drift = report_a11y(a11y)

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
        return 0 if not (new_files or grown or drift or a11y_drift) else 1

    base = load()
    a11y_base = load_a11y()
    if args.file:
        if args.file in cur:
            base[args.file] = cur[args.file]
        else:
            base.pop(args.file, None)
        if args.file in a11y:
            a11y_base[args.file] = a11y[args.file]
        else:
            a11y_base.pop(args.file, None)
    else:
        base = dict(cur)
        a11y_base = dict(a11y)
    write_a11y(a11y_base)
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
