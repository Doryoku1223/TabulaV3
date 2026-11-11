"""两清 · 像素探针（常驻工具，入库）。

一次完成：导航进页 / screencap / uiautomator dump / PNG 解码 / 逐像素量墨迹。
判据是**真正看得见的像素**，不是 uiautomator 的 bounds（Compose 会扩展最小触控区）。

用法：
  python tools/lq_probe.py --page nas                    # 模拟器：自动导航到 NAS 独有
  python tools/lq_probe.py --page quar --dark            # 深色（找亮像素）
  python tools/lq_probe.py --device "<真机 serial>" --no-nav --shot b1-home
                                                        # 真机：只量当前屏，不自动点
  python tools/lq_probe.py --page phone                  # 手机独有
输出：每个文字/图标节点的 bounds、以及 bounds 内实际墨迹的左右缘（px 与 dp）。
"""
import argparse
import os
import re
import struct
import subprocess
import sys
import time
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)
os.makedirs('.shots', exist_ok=True)

ap = argparse.ArgumentParser()
ap.add_argument('--device', default='emulator-5554')
ap.add_argument('--page', default='nas', choices=['nas', 'phone', 'quar', 'gallery', 'recycle'])
ap.add_argument('--dark', action='store_true', help='深色主题：找亮像素')
ap.add_argument('--no-nav', action='store_true', help='不导航，只量当前屏（真机用）')
ap.add_argument('--tap-text', default=None, help='先按 uiautomator 里的文字找 bounds 并点它（跨分辨率通用）')
ap.add_argument('--swipe-up', action='store_true', help='按屏幕比例上滑一屏')
ap.add_argument('--drag-hold', default=None,
                 help='单手势「长按停顿后拖」注入（X0,Y0,X1,Y1[,hold_ms]）：DOWN→停→MOVE→UP，手势链不断（r333 方法论）')
ap.add_argument('--shot', default=None)
ap.add_argument('--ymax', type=int, default=700,
                help='只量 bounds 顶边在此像素行以内的节点（默认 700）。'
                     '同屏比两个段头右缘时调大，例如 --ymax 2400')
ap.add_argument('--ink', default='strict', choices=['strict', 'any'],
                help='strict=旧判据（浅色 max<165 / 深色 min>100），量不到 AccentBlue #007AFF；'
                     'any=「与背景不同」（浅色 min<200 / 深色 max>60），蓝字也能量，'
                     '但抗锯齿边缘多算约 1px，两种模式的数不要混用')
a = ap.parse_args()

ADB = ['adb', '-s', a.device]
LABEL = {'nas': 'NAS 独有', 'phone': '手机独有', 'quar': '隔离区',
         'gallery': '图库', 'recycle': '回收站'}[a.page]
SHOT = a.shot or ('probe-%s%s' % (a.page, '-dark' if a.dark else ''))


def sh(*args, binary=False):
    r = subprocess.run(ADB + list(args), capture_output=True)
    return r.stdout if binary else r.stdout.decode('utf-8', 'ignore')


def tap(x, y):
    sh('shell', 'input', 'tap', str(x), str(y))


def dump(path):
    sh('shell', 'uiautomator', 'dump', '/sdcard/u.xml')
    open(path, 'wb').write(sh('exec-out', 'cat', '/sdcard/u.xml', binary=True))


