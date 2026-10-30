package com.tabula.v3.data.repository

/**
 * 直接从 JPEG 字节里读 GPS 坐标。
 *
 * 为什么不用 `ExifInterface`：实测（小米真机 / Android 16 / androidx.exifinterface 1.3.7）
 * 同一份字节交给它，`TAG_MAKE` 读得出、GPS 却恒为 `0/1,0/1,0/1`；而 JVM 里同样的字节、
 * 同样的库版本是正确值。既然依赖它拿不到结果，就把这一步自己做掉：
 * 只认 IFD0 的 GPS 指针与 GPS IFD 的 1..4 号标签，逻辑固定、可单测。
 *
 * 只处理 JPEG（APP1 + TIFF）。HEIC 等容器仍走 `ExifInterface` 兜底。
 */
object ExifGps {

    /** 诊断用：最近一次解析停在哪一步。 */
    @Volatile
    var lastStage: String = ""

    private val EXIF_MAGIC = byteArrayOf(
        'E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0
    )

    /** 返回 (纬度, 经度)；没有 EXIF / 没有 GPS / 数值非法时返回 null。 */
    fun read(jpeg: ByteArray): Pair<Double, Double>? {
        val tiff = findTiff(jpeg) ?: run { lastStage = "no-tiff"; return null }
        if (tiff.size < 8) { lastStage = "tiff-short"; return null }
        val byteOrder = tiff.u16(0)
        if (byteOrder != 0x4949 && byteOrder != 0x4D4D) { lastStage = "bad-order $byteOrder"; return null }
        if (tiff.u16(2) != 42) { lastStage = "bad-magic"; return null }

        val ifd0 = tiff.u32(4).toInt()
        if (ifd0 <= 0 || ifd0 + 2 > tiff.size) { lastStage = "bad-ifd0 $ifd0 size=${tiff.size}"; return null }
        val ifd0Count = tiff.u16(ifd0)
        var gpsIfd = -1
        for (i in 0 until ifd0Count) {
            val entry = ifd0 + 2 + i * 12
            if (entry + 12 > tiff.size) break
            if (tiff.u16(entry) == 0x8825) gpsIfd = tiff.u32(entry + 8).toInt()
        }
        if (gpsIfd <= 0 || gpsIfd + 2 > tiff.size) { lastStage = "bad-gps-ifd $gpsIfd size=${tiff.size}"; return null }

        var latRef: String? = null
        var lonRef: String? = null
        var lat: DoubleArray? = null
        var lon: DoubleArray? = null

        val gpsCount = tiff.u16(gpsIfd)
        for (i in 0 until gpsCount) {
            val entry = gpsIfd + 2 + i * 12
            if (entry + 12 > tiff.size) break
            when (tiff.u16(entry)) {
                1 -> latRef = tiff.ascii(entry)
                3 -> lonRef = tiff.ascii(entry)
                2 -> lat = tiff.rationals(entry)
                4 -> lon = tiff.rationals(entry)
            }
        }

        val latParts = lat ?: run { lastStage = "no-lat"; return null }
        val lonParts = lon ?: run { lastStage = "no-lon"; return null }
        if (latParts.size < 3 || lonParts.size < 3) return null
        var latitude = latParts[0] + latParts[1] / 60.0 + latParts[2] / 3600.0
        var longitude = lonParts[0] + lonParts[1] / 60.0 + lonParts[2] / 3600.0
        if (latRef?.startsWith("S") == true) latitude = -latitude
        if (lonRef?.startsWith("W") == true) longitude = -longitude
        if (latitude == 0.0 && longitude == 0.0) { lastStage = "zero"; return null }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        lastStage = "ok"
        return latitude to longitude
    }

    /** TIFF 数据 + 字节序。按 JPEG 段走，找到 `Exif\0\0` 之后的部分。 */
    private class Tiff(private val bytes: ByteArray) {
        private val little = bytes[0] == 0x49.toByte() && bytes[1] == 0x49.toByte()
        val size: Int get() = bytes.size

        fun u16(o: Int): Int = if (little) {
            (bytes[o].toInt() and 0xFF) or ((bytes[o + 1].toInt() and 0xFF) shl 8)
        } else {
            ((bytes[o].toInt() and 0xFF) shl 8) or (bytes[o + 1].toInt() and 0xFF)
        }

        fun u32(o: Int): Long = if (little) {
            (bytes[o].toLong() and 0xFF) or ((bytes[o + 1].toLong() and 0xFF) shl 8) or
                ((bytes[o + 2].toLong() and 0xFF) shl 16) or ((bytes[o + 3].toLong() and 0xFF) shl 24)
        } else {
            ((bytes[o].toLong() and 0xFF) shl 24) or ((bytes[o + 1].toLong() and 0xFF) shl 16) or
                ((bytes[o + 2].toLong() and 0xFF) shl 8) or (bytes[o + 3].toLong() and 0xFF)
        }

        /** ASCII 值；≤4 字节内联在 entry 里，否则在偏移处。 */
        fun ascii(entry: Int): String? {
            if (u16(entry + 2) != 2) return null
            val count = u32(entry + 4).toInt()
            if (count <= 0) return null
            val offset = if (count <= 4) entry + 8 else u32(entry + 8).toInt()
            if (offset < 0 || offset + count > bytes.size) return null
            return String(bytes, offset, count, Charsets.ISO_8859_1).trimEnd('\u0000')
        }

        fun rationals(entry: Int): DoubleArray? {
            if (u16(entry + 2) != 5) return null
            val count = u32(entry + 4).toInt()
            if (count <= 0) return null
            val offset = u32(entry + 8).toInt()
            if (offset < 0 || offset + count * 8 > bytes.size) return null
            return DoubleArray(count) { index ->
                val base = offset + index * 8
                val numerator = u32(base).toDouble()
                val denominator = u32(base + 4).toDouble()
                if (denominator == 0.0) 0.0 else numerator / denominator
            }
        }
    }

    private fun findTiff(jpeg: ByteArray): Tiff? {
        var i = 2
        while (i + 4 <= jpeg.size) {
            if (jpeg[i] != 0xFF.toByte()) {
                i++
                continue
            }
            val marker = jpeg[i + 1].toInt() and 0xFF
            if (marker == 0xDA) return null
            if (marker == 0xD8 || marker == 0x01 || marker in 0xD0..0xD7) {
                i += 2
                continue
            }
            val length = ((jpeg[i + 2].toInt() and 0xFF) shl 8) or (jpeg[i + 3].toInt() and 0xFF)
            if (length < 2) return null
            val end = i + 2 + length
            if (end > jpeg.size) return null
            if (marker == 0xE1 && end >= i + 10 &&
                jpeg.copyOfRange(i + 4, i + 10).contentEquals(EXIF_MAGIC)
            ) {
                val tiffBytes = jpeg.copyOfRange(i + 10, end)
                return if (tiffBytes.size < 8) null else Tiff(tiffBytes)
            }
            i = end
        }
        return null
    }
}
