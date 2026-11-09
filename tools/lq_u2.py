"""U2 专项：进「图库」页卡顿复测（常驻工具，入库）。

用法（任何 agent 接手都能一条命令复现，不用重新设计测量方法）：
  python tools/lq_u2.py peek  --device <serial>     # 只读当前累计聚合
  python tools/lq_u2.py start --device <serial>     # 记录起始累计快照（不 reset）
  >>> 此时人工/脚本点进「图库」页，停 5 秒；不点任何删除/隔离/清空 <<<
  python tools/lq_u2.py stop  --device <serial>     # 取结束快照，输出增量报表

原理：gfxinfo 是**累计值**，stop − start 就是这段时间内的真实帧统计，
因此**不需要 `dumpsys gfxinfo reset`**，零副作用、不碰用户数据。
百分位是分布值不能相减，报表里取结束值并单独标注。

判据参考：Janky 占比 >5% 或 P99 >100ms 时，才认为「进图库页卡顿」值得继续查
（根因方向见 spec 298 文末第 4 项：`hideHeaders` 单 item 全量组合 + 进页全库派生在主线程）。
"""
import argparse
import json
import os
import re
import subprocess
from datetime import datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)
os.makedirs('.shots', exist_ok=True)
START = '.shots/u2-start.json'

ap = argparse.ArgumentParser()
ap.add_argument('action', choices=['peek', 'start', 'stop'])
ap.add_argument('--device', default='emulator-5554')
a = ap.parse_args()

PKG = 'com.liangqing.photos'
text = subprocess.run(
    ['adb', '-s', a.device, 'shell', 'dumpsys', 'gfxinfo', PKG, 'framestats'],
    capture_output=True).stdout.decode('utf-8', 'ignore')

KEYS = [
    ('Total frames rendered', 'frames'),
    ('Janky frames', 'janky'),
    ('Janky frames (legacy)', 'janky_legacy'),
    ('50th percentile', 'p50'),
    ('90th percentile', 'p90'),
    ('95th percentile', 'p95'),
    ('99th percentile', 'p99'),
    ('Number Missed Vsync', 'missed_vsync'),
    ('Number High input latency', 'high_input_latency'),
    ('Number Slow UI thread', 'slow_ui_thread'),
    ('Number Slow bitmap uploads', 'slow_bitmap_uploads'),
    ('Number Slow issue draw commands', 'slow_draw_commands'),
]
PCT_KEYS = {'p50', 'p90', 'p95', 'p99'}


def snapshot():
    out = {}
    for label, key in KEYS:
        m = re.search(re.escape(label) + r':\s*([\d.]+)', text)
        out[key] = float(m.group(1)) if m else None
    # 百分比单独取（Janky frames: 219 (3.95%)）
    for key, label in [('janky_pct', 'Janky frames'),
                       ('janky_legacy_pct', 'Janky frames (legacy)')]:
        m = re.search(re.escape(label) + r':\s*\d+\s*\(([\d.]+)%\)', text)
        out[key] = float(m.group(1)) if m else None
    return out


if 'No process found' in text or 'Graphics info for pid' not in text:
    raise SystemExit('App 未在运行（或 gfxinfo 无数据）：先启动两清再测。')

cur = snapshot()


def show(title, d):
    print('--- %s ---' % title)
    print('帧数 %s  Janky %s (%s%%)  legacy %s (%s%%)' %
          (d.get('frames'), d.get('janky'), d.get('janky_pct'),
           d.get('janky_legacy'), d.get('janky_legacy_pct')))
    print('P50/P90/P95/P99: %s / %s / %s / %s ms' %
          (d.get('p50'), d.get('p90'), d.get('p95'), d.get('p99')))
    print('MissedVsync %s  HighInputLatency %s  SlowUIThread %s  SlowBitmap %s  SlowDraw %s' %
          (d.get('missed_vsync'), d.get('high_input_latency'),
           d.get('slow_ui_thread'), d.get('slow_bitmap_uploads'),
           d.get('slow_draw_commands')))


if a.action == 'peek':
    show('当前累计（只读）', cur)
elif a.action == 'start':
    json.dump({'device': a.device, 'at': datetime.now().isoformat(), 'data': cur},
              open(START, 'w', encoding='utf-8'), ensure_ascii=False)
    show('起始累计快照（未 reset）', cur)
    print('>>> 现在点进「图库」页，停 5 秒，然后跑 stop <<<')
else:
    if not os.path.isfile(START):
        raise SystemExit('缺少起始快照，请先跑 start')
    prev = json.load(open(START, encoding='utf-8'))
    if prev['device'] != a.device:
        raise SystemExit('设备不一致：start=%s stop=%s' % (prev['device'], a.device))
    old = prev['data']
    delta = {}
    for k, v in cur.items():
        if k in PCT_KEYS or k.endswith('_pct'):
            continue
        delta[k] = None if (v is None or old.get(k) is None) else v - old[k]
    frames = delta.get('frames') or 0
    janky = delta.get('janky') or 0
    pct = (100.0 * janky / frames) if frames else 0.0
    print('--- U2 进图库页增量（%s → %s） ---' % (prev['at'], datetime.now().isoformat()))
    print('帧数 +%d   Janky +%d (%.2f%%)   legacy +%s' %
          (frames, janky, pct, delta.get('janky_legacy')))
    print('MissedVsync +%s  HighInputLatency +%s  SlowUIThread +%s  SlowBitmap +%s  SlowDraw +%s' %
          (delta.get('missed_vsync'), delta.get('high_input_latency'),
           delta.get('slow_ui_thread'), delta.get('slow_bitmap_uploads'),
           delta.get('slow_draw_commands')))
    print('百分位（结束值，分布不可相减）: P50 %s / P90 %s / P95 %s / P99 %s ms' %
          (cur.get('p50'), cur.get('p90'), cur.get('p95'), cur.get('p99')))
    # ⚠️ 百分位是**从 App 启动以来的累计分布**，不可相减、也不代表这一段，
    # 所以它只作展示参考，绝不参与判据（第一版误用 P99=121ms 报了假警）。
    if frames == 0:
        print('判据: 这段时间没有新帧（App 静止），判据不适用 —— 请确认确实点进了图库页再测')
    elif pct > 5 or (delta.get('slow_ui_thread') or 0) > 5 or (delta.get('missed_vsync') or 0) > 10:
        print('判据: ⚠️ 值得继续查（只看增量：Janky %.2f%% / MissedVsync +%s / SlowUIThread +%s）' %
              (pct, delta.get('missed_vsync'), delta.get('slow_ui_thread')))
    else:
        print('判据: ✅ 这一段未见明显卡顿（Janky %.2f%% / MissedVsync +%s / SlowUIThread +%s）；'
              '上方百分位是累计分布，仅供参考' %
              (pct, delta.get('missed_vsync'), delta.get('slow_ui_thread')))
    out = '.shots/u2-report-%s.txt' % datetime.now().strftime('%Y%m%d-%H%M%S')
    with open(out, 'w', encoding='utf-8') as f:
        json.dump({'device': a.device, 'start': prev['at'], 'delta': delta,
                   'end_percentiles': {k: cur.get(k) for k in PCT_KEYS},
                   'janky_pct': pct}, f, ensure_ascii=False, indent=2)
    print('报表: %s' % out)
