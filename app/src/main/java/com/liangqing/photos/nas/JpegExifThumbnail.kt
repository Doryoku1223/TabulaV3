package com.liangqing.photos.nas

/**
 * r646（用户报障「NAS 重复页缩略图出来得慢」的根因之一）：从 JPEG 文件头里取出**相机/手机
 * 写入的 EXIF 内嵌缩略图**。
 *
 * 为什么需要它：网格里一格 60dp（≈165px）的缩略图，现在的实现是**把整份原图下载下来再降采样**
 * ——重复页一组 60 份 × 2.7 MB = 162 MB，RAM 局域网也要十几秒，还挤占 8 个取图槽位，屏幕上看得到的
 * 那几格只能排队。而 JPEG 的 EXIF 里几乎总有一张 160×120 或 320×240 的缩略图，它就躺在文件
 * 前 512 KB 里（APP1 段）——只拉这一段就只有 ~1/40 的流量，小格子看上去几乎没差别。
 *
 * 只解析不下载：纯函数，输入是文件头字节，输出是内嵌缩略图的 JPEG 字节。任何一步不合法
 * （不是 JPEG / 没有 APP1 / EXIF 结构损坏 / IFD1 没有 0x0201/0x0202 / 偏移越界）都返回 null，
 * 由调用方回退到整份下载 —— 拿不到就不猜。
 */
object JpegExifThumbnail {

    fun extract(bytes: ByteArray): ByteArray? {
        if (bytes.size < 12) return null
        if (u8(bytes, 0) != 0xFF || u8(bytes, 1) != 0xD8) return null
        var pos = 2
        while (pos + 4 <= bytes.size) {
            if (u8(bytes, pos) != 0xFF) return null
            // 允许 0xFF 填充字节（少见但合法）。
            var markerPos = pos + 1
            while (markerPos < bytes.size && u8(bytes, markerPos) == 0xFF) markerPos++
            if (markerPos + 1 >= bytes.size) return null
            val marker = u8(bytes, markerPos)
            // 无长度的独立标记：TEM / RSTn / SOI
            if (marker == 0x01 || marker == 0xD8 || marker in 0xD0..0xD7) {
                pos = markerPos + 1
                continue
            }
            val lenPos = markerPos + 1
            if (lenPos + 2 > bytes.size) return null
            val length = u16(bytes, lenPos)
            if (length < 2) return null
            val dataStart = lenPos + 2
            val dataEnd = lenPos + length
            if (dataEnd > bytes.size) return null
            if (marker == 0xE1 && dataEnd - dataStart >= 6 && isExifHeader(bytes, dataStart)) {
                thumbnailAt(bytes, dataStart + 6)?.let { return it }
            }
            // 到 SOS（0xDA）之后就是压缩数据，EXIF 不可能再出现。
            if (marker == 0xDA) return null
            pos = dataEnd
        }
        return null
    }

    private fun isExifHeader(bytes: ByteArray, at: Int): Boolean =
        u8(bytes, at) == 'E'.code && u8(bytes, at + 1) == 'x'.code &&
            u8(bytes, at + 2) == 'i'.code && u8(bytes, at + 3) == 'f'.code &&
            u8(bytes, at + 4) == 0 && u8(bytes, at + 5) == 0

    /** [tiff] 是 TIFF 头（"II*\0" / "MM\0*"）在 [bytes] 里的绝对下标。 */
    private fun thumbnailAt(bytes: ByteArray, tiff: Int): ByteArray? {
        if (tiff + 8 > bytes.size) return null
        val littleEndian = when {
            u8(bytes, tiff) == 'I'.code && u8(bytes, tiff + 1) == 'I'.code -> true
            u8(bytes, tiff) == 'M'.code && u8(bytes, tiff + 1) == 'M'.code -> false
            else -> return null
        }
        if (u16(bytes, tiff + 2, littleEndian) != 42) return null
        val ifd0Offset = u32(bytes, tiff + 4, littleEndian)
        if (ifd0Offset <= 0L || ifd0Offset > (bytes.size - tiff).toLong()) return null
        val ifd0 = readIfd(bytes, tiff + ifd0Offset.toInt(), littleEndian) ?: return null
        // IFD1 = IFD0 末尾记录的「下一个 IFD」偏移（相对 TIFF 头）。
        val ifd1Offset = ifd0.second
        if (ifd1Offset <= 0L || ifd1Offset > (bytes.size - tiff).toLong()) return null
        val ifd1 = readIfd(bytes, tiff + ifd1Offset.toInt(), littleEndian) ?: return null

        // 0x0201 JPEGInterchangeFormat（相对 TIFF 头）、0x0202 JPEGInterchangeFormatLength。
        val offset = ifd1.first.firstOrNull { it.first == 0x0201 }?.third ?: return null
        val length = ifd1.first.firstOrNull { it.first == 0x0202 }?.third ?: return null
        if (offset <= 0L || length <= 0L) return null
        val start = tiff.toLong() + offset
        val end = start + length
        if (start < 0 || end > bytes.size || end <= start) return null
        val slice = bytes.copyOfRange(start.toInt(), end.toInt())
        // 内嵌缩略图本身必须是 JPEG（SOI）；不是就说明这组偏移不可信。
        if (slice.size < 4 || u8(slice, 0) != 0xFF || u8(slice, 1) != 0xD8) return null
        return slice
    }

    /** 读一个 IFD：返回（条目列表 tag/type/value、下一个 IFD 的相对偏移）。 */
    private fun readIfd(
        bytes: ByteArray,
        ifdPos: Int,
        littleEndian: Boolean
    ): Pair<List<Triple<Int, Int, Long>>, Long>? {
        if (ifdPos < 0 || ifdPos + 2 > bytes.size) return null
        val count = u16(bytes, ifdPos, littleEndian)
        // 真实 EXIF 的条目数不会上百；异常值直接放弃（防越界与长循环）。
        if (count <= 0 || count > 512) return null
        val entriesEnd = ifdPos + 2 + count * 12
        if (entriesEnd + 4 > bytes.size) return null
        val entries = ArrayList<Triple<Int, Int, Long>>(count)
        var p = ifdPos + 2
        repeat(count) {
            val tag = u16(bytes, p, littleEndian)
            val type = u16(bytes, p + 2, littleEndian)
            // SHORT(3) 的值内联在 value 字段的前两个字节；LONG(4) 直接是数值。
            val value = if (type == 3) {
                u16(bytes, p + 8, littleEndian).toLong()
            } else {
                u32(bytes, p + 8, littleEndian)
            }
            entries += Triple(tag, type, value)
            p += 12
        }
        return entries to u32(bytes, entriesEnd, littleEndian)
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private fun u16(b: ByteArray, i: Int, littleEndian: Boolean = false): Int =
        if (littleEndian) u8(b, i) or (u8(b, i + 1) shl 8)
        else (u8(b, i) shl 8) or u8(b, i + 1)

    private fun u32(b: ByteArray, i: Int, littleEndian: Boolean): Long =
        if (littleEndian) {
            u16(b, i, true).toLong() or (u16(b, i + 2, true).toLong() shl 16)
        } else {
            (u16(b, i, false).toLong() shl 16) or u16(b, i + 2, false).toLong()
        }
}
