#!/usr/bin/env python3
"""
把仓库根目录**最新**的 APK 装到当前连接的设备上，并回读装机版本。

用法：
    python tools/lq_install.py                 # 装最新包（多设备时报错，要求 --serial）
    python tools/lq_install.py --serial XXX    # 指定设备（adb devices 里那串）
    python tools/lq_install.py --apk 某.apk    # 指定包

为什么有它：每轮出货后都要手打「adb push → pm install -r -t → dumpsys 回读版本」三连，
无线调试下 adb server 还会在两条命令之间被回收。这个脚本一次做完，并且**装完一定回读版本**——
r946–r948 连续三版都停在"包做好了但没装上"，用户复测仍基于旧包，白跑三轮。
"""

import argparse
import glob
import os
import re
import subprocess
import sys
import time

PKG = "com.liangqing.photos"
REMOTE = "/data/local/tmp/lq_install.apk"


def adb(*args, serial=None, timeout=180):
    cmd = ["adb"] + (["-s", serial] if serial else []) + list(args)
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, encoding="utf-8", errors="replace")


def ensure_server():
    subprocess.run(["adb", "start-server"], capture_output=True, text=True, timeout=60)


def devices():
    out = adb("devices").stdout.splitlines()
    found = []
    for line in out[1:]:
        line = line.strip()
        if not line or "\t" not in line:
            continue
        name, state = line.split("\t", 1)
        if state.strip() == "device":
            found.append(name)
    return found


def newest_apk(root):
    apks = [p for p in glob.glob(os.path.join(root, "*.apk")) if os.path.isfile(p)]
    if not apks:
        sys.exit("仓库根目录没有 .apk，先用 python tools/lq_ship.py --name ... 出货")
    return max(apks, key=os.path.getmtime)


def installed_version(serial):
    r = adb("shell", "dumpsys", "package", PKG, serial=serial)
    m = re.search(r"versionName=(\S+)", r.stdout)
    code = re.search(r"versionCode=(\d+)", r.stdout)
    if not m:
        return None
    return f"{code.group(1) if code else '?'} / {m.group(1)}"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apk", help="要装的包（默认仓库根目录最新的那个）")
    ap.add_argument("--serial", help="设备串（adb devices 里的那一列）")
    ap.add_argument("--root", default=os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    args = ap.parse_args()

    ensure_server()
    devs = devices()
    if not devs:
        print("没有在线设备。检查顺序：", file=sys.stderr)
        print("  1) 点亮并解锁 S10e（PIN 1234）—— 三星熄屏常把无线调试断掉", file=sys.stderr)
        print("  2) 设置 → 开发者选项 → 无线调试，停在显示「IP 地址和端口」的那页", file=sys.stderr)
        print("  3) 手机与电脑同一 Wi-Fi；然后 adb connect <ip:port>（端口会变，用 adb mdns services 现取）", file=sys.stderr)
        return 2
    serial = args.serial or (devs[0] if len(devs) == 1 else None)
    if serial is None:
        print(f"有 {len(devs)} 台设备，请用 --serial 指定：{devs}", file=sys.stderr)
        return 2

    apk = args.apk or newest_apk(args.root)
    apk = apk if os.path.isabs(apk) else os.path.join(args.root, apk)
    size = os.path.getsize(apk)
    print(f"装 {os.path.basename(apk)}（{size:,} B） → {serial}")

    push = adb("push", apk, REMOTE, serial=serial, timeout=600)
    if push.returncode != 0:
        print(push.stderr or push.stdout, file=sys.stderr)
        return 1
    inst = adb("shell", "pm", "install", "-r", "-t", REMOTE, serial=serial, timeout=600)
    out = (inst.stdout or "") + (inst.stderr or "")
    if "Success" not in out:
        print(out.strip(), file=sys.stderr)
        return 1
    adb("shell", "rm", "-f", REMOTE, serial=serial)

    # 装完必须回读：确认设备上真的是这一版，而不是"以为装上了"
    time.sleep(1)
    got = installed_version(serial)
    print(f"已装版本：{got or '读不到（dumpsys 失败）'}")
    if not got:
        return 1
    m = re.search(r"versionCode=(\d+)", adb("shell", "dumpsys", "package", PKG, serial=serial).stdout)
    return 0


if __name__ == "__main__":
    sys.exit(main())
