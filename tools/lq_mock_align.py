"""造一份「与模拟器 MediaStore 身份完全对齐」的 mock NAS 目录。

用途：r647 的对齐抽查（首尾各 256 KB 抽样）只有在「两侧都有同一身份」时才会跑，
而模拟器上的 NAS 一直是离线的 —— 这个脚本把模拟器里的照片按 **同文件名同字节数**
复制进 `.lq-mock-nas/lqshare/Backup/Albums/`，再故意做一份「同名同大小但内容不同」的副本，
于是三条分支（一致 / 疑似不同 / 拉不到）都能在设备上真点一次。

    python tools/lq_mock_align.py prepare     # 拉取 + 造副本
    python tools/lq_mock_align.py clean       # 删掉临时目录

只读模拟器上的测试夹具（lq*/zz* 之类），不碰真机，也不往仓库里落任何凭据。
"""

import os
import shutil
import subprocess
import sys

# Windows 控制台默认 GBK，中文与 ⚠️ 会直接抛 UnicodeEncodeError。
try:
    sys.stdout.reconfigure(encoding='utf-8', errors='replace')
except Exception:
    pass

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
FIXTURE = os.path.join(ROOT, '.lq-mock-nas')
ALBUMS = os.path.join(FIXTURE, 'lqshare', 'Backup', 'Albums')

# 故意做成「同名同大小、内容不同」的那一份：名字取自模拟器上的测试夹具。
CONFLICT_NAME = 'zz-a1.jpg'
CONFLICT_DIR = 'WeChat'


def sh(*args):
    return subprocess.run(args, capture_output=True, text=True, encoding='utf-8', errors='replace')


def rows():
    """MediaStore 里的图片：显示名 / 字节数 / 磁盘路径。"""
    out = sh('adb', 'shell', 'content', 'query',
             '--uri', 'content://media/external/images/media',
             '--projection', '_display_name:_size:_data')
    if out.returncode != 0:
        sys.exit(f'content query 失败：{out.stderr.strip()}')
    items = []
    for line in out.stdout.splitlines():
        if not line.startswith('Row:'):
            continue
        # 每行形如 `Row: 0 _display_name=x.jpg, _size=414, _data=/sdcard/...`，
        # 首个键前还挂着序号，不去掉就会把 _display_name 读成 None（整批返回空）。
        line = line.split(' ', 2)[-1]
        fields = {}
        for part in line.split(', '):
            if '=' in part:
                key, _, value = part.partition('=')
                fields[key.strip()] = value
        name = fields.get('_display_name')
        data = fields.get('_data')
        size = fields.get('_size')
        if name and data and size and size.isdigit():
            items.append((name, int(size), data))
    return items


def prepare():
    if os.path.isdir(FIXTURE):
        shutil.rmtree(FIXTURE)
    os.makedirs(os.path.join(ALBUMS, 'Camera'), exist_ok=True)
    os.makedirs(os.path.join(ALBUMS, CONFLICT_DIR), exist_ok=True)
    os.makedirs(os.path.join(FIXTURE, 'lqshare', 'QA'), exist_ok=True)

    pulled = 0
    skipped = 0
    seen = set()
    conflict_source = None
    for name, size, data in rows():
        key = f'{name}@{size}'
        if key in seen:
            continue
        seen.add(key)
        target = os.path.join(ALBUMS, 'Camera', name)
        if any(os.sep in name for name in [name]) or name in ('.', '..'):
            skipped += 1
            continue
        result = sh('adb', 'pull', data, target)
        if result.returncode != 0 or not os.path.exists(target):
            skipped += 1
            continue
        if os.path.getsize(target) != size:
            # 拉到的字节数与 MediaStore 记的不一致 ⇒ 身份对不上，留着只会污染统计。
            os.remove(target)
            skipped += 1
            continue
        pulled += 1
        if name == CONFLICT_NAME and conflict_source is None:
            conflict_source = target

    if conflict_source is None:
        print(f'[WARN] 没找到 {CONFLICT_NAME}，跳过「疑似不同」样本')
    else:
        # 同名同大小、内容不同：翻转首字节与中间一个字节，字节数保持不变。
        with open(conflict_source, 'rb') as handle:
            blob = bytearray(handle.read())
        blob[0] ^= 0xFF
        blob[len(blob) // 2] ^= 0xFF
        with open(os.path.join(ALBUMS, CONFLICT_DIR, CONFLICT_NAME), 'wb') as handle:
            handle.write(blob)
        print(f'「疑似不同」样本：{CONFLICT_DIR}/{CONFLICT_NAME}（与 Camera 那份同 {len(blob)} 字节）')

    print(f'镜像 {pulled} 份到 {ALBUMS}（跳过 {skipped} 份）')
    print(f'目录总量 {sum(os.path.getsize(os.path.join(dp, f)) for dp, _, fs in os.walk(FIXTURE) for f in fs)} 字节')


def clean():
    if os.path.isdir(FIXTURE):
        shutil.rmtree(FIXTURE)
        print(f'已删除 {FIXTURE}')
    else:
        print('没有临时目录')


if __name__ == '__main__':
    action = sys.argv[1] if len(sys.argv) > 1 else 'prepare'
    {'prepare': prepare, 'clean': clean}[action]()
