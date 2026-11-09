"""两清 · 出货产物三件套（常驻工具，入库）。

  python tools/lq_ship.py --name "两清-r309-xxx-0.54.32.apk"

一次完成：复制 APK 到根目录（旧包不删）→ aapt2 包内版本核对 →
18 dex 全量 dexdump 汇总（最高 registers / 关注类）→ 清理临时大文件 →
打印一行可直接写进 spec / commit 的摘要。

口径：dexdump 打印的十进制 registers 原值，255 是硬红线。
"""
import argparse
import glob
import hashlib
import os
import re
import shutil
import subprocess
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)
ap = argparse.ArgumentParser()
ap.add_argument('--name', required=True)
a = ap.parse_args()

SRC = 'app/build/outputs/apk/debug/app-debug.apk'
assert os.path.isfile(SRC), '缺少 ' + SRC
shutil.copyfile(SRC, a.name)
size = os.path.getsize(a.name)
md5 = hashlib.md5(open(a.name, 'rb').read()).hexdigest()

sdk = os.environ.get('ANDROID_SDK_ROOT') or os.environ.get('ANDROID_HOME') \
      or 'C:/Users/Xingcong/AppData/Local/Android/Sdk'
bt = os.path.join(sdk, 'build-tools', '36.0.0')
aapt2 = os.path.join(bt, 'aapt2.exe')
dexdump = os.path.join(bt, 'dexdump.exe')

badging = subprocess.run([aapt2, 'dump', 'badging', a.name],
                         capture_output=True).stdout.decode('utf-8', 'ignore')
ver = re.search(r"versionCode='(\d+)' versionName='([^']+)'", badging)
version = '%s / %s' % ver.groups() if ver else '(aapt2 解析失败)'

tmp = '.shots/dexdump'
os.makedirs(tmp, exist_ok=True)
with zipfile.ZipFile(a.name) as z:
    dexes = [n for n in z.namelist() if re.fullmatch(r'classes\d*\.dex', n)]
    for n in dexes:
        z.extract(n, tmp)
alltxt = '.shots/dexdump-all.txt'
with open(alltxt, 'w', encoding='utf-8', errors='ignore') as out:
    for n in dexes:
        out.write(subprocess.run([dexdump, os.path.join(tmp, n)],
                                 capture_output=True).stdout.decode('utf-8', 'ignore'))

cur, best, named = '?', (0, '?'), {}
for line in open(alltxt, encoding='utf-8', errors='ignore'):
    m = re.search(r"Class descriptor\s*:\s*'([^']+)'", line)
    if m:
        cur = m.group(1)
    m = re.search(r'registers\s*:\s*(\d+)', line)
    if m:
        v = int(m.group(1))
        if v > best[0]:
            best = (v, cur)
        k = cur.split('/')[-1].rstrip(';')
        if k not in named or v > named[k]:
            named[k] = v

os.remove(alltxt)
shutil.rmtree(tmp, ignore_errors=True)
watch = ['AlbumViewScreenKt', 'DeckScreenKt', 'CollectionScreenKt',
         'RecycleBinScreenKt', 'JustifiedNoteTextKt', 'JustifySpacing',
         'PageInsets', 'LqColor']

print('APK     : %s' % a.name)
print('bytes   : %d   md5 %s' % (size, md5))
print('aapt2   : %s' % version)
print('dex(%d) : 最高 %d %s' % (len(dexes), best[0], best[1]))
print('关注类  : ' + '  '.join('%s=%s' % (k, named.get(k, '-')) for k in watch))
print('红线    : %s' % ('PASS (<255)' if best[0] < 255 else 'FAIL >=255'))
print('临时 dexdump 已清理；.shots 被 gitignore')
