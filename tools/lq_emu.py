"""两清 · 模拟器启动与体检（常驻工具，入库 / r431）。

  python tools/lq_emu.py start              # 用已验证的稳定参数启动，等 boot 完成
  python tools/lq_emu.py check              # 在线状态 + 存活时长 + 版本 + 前台 + FATAL
  python tools/lq_emu.py soak               # 浸泡测试：冷启动两清后每 10s 探活+截图，默认 120s
  python tools/lq_emu.py stop               # 正常关机（不 -wipe-data）

🟢 r435 突破（2026-11-12 14:0x）：**`-gpu host` 完全可用**！
  实测 boot 23s → 冷启动两清 → **撑满 90s，每 10s 截图全是 1MB+ 且 IEND 完整**，
  玻璃主题下首页/设置页浅深两套截图全部拿到、App FATAL/ANR = 0。
  ⇒ `-gpu host` 走宿主真核显（Intel Iris Xe），**绕开了出问题的 SwiftShader host 路径**。
  已证伪的取值（都会 20s~6min 崩）：`swiftshader` / `swangle` / `software` / `guest`，
  以及 `-skin 540x1200`、`-feature -GLDirectMem -GLAsyncSwap`、`-feature -Vulkan`。
  ⚠️ **宿主重启无效**（重启后仍 20s 掉线，ASLR 假设被否）。
  机制 = host `libGLESv2.dll` 函数指针被写坏、跳到堆地址执行（minidump 实锤），
  emulator C++ 层 use-after-free，guest 无辜；玻璃 7 层 + 22 分组密集 draw call 是触发器。
  完整分析见 `docs/EMULATOR-CRASH-2026-11-12.md`。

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

# 🟢 r435：`-gpu host` 是唯一实测稳定的组合（走真核显，绕开 SwiftShader host 路径）。
# 90s 浸泡 0 崩溃、浅深设置页截图全拿到；其余取值 20s~6min 必崩。
START_ARGS = [EMU, '-avd', AVD, '-no-window', '-no-audio',
              '-no-snapshot-load', '-no-boot-anim', '-gpu', 'host']

# 已知会把 host gfxstream 推上崩溃路径的取值，start 会主动拒绝。
CRASH_VALUES = {'swiftshader', 'swangle', 'software', 'guest', 'lavapipe', 'auto'}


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
    print('注意：-gpu host —— r435 实测唯一稳定组合（90s 浸泡 0 崩溃）')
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


def cmd_soak(seconds=120, apk=None, step=10):
    """浸泡测试：冷启动两清，每 step 秒探活 + 截图，判断崩在第几秒。

    用于验证「宿主重启后崩率是否回落」——重启前每次都在 15~30s 内掉线。
    """
    repo = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    shots = os.path.join(repo, '.shots')
    os.makedirs(shots, exist_ok=True)

    if not online():
        print('设备不在线，先 start'); return 1
    pkg = adb('shell', 'dumpsys', 'package', 'com.liangqing.photos')
    ver = next((l.strip() for l in pkg.splitlines() if 'versionCode=' in l), '(未安装)')
    print('装机 :', ver)

    adb('shell', 'am', 'force-stop', 'com.liangqing.photos')
    adb('shell', 'logcat', '-c')
    adb('shell', 'monkey', '-p', 'com.liangqing.photos',
        '-c', 'android.intent.category.LAUNCHER', '1')
    print(f'冷启动，每 {step}s 探活 + 截图，共 {seconds}s')

    last_ok = 0
    t = 0
    while t < seconds:
        time.sleep(step)
        t += step
        ok = online()
        data = adb('exec-out', 'screencap', '-p', timeout=25)
        n = len(data) if data else 0
        # 完整 PNG 才有 IEND；截到一半的是残帧
        intact = n > 30000 and b'IEND' in data[-16:]
        print(f'  t={t:3d}s  在线={str(ok):5s}  截图={n:7d}B  '
              f'{"完整" if intact else ("残帧" if n else "空")}')
        if intact:
            with open(os.path.join(shots, f'soak_{t}s.png'), 'wb') as f:
                f.write(data)
            last_ok = t
        if not ok:
            print(f'❌ 第 {t}s 掉线 —— host 崩溃仍在')
            break
    else:
        print(f'✅ 撑满 {seconds}s 未掉线（最后一张完整截图 {last_ok}s）')

    lg = adb('logcat', '-d', '-v', 'brief')
    fatal = [l for l in lg.splitlines()
             if any(k in l for k in ('FATAL EXCEPTION', 'Fatal signal', 'ANR in '))]
    print('App FATAL/ANR:', len(fatal), '条')
    return 0


def cmd_stop():
    adb('emu', 'kill')
    print('已发送 emu kill（不 -wipe-data）')
    return 0


# 防呆必须在 argparse 之前：argparse 不认识 -gpu 会直接报错，看不到真正的拒绝理由。
# r435：允许 `-gpu host`（唯一稳定值），拒绝其余已知会崩的取值。
argv = sys.argv[1:]
for i, tok in enumerate(argv):
    if tok == '-gpu' and i + 1 < len(argv):
        val = argv[i + 1]
        if val in CRASH_VALUES:
            print(f'❌ -gpu {val}：r435 实测会在 20s~6min 内触发 host gfxstream SIGSEGV。'
                  '\n   唯一稳定值是 `-gpu host`（走真核显，90s 浸泡 0 崩溃），'
                  'start 已默认带上，不需要手动传。'
                  '\n   详见 docs/EMULATOR-CRASH-2026-11-12.md')
            sys.exit(2)
        # 显式 `-gpu host` 等价于默认值：从 argv 剔除，否则 argparse 会报 unrecognized
        if val == 'host':
            del argv[i:i + 2]
            sys.argv = [sys.argv[0]] + argv
            break

ap = argparse.ArgumentParser(description=__doc__,
                             formatter_class=argparse.RawDescriptionHelpFormatter)
sub = ap.add_subparsers(dest='cmd', required=True)
s = sub.add_parser('start'); s.add_argument('--wait', type=int, default=90)
sub.add_parser('check')
sk = sub.add_parser('soak')
sk.add_argument('--seconds', type=int, default=120)
sk.add_argument('--step', type=int, default=10)
sub.add_parser('stop')
a = ap.parse_args()

if a.cmd == 'start':
    sys.exit(cmd_start(a.wait))
elif a.cmd == 'check':
    sys.exit(cmd_check())
elif a.cmd == 'soak':
    sys.exit(cmd_soak(a.seconds, step=a.step))
else:
    sys.exit(cmd_stop())
