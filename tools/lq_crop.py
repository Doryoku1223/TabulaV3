#!/usr/bin/env python3
"""PNG 裁切 + 放大（无 PIL 环境下的替代品）。

本机 Python 没有 PIL，早前轮次都是临时写一段解码；本脚本把那段固化成工具，
用于「把某块玻璃/胶囊裁出来放大看像素」这类取证。

用法（相对坐标为 0~1，绝对坐标为像素，二选一）：
    python tools/lq_crop.py in.png out.png --frac 0.22,0.90,0.78,1.0 --scale 3
    python tools/lq_crop.py in.png out.png --px 260,2400,940,2670

只支持 8bit RGB/RGBA PNG（Android screencap 的输出就是 RGBA 8bit）。
"""
import argparse
import struct
import sys
import zlib


def decode(png):
    d = open(png, 'rb').read()
    pos, idat, w, h, ct = 8, b'', 0, 0, 0
    while pos < len(d):
        ln = struct.unpack('>I', d[pos:pos + 4])[0]
        typ = d[pos + 4:pos + 8]
        chunk = d[pos + 8:pos + 8 + ln]
        pos += 12 + ln
        if typ == b'IHDR':
            w, h, _, ct, _, _, _ = struct.unpack('>IIBBBBB', chunk)
        elif typ == b'IDAT':
            idat += chunk
        elif typ == b'IEND':
            break
    bpp = {0: 1, 2: 3, 6: 4}[ct]
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows, prev, q = [], bytearray(stride), 0
    for _ in range(h):
        f = raw[q]
        q += 1
        line = bytearray(raw[q:q + stride])
        q += stride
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
        rows.append(line)
        prev = line
    return rows, w, h, bpp


def encode(path, rows, w, h, bpp):
    ct = 6 if bpp == 4 else 2
    raw = bytearray()
    for line in rows:
        raw.append(0)
        raw += line

    def chunk(typ, data):
        return (struct.pack('>I', len(data)) + typ + data +
                struct.pack('>I', zlib.crc32(typ + data) & 0xFFFFFFFF))

    out = b'\x89PNG\r\n\x1a\n'
    out += chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, ct, 0, 0, 0))
    out += chunk(b'IDAT', zlib.compress(bytes(raw), 9))
    out += chunk(b'IEND', b'')
    open(path, 'wb').write(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('src')
    ap.add_argument('dst')
    ap.add_argument('--frac', help='x0,y0,x1,y1 相对坐标 0~1')
    ap.add_argument('--px', help='x0,y0,x1,y1 像素坐标')
    ap.add_argument('--scale', type=int, default=1)
    a = ap.parse_args()

    rows, w, h, bpp = decode(a.src)
    if a.px:
        x0, y0, x1, y1 = [int(v) for v in a.px.split(',')]
    elif a.frac:
        f = [float(v) for v in a.frac.split(',')]
        x0, y0 = int(w * f[0]), int(h * f[1])
        x1, y1 = int(w * f[2]), int(h * f[3])
    else:
        sys.exit('需要 --frac 或 --px')

    x0, x1 = max(0, min(x0, x1)), min(w, max(x0, x1))
    y0, y1 = max(0, min(y0, y1)), min(h, max(y0, y1))
    s = max(1, a.scale)
    cropped = []
    for y in range(y0, y1):
        line = rows[y][x0 * bpp:x1 * bpp]
        if s > 1:
            big = bytearray()
            for x in range(x1 - x0):
                px = line[x * bpp:(x + 1) * bpp]
                big += px * s
            line = big
        for _ in range(s):
            cropped.append(line)
    encode(a.dst, cropped, (x1 - x0) * s, (y1 - y0) * s, bpp)
    print('src %dx%d -> %s  crop=(%d,%d)-(%d,%d) scale=%d  out %dx%d'
          % (w, h, a.dst, x0, y0, x1, y1, s, (x1 - x0) * s, (y1 - y0) * s))


if __name__ == '__main__':
    main()
