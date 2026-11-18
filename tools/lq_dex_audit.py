"""两清 · dex 方法级体检（常驻工具，入库）。

  python tools/lq_dex_audit.py                                  # 自动挑根目录最新 rNNN 包
  python tools/lq_dex_audit.py --apk "两清-r612-xxx.apk" --min 150
  python tools/lq_dex_audit.py --apk app/build/outputs/apk/debug/app-debug.apk --min 120 --top 80
  python tools/lq_dex_audit.py --all                            # 连库代码一起看

口径与 tools/lq_ship.py 一致：解 classes*.dex → dexdump -d → 顺序扫
`Class descriptor` / `name` / `registers`，打印十进制 registers 原值（255 是硬红线）。

**和 lq_ship.py 的区别**：ship 只汇总到「类」（打印最高类名），指不到方法；
本工具到「方法」（类.方法 + 寄存器数，按倒序），压 dex 前后都用它取基线。

默认只列自研包 com.tabula / com.liangqing。`$lambda$` / `invokeSuspend` 是 inline lambda
的编译器产物，已标 [lambda]，压它们收益低、一般别碰。名字里的 `-xxxx` 是 Compose
的 mangled 后缀（有默认参数/Composable 就可能有），照原样显示。
"""
import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)

ap = argparse.ArgumentParser()
ap.add_argument('--apk', help='APK 路径；不给则取根目录最新的 两清-r*.apk')
ap.add_argument('--min', type=int, default=150, help='只列 >= 这个寄存器数（默认 150）')
ap.add_argument('--top', type=int, default=60, help='最多列多少条（默认 60）')
ap.add_argument('--all', action='store_true', help='含库代码')
ap.add_argument('--keep', action='store_true', help='保留解包目录 .shots/dex_audit')
a = ap.parse_args()

APK = a.apk
if not APK:
    cands = [p for p in glob.glob('两清-r*.apk') if os.path.isfile(p)]
    if not cands:
        sys.exit('根目录没有 两清-r*.apk，用 --apk 指定')
    APK = max(cands, key=os.path.getmtime)
if not os.path.isfile(APK):
    sys.exit('找不到 APK: ' + APK)

sdk = os.environ.get('ANDROID_SDK_ROOT') or os.environ.get('ANDROID_HOME') \
      or 'C:/Users/Xingcong/AppData/Local/Android/Sdk'
dexdump = os.path.join(sdk, 'build-tools', '36.0.0', 'dexdump.exe')
if not os.path.isfile(dexdump):
    hits = glob.glob(os.path.join(sdk, 'build-tools', '*', 'dexdump.exe'))
    if not hits:
        sys.exit('找不到 dexdump.exe（检查 ANDROID_HOME / build-tools）')
    dexdump = sorted(hits)[-1]

PKGS = ('com.tabula', 'com.liangqing')
work = '.shots/dex_audit'
shutil.rmtree(work, ignore_errors=True)
os.makedirs(work, exist_ok=True)

rows = []
with zipfile.ZipFile(APK) as z:
    dexes = sorted(n for n in z.namelist() if re.fullmatch(r'classes\d*\.dex', n))
    for n in dexes:
        p = os.path.join(work, n)
        with open(p, 'wb') as f:
            f.write(z.read(n))
        out = subprocess.run([dexdump, '-d', p], capture_output=True)
        text = out.stdout.decode('utf-8', 'ignore')
        cls, name = '?', '?'
        for line in text.splitlines():
            s = line.strip()
            if s.startswith('Class descriptor'):
                m = re.search(r"'L([^;]+);'", s)
                if m:
                    cls = m.group(1).replace('/', '.')
            elif s.startswith('name          :'):
                m = re.search(r"'([^']*)'", s)
                if m:
                    name = m.group(1)
            elif s.startswith('registers     :'):
                m = re.search(r':\s*(\d+)', s)
                if m and (a.all or cls.startswith(PKGS)):
                    rows.append((int(m.group(1)), cls, name))

if not a.keep:
    shutil.rmtree(work, ignore_errors=True)

rows.sort(key=lambda r: (-r[0], r[1]))
print('APK   : %s' % APK)
print('dex   : %d 个；自研方法 %d 个；阈值 >= %d 的有 %d 个'
      % (len(dexes), len(rows), a.min, sum(1 for r in rows if r[0] >= a.min)))
print()
for regs, cls, name in [r for r in rows if r[0] >= a.min][:a.top]:
    tag = ' [lambda]' if ('$lambda$' in name or 'invokeSuspend' in name) else ''
    print('%4d  %s.%s%s' % (regs, cls, name, tag))