def center(b):
    m = re.search(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
    return (int(m.group(1)) + int(m.group(3))) // 2, (int(m.group(2)) + int(m.group(4))) // 2


def find(xml, text, ymin=0):
    s = open(xml, encoding='utf-8').read()
    out = []
    for m in re.finditer(r'<node[^>]*>', s):
        t = m.group(0)
        tx = re.search(r'text="([^"]*)"', t)
        d = re.search(r'content-desc="([^"]*)"', t)
        b = re.search(r'bounds="([^"]*)"', t)
        label = (tx.group(1) if tx and tx.group(1) else '') or \
                (d.group(1) if d and d.group(1) else '')
        if label == text and b:
            y = int(re.search(r'\[(\d+),(\d+)\]', b.group(1)).group(2))
            if y >= ymin:
                out.append(b.group(1))
    return out


def navigate():
    """模拟器 1080x2400 固定路径；真机/其它分辨率请用 --no-nav。"""
    size = sh('shell', 'wm', 'size').strip()
    if '1080x2400' not in size:
        sys.exit('导航仅支持 1080x2400 模拟器（当前 %s），请改用 --no-nav' % size)
    sh('shell', 'am', 'force-stop', 'com.liangqing.photos')
    sh('shell', 'monkey', '-p', 'com.liangqing.photos',
       '-c', 'android.intent.category.LAUNCHER', '1')
    time.sleep(13)
    if a.page == 'recycle':
        tap(832, 226)                      # 首页「回收站」
        time.sleep(3)
        return
    tap(645, 2210)                        # 底部「图库」
    time.sleep(2)
    dump('.shots/probe-g0.xml')
    b = find('.shots/probe-g0.xml', '稍后处理')
    if b:                                 # 已知探针弹窗：一律点稍后处理
        x, y = center(b[0]); tap(x, y); time.sleep(2)
    if a.page == 'gallery':
        return
    sh('shell', 'input', 'swipe', '540', '1950', '540', '850', '350')
    time.sleep(2)
    for _ in range(2):
        dump('.shots/probe-g1.xml')
        cand = [x for x in find('.shots/probe-g1.xml', LABEL, ymin=900)]
        if cand:
            x, y = center(cand[0]); tap(x, y); time.sleep(3)
            return
        sh('shell', 'input', 'swipe', '540', '1950', '540', '850', '350')
        time.sleep(2)
    print('未找到入口 %s，改为量当前屏' % LABEL)


def decode(png, maxy):
    d = open(png, 'rb').read()
    pos, idat, w, h, ct = 8, b'', 0, 0, 0
    while pos < len(d):
        ln = struct.unpack('>I', d[pos:pos + 4])[0]
        typ = d[pos + 4:pos + 8]
        ch = d[pos + 8:pos + 8 + ln]
        pos += 12 + ln
        if typ == b'IHDR':
            w, h, _, ct, _, _, _ = struct.unpack('>IIBBBBB', ch)
        elif typ == b'IDAT':
            idat += ch
        elif typ == b'IEND':
            break
    bpp = {0: 1, 2: 3, 6: 4}[ct]
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows, prev, q = [], bytearray(stride), 0
    for _ in range(min(maxy, h)):
        f = raw[q]; q += 1
        line = bytearray(raw[q:q + stride]); q += stride
        if f:
            for i in range(stride):
                aa = line[i - bpp] if i >= bpp else 0
                bb = prev[i]
                cc = prev[i - bpp] if i >= bpp else 0
                if f == 1:
                    v = aa
                elif f == 2:
                    v = bb
                elif f == 3:
                    v = (aa + bb) // 2
                else:
                    pp = aa + bb - cc
                    pa, pb, pc = abs(pp - aa), abs(pp - bb), abs(pp - cc)
                    v = aa if (pa <= pb and pa <= pc) else (bb if pb <= pc else cc)
                line[i] = (line[i] + v) & 255
        rows.append(line); prev = line
    return rows, w, bpp


if not a.no_nav:
    navigate()

# 通用交互：按文字 bounds 点 / 按屏幕比例上滑。真机分辨率不同也能用。
if a.tap_text:
    dump('.shots/probe-tap.xml')
    cand = find('.shots/probe-tap.xml', a.tap_text)
    if not cand:
        sys.exit('未找到可点文字：%s' % a.tap_text)
    x, y = center(cand[0]); tap(x, y); time.sleep(2)
if a.drag_hold:
    parts = [int(v) for v in a.drag_hold.split(',')]
    x0, y0, x1, y1 = parts[0], parts[1], parts[2], parts[3]
    hold_ms = parts[4] if len(parts) > 4 else 700
    sh('shell', 'input', 'motionevent', 'DOWN', str(x0), str(y0))
    time.sleep(hold_ms / 1000.0)
    steps = 8
    for i in range(1, steps + 1):
        ix = x0 + (x1 - x0) * i // steps
        iy = y0 + (y1 - y0) * i // steps
        sh('shell', 'input', 'motionevent', 'MOVE', str(ix), str(iy))
    sh('shell', 'input', 'motionevent', 'UP', str(x1), str(y1))
    time.sleep(2)
if a.swipe_up:
    m = re.search(r'(\d+)x(\d+)', sh('shell', 'wm', 'size'))
    sw, sh_ = (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)
    sh('shell', 'input', 'swipe', str(sw // 2), str(int(sh_ * 0.80)),
       str(sw // 2), str(int(sh_ * 0.35)), '350')
    time.sleep(2)

png = '.shots/%s.png' % SHOT
xml = '.shots/%s.xml' % SHOT
open(png, 'wb').write(sh('exec-out', 'screencap', '-p', binary=True))
dump(xml)

s = open(xml, encoding='utf-8').read()
nodes = []
for m in re.finditer(r'<node[^>]*>', s):
    t = m.group(0)
    d = re.search(r'content-desc="([^"]*)"', t)
    tx = re.search(r'text="([^"]*)"', t)
    b = re.search(r'bounds="([^"]*)"', t)
    if not b:
        continue
    label = (tx.group(1) if tx and tx.group(1) else
             d.group(1) if d and d.group(1) else '')
    if not label:
        continue
    mm = re.search(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b.group(1))
    x0, y0, x1, y1 = map(int, mm.groups())
    if y0 > a.ymax or y1 - y0 < 8:
        continue
    nodes.append((label, x0, y0, x1, y1))

rows, w, bpp = decode(png, max(n[4] for n in nodes) + 5 if nodes else 520)
# px/dp 从设备实读（wm density / 160）。别再用 1080/393≈2.748 的近似值：
# 模拟器 density=420 ⇒ 2.625 px/dp，53px÷2.625≈20.2dp 才对得上 20dp 基准。
_d = re.search(r'(\d+)', sh('shell', 'wm', 'density'))
DP = (int(_d.group(1)) / 160.0) if _d else w / 393.0


def ink(x0, x1, y0, y1):
    def hit(x, y):
        o = x * bpp
        r, g, b = rows[y][o], rows[y][o + 1], rows[y][o + 2]
        if a.ink == 'any':
            return max(r, g, b) > 60 if a.dark else min(r, g, b) < 200
        return min(r, g, b) > 100 if a.dark else max(r, g, b) < 165
    xs = [x for y in range(y0, min(y1, len(rows))) for x in range(x0, min(x1, w)) if hit(x, y)]
    return (min(xs), max(xs)) if xs else (None, None)


print('device=%s page=%s dark=%s ink=%s png_width=%d decoded_rows=%d px/dp=%.6f' %
      (a.device, a.page, a.dark, a.ink, w, len(rows), DP))
print('%-46s %-24s %s' % ('节点', 'bounds', '墨迹左 / 右（px, dp）'))
for label, x0, y0, x1, y1 in nodes:
    lo, hi = ink(x0, x1, y0, y1)
    if lo is None:
        print('%-46s %-24s —' % (label[:44], '[%d,%d][%d,%d]' % (x0, y0, x1, y1)))
    else:
        print('%-46s %-24s %4d(%6.2fdp) / %4d(距右 %6.2fdp)' %
              (label[:44], '[%d,%d][%d,%d]' % (x0, y0, x1, y1),
               lo, lo / DP, hi, (w - 1 - hi) / DP))
print('截图: %s' % png)
