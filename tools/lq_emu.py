"""两清 · 模拟器启动与体检（常驻工具，入库 / r431）。

  python tools/lq_emu.py start              # 用已验证的稳定参数启动，等 boot 完成
  python tools/lq_emu.py check              # 在线状态 + 存活时长 + 版本 + 前台 + FATAL
  python tools/lq_emu.py stop               # 正常关机（不 -wipe-data）

🔴 r431 实测结论（2026-11-12，emulator 37.2.13 / AVD tdashcam_phone / API 36）：
  ⚠️ **host bug 未根治**：所有配置最终都会 SIGSEGV(139)（host gfxstream →
     libGLESv2.dll 堆上执行 / 0xc0000005），只是**存活窗口差 5~7 倍**：
  ❌ 显式 `-gpu swiftshader` / `swangle` / `software` → 分别 4m26s / 5m41s / ~5min 就崩。
  ✅ **不带 -gpu 参数**（沿用 AVD config.ini 的 hw.gpu.enabled=no，guest SwiftShader）
     → 实测 30m22s 才崩；期间装包、冷启动、玻璃渲染、截图、logcat 全部正常，FATAL/ANR 0。
     ⇒ **够跑完一轮取证，但别当长稳设备**；⚠️ **窗口波动很大**：另一轮新实例只撑 1~2 分钟就掉线（疑似僵尸 qemu 占 AVD 锁），所以每次取证都要先 `check`。超时或掉线就清残留进程重新 start，别反复赌同一个实例。
  📌 空跑（不启两清）>7 分钟未崩 ⇒ 崩溃强度与 App 的 GL 命令流相关，但不是两清 bug：
     连「无 POC 的 326/327」也崩。真机玻璃验收仍优先（r426 已跑通全程）。
  ⚠️ 绝不传 -wipe-data；旧 APK 不删；连的是真 NAS，只允许只读扫描。
"""
import argparse
import os
import subprocess
import sys
import time

SDK = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') \
      or r'C:\Users\Xingcong\AppData\Local\Android\Sdk'
EMU = os.path.join(SDK, 'emulator', 'emulator.exe')
AVD = 'tdashcam_phone'
SERIAL = 'emulator-5554'
LOG = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   '.shots', 'lq_emu.log')

# 已验证稳定的启动参数。绝不要往这里加 -gpu。
START_ARGS = [EMU, '-avd', AVD, '-no-window', '-no-audio',
              '-no-snapshot-load', '-no-boot-anim']

# 已知会把 host gfxstream 推上崩溃路径的参数，start 会主动拒绝。
CRASH_FLAGS = {'-gpu', '-gpu swiftshader', '-gpu swangle', '-gpu software',
               '-gpu host', '-gpu auto', '-gpu lavapipe'}


def adb(*args, timeout=20):
    try:
        return subprocess.run(['adb', '-s', SERIAL] + list(args),
                              capture_output=True, timeout=timeout
                              ).stdout.decode('utf-8', 'ignore')
    except Exception as e:                                    # noqa: BLE001
        return f'__ERR__ {e}'


def online():
    out = subprocess.run(['adb', 'devices'], capture_output=True
                         ).stdout.decode('utf-8', 'ignore')
    return f'{SERIAL}\tdevice' in out


def cmd_start(wait=90):
    if online():
        print(f'{SERIAL} 已在线，无需重复启动（避免 AVD 占用冲突）')
        return 0
    os.makedirs(os.path.dirname(LOG), exist_ok=True)
    print('启动：' + ' '.join(START_ARGS[1:]))
    print('注意：未传 -gpu —— 这是 r431 实测唯一稳定的组合')
    with open(LOG, 'w', encoding='utf-8') as f:
        subprocess.Popen(START_ARGS, stdout=f, stderr=subprocess.STDOUT,
                         creationflags=getattr(subprocess, 'CREATE_NEW_PROCESS_GROUP', 0))
    for i in range(wait):
        if online():
            # 等 sys.boot_completed，adb online 不等于可装包
            boot = adb('shell', 'getprop', 'sys.boot_completed').strip()
            if boot == '1':
                print(f'✅ boot 完成（{i}s），{SERIAL} 可用')
                return 0
        time.sleep(1)
    print(f'⚠️ {wait}s 内未就绪，看日志 {LOG}')
    return 1


def cmd_check():
    print('设备在线 :', online())
    if not online():
        return 1
    print('boot     :', adb('shell', 'getprop', 'sys.boot_completed').strip())
    pkg = adb('shell', 'dumpsys', 'package', 'com.liangqing.photos')
    for line in pkg.splitlines():
        if 'versionCode=' in line and 'targetSdk=' in line:
            print('版本     :', line.strip())
            break
    act = adb('shell', 'dumpsys', 'activity', 'activities')
    for line in act.splitlines():
        if 'topResumedActivity' in line:
            print('前台     :', line.strip()[:150])
            break
    lg = adb('logcat', '-d', '-v', 'brief')
    fatal = [l for l in lg.splitlines()
             if any(k in l for k in ('FATAL EXCEPTION', 'Fatal signal',
                                     'SIGSEGV', 'ANR in '))]
    print(f'FATAL/ANR: {len(fatal)} 条' + ('' if not fatal else '  ⚠️ ' + fatal[0][:120]))
    if os.path.exists(LOG):
        with open(LOG, encoding='utf-8', errors='ignore') as f:
            lines = f.read().splitlines()
        boot = [l for l in lines if 'Boot completed' in l]
        print('本次启动 :', boot[-1] if boot else '(日志无 boot 记录)')
        bad = [l for l in lines if 'Segmentation fault' in l or '0xc0000005' in l]
        print('host 崩溃:', '无' if not bad else bad[-1][:120])
    return 0


def cmd_stop():
    adb('emu', 'kill')
    print('已发送 emu kill（不 -wipe-data）')
    return 0


# 防呆必须在 argparse 之前：argparse 不认识 -gpu 会直接报错，看不到真正的拒绝理由。
gpu_args = [x for x in sys.argv[1:] if x.startswith('-gpu') or x in CRASH_FLAGS]
if gpu_args:
    print('❌ 检测到 -gpu：r431 实测 swiftshader / swangle / software 三种取值'
          '均导致 host gfxstream SIGSEGV(139)，已拒绝启动。'
          '\n   稳定解法=不带 -gpu（沿用 AVD 的 hw.gpu.enabled=no）。'
          '\n   详见本文件顶部注释、docs/HANDOFF.md 与 docs/LIQUID-GLASS-UPSTREAM.md')
    sys.exit(2)

ap = argparse.ArgumentParser(description=__doc__,
                             formatter_class=argparse.RawDescriptionHelpFormatter)
sub = ap.add_subparsers(dest='cmd', required=True)
s = sub.add_parser('start'); s.add_argument('--wait', type=int, default=90)
sub.add_parser('check')
sub.add_parser('stop')
a = ap.parse_args()

if a.cmd == 'start':
    sys.exit(cmd_start(a.wait))
elif a.cmd == 'check':
    sys.exit(cmd_check())
else:
    sys.exit(cmd_stop())
