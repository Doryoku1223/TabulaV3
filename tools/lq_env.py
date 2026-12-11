"""两清 · 环境与验收辅助（常驻工具，入库）。

  python tools/lq_env.py mdns
  python tools/lq_env.py check                 # 只有一台在线时自动选它（不再默认 emulator-5554）
  python tools/lq_env.py check --device <ip:port>
  python tools/lq_env.py theme DARK [--device <ip:port>]

⚠️ 2026-12 起 `emulator-5554` 的 AVD 归另一个项目，**别再用它当默认值**；
   没传 --device 时按 `adb devices` 自动选唯一在线设备，多台/零台则报错要求显式指定。

`check` 一次读完：型号 / 包内版本 / 前台 Activity / 主题偏好 / FATAL / ANR / 屏幕状态。
`theme` 改 shared_prefs/tabula_prefs.xml 的 theme_mode 并重启 App；
**只碰 tabula_prefs，绝不 cat liangqing-nas.xml**；sed 表达式不含尖括号（多层 shell 会当重定向）。
"""
import argparse
import re
import subprocess
import tempfile
import os

ap = argparse.ArgumentParser()
sub = ap.add_subparsers(dest='cmd', required=True)
sub.add_parser('mdns')
u = sub.add_parser('ui', help='列出当前屏可点文字 / content-desc + bounds')
u.add_argument('--device', default=None)
u.add_argument('--key', default='4', help='先按几次返回键（0=不按）')
c = sub.add_parser('check'); c.add_argument('--device', default=None)
t = sub.add_parser('theme'); t.add_argument('mode', choices=['LIGHT', 'DARK'])
t.add_argument('--device', default=None)
a = ap.parse_args()


def adb(*args, serial=None):
    cmd = ['adb']
    if serial:
        cmd += ['-s', serial]
    return subprocess.run(cmd + list(args), capture_output=True).stdout.decode('utf-8', 'ignore')


def resolve_serial(serial):
    """没传 --device 时自动选唯一在线设备（2026-12 起默认值不再指向 emulator-5554）。"""
    if serial:
        return serial
    lines = adb('devices').splitlines()[1:]
    devs = [l.split()[0] for l in lines if l.strip().endswith('device')]
    if len(devs) == 1:
        return devs[0]
    raise SystemExit('设备数 != 1（当前：%s）⇒ 请显式 --device <serial>；'
                     '无线调试端口用 `python tools/lq_env.py mdns` 现取' % (devs or '无'))


if a.cmd == 'mdns':
    print(adb('devices', '-l'))
    print(adb('mdns', 'services'))
elif a.cmd == 'ui':
    d = resolve_serial(a.device)
    for _ in range(int(a.key)):
        adb('shell', 'input', 'keyevent', '4', serial=d)
    adb('shell', 'uiautomator', 'dump', '/sdcard/u.xml', serial=d)
    xml = adb('exec-out', 'cat', '/sdcard/u.xml', serial=d)
    seen = set()
    for m in re.finditer(r'<node[^>]*>', xml):
        t = m.group(0)
        tx = re.search(r'text="([^"]*)"', t)
        cd = re.search(r'content-desc="([^"]*)"', t)
        b = re.search(r'bounds="([^"]*)"', t)
        label = (tx.group(1) if tx and tx.group(1) else '') or \
                (cd.group(1) if cd and cd.group(1) else '')
        if not label or label in seen or not b:
            continue
        seen.add(label)
        print('%-42s %s' % (label[:40], b.group(1)))
elif a.cmd == 'theme':
    d = resolve_serial(a.device)
    from_mode = 'LIGHT' if a.mode == 'DARK' else 'DARK'
    adb('shell', 'am', 'force-stop', 'com.liangqing.photos', serial=d)
    expr = "run-as com.liangqing.photos sed -i 's/%s/%s/' shared_prefs/tabula_prefs.xml" % (from_mode, a.mode)
    adb('shell', expr, serial=d)
    out = adb('shell', 'run-as', 'com.liangqing.photos', 'cat',
              'shared_prefs/tabula_prefs.xml', serial=d)
    print([l.strip() for l in out.splitlines() if 'theme_mode' in l])
    adb('shell', 'monkey', '-p', 'com.liangqing.photos',
        '-c', 'android.intent.category.LAUNCHER', '1', serial=d)
    print('已切 %s 并重启（等 12s 再截图）' % a.mode)
else:
    d = resolve_serial(a.device)
    print('model   :', adb('shell', 'getprop', 'ro.product.model', serial=d).strip())
    print('android :', adb('shell', 'getprop', 'ro.build.version.release', serial=d).strip())
    pkg = adb('shell', 'dumpsys', 'package', 'com.liangqing.photos', serial=d)
    print('version :', ' / '.join(l.strip() for l in pkg.splitlines()
                                  if 'versionCode=' in l or 'versionName=' in l)[:180])
    act = adb('shell', 'dumpsys', 'activity', 'activities', serial=d)
    print('top     :', next((l.strip() for l in act.splitlines()
                            if 'topResumedActivity' in l), '(无)'))
    theme = adb('shell', 'run-as', 'com.liangqing.photos', 'cat',
                'shared_prefs/tabula_prefs.xml', serial=d)
    print('theme   :', next((l.strip() for l in theme.splitlines()
                            if 'theme_mode' in l), '(不可读)'))
    log = adb('logcat', '-d', '-t', '3000', serial=d)
    print('FATAL   :', log.count('FATAL EXCEPTION'))
    print('ANR     :', log.count('ANR in com.liangqing'))
    pw = adb('shell', 'dumpsys', 'power', serial=d)
    print('wake    :', next((l.strip() for l in pw.splitlines()
                            if 'mWakefulness=' in l), '(无)'))
