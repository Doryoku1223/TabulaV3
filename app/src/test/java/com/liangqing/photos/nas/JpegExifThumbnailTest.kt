package com.liangqing.photos.nas

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r646：JPEG EXIF 内嵌缩略图解析。钉住三件事：大小端都能取到、没有内嵌缩略图返回 null、
 * 头被截断/非 JPEG 一律 null（不猜、不越界）。
 */
class JpegExifThumbnailTest {

    private val thumb = byteArrayOf(
        0xFF.toByte(), 0xD8.toByte(), 0x11, 0x22, 0x33, 0x44,
        0xFF.toByte(), 0xD9.toByte()
    )

    private fun jpegWithExifThumbnail(bytes: ByteArray = thumb, littleEndian: Boolean = true): ByteArray {
        val ifd0Pos = 8
        val ifd0Size = 2 + 12 + 4
        val ifd1Pos = ifd0Pos + ifd0Size
        val ifd1Size = 2 + 2 * 12 + 4
        val thumbPos = ifd1Pos + ifd1Size
        val tiff = ByteArray(thumbPos + bytes.size)

        fun putU8(i: Int, v: Int) {
            tiff[i] = v.toByte()
        }

        fun putU16(i: Int, v: Int) {
            if (littleEndian) {
                putU8(i, v and 0xFF); putU8(i + 1, (v shr 8) and 0xFF)
            } else {
                putU8(i, (v shr 8) and 0xFF); putU8(i + 1, v and 0xFF)
            }
        }

        fun putU32(i: Int, v: Int) {
            if (littleEndian) {
                putU16(i, v and 0xFFFF); putU16(i + 2, (v ushr 16) and 0xFFFF)
            } else {
                putU16(i, (v ushr 16) and 0xFFFF); putU16(i + 2, v and 0xFFFF)
            }
        }

        if (littleEndian) {
            putU8(0, 'I'.code); putU8(1, 'I'.code)
        } else {
            putU8(0, 'M'.code); putU8(1, 'M'.code)
        }
        putU16(2, 42)
        putU32(4, ifd0Pos)

        // IFD0：一个无害条目（Orientation），并把「下一个 IFD」指到 IFD1。
        putU16(ifd0Pos, 1)
        val e = ifd0Pos + 2
        putU16(e, 0x0112); putU16(e + 2, 3); putU32(e + 4, 1); putU16(e + 8, 1); putU16(e + 10, 0)
        putU32(e + 12, ifd1Pos)

        // IFD1：0x0201 缩略图偏移 + 0x0202 缩略图长度。
        putU16(ifd1Pos, 2)
        var p = ifd1Pos + 2
        putU16(p, 0x0201); putU16(p + 2, 4); putU32(p + 4, 1); putU32(p + 8, thumbPos)
        p += 12
        putU16(p, 0x0202); putU16(p + 2, 4); putU32(p + 4, 1); putU32(p + 8, bytes.size)
        putU32(p + 12, 0)

        bytes.copyInto(tiff, thumbPos)

        val payload = byteArrayOf(
            'E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0
        ) + tiff
        val len = payload.size + 2
        val app1 = byteArrayOf(
            0xFF.toByte(), 0xE1.toByte(),
            ((len shr 8) and 0xFF).toByte(), (len and 0xFF).toByte()
        ) + payload

        return byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + app1 +
            byteArrayOf(0xFF.toByte(), 0xD9.toByte())
    }

    @Test
    fun `小端 EXIF 能取出内嵌缩略图`() {
        assertArrayEquals(thumb, JpegExifThumbnail.extract(jpegWithExifThumbnail(littleEndian = true)))
    }

    @Test
    fun `大端 EXIF 同样能取出`() {
        assertArrayEquals(thumb, JpegExifThumbnail.extract(jpegWithExifThumbnail(littleEndian = false)))
    }

    @Test
    fun `没有 EXIF 的 JPEG 返回 null`() {
        val plain = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xDA.toByte(), 1, 2, 3)
        assertNull(JpegExifThumbnail.extract(plain))
    }

    @Test
    fun `非 JPEG 返回 null`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0, 0, 0, 0)
        assertNull(JpegExifThumbnail.extract(png))
    }

    @Test
    fun `头被截断时不越界也不猜`() {
        val full = jpegWithExifThumbnail()
        // 截在 APP1 中间（TIFF 还没读全）——应该返回 null 而不是异常。
        assertNull(JpegExifThumbnail.extract(full.copyOfRange(0, 24)))
        assertNull(JpegExifThumbnail.extract(full.copyOfRange(0, full.size - 4)))
    }

    @Test
    fun `内嵌数据不是 JPEG 时不认`() {
        val notJpeg = ByteArray(32) { 0x55 }
        assertNull(JpegExifThumbnail.extract(jpegWithExifThumbnail(bytes = notJpeg)))
    }
}
