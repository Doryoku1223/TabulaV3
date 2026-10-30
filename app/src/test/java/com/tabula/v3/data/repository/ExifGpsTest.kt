package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 现网真机照片（小米）在这台设备上把 GPS 读成 `0/1`，而 `ExifInterface` 在 JVM 里又是对的 ——
 * 与其继续赌它的行为，这里用自写解析器钉住结果。两张素材都来自真实文件：
 * - `real-exif-header.jpg`：NAS 上的原图头部（30.766 / 104.134，大端 TIFF）；
 * - `gps-test.jpg`：手工写入 GPS 的最小 JPEG（30.274 / 120.155，小端 TIFF）。
 */
class ExifGpsTest {

    private fun resource(name: String): ByteArray =
        javaClass.classLoader!!.getResourceAsStream(name)!!.use { it.readBytes() }

    @Test
    fun readsRealPhonePhoto() {
        val gps = ExifGps.read(resource("real-exif-header.jpg"))
        assertNotNull("真机照片必须能读出坐标", gps)
        assertEquals(30.7659, gps!!.first, 0.01)
        assertEquals(104.134, gps.second, 0.01)
    }

    @Test
    fun readsLittleEndianCraftedFile() {
        val gps = ExifGps.read(resource("gps-test.jpg"))
        assertNotNull(gps)
        assertEquals(30.2741, gps!!.first, 0.01)
        assertEquals(120.1551, gps.second, 0.01)
    }

    @Test
    fun returnsNullWhenThereIsNoExif() {
        assertNull(ExifGps.read(ByteArray(0)))
        assertNull(ExifGps.read(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())))
    }

    @Test
    fun returnsNullForGarbageInsteadOfThrowing() {
        val garbage = ByteArray(4096) { (it * 31).toByte() }
        assertNull(ExifGps.read(garbage))
    }

    /** 截断的半张 EXIF 不能崩：宁可没有地点。 */
    @Test
    fun truncatedExifIsRejectedSafely() {
        val full = resource("real-exif-header.jpg")
        assertNull(ExifGps.read(full.copyOfRange(0, 64)))
        assertTrue(full.size > 64)
    }

    /** 设备上拿到的是 1MB 的头部（后面接着扫描数据），本地用「头部 + 零填充」复现同一形状。 */
    @Test
    fun worksWhenTheBufferExtendsPastTheHeader() {
        val header = resource("real-exif-header.jpg")
        val padded = header + ByteArray(1024 * 1024 - header.size)
        val gps = ExifGps.read(padded)
        assertNotNull("缓冲区更长时也必须读得出来", gps)
        assertEquals(30.7659, gps!!.first, 0.01)
    }
}
