package com.tabula.v3.data.repository

import com.tabula.v3.R
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.InfoText
import com.tabula.v3.ui.components.MediaInfoBuilders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 照片信息面板的数据链路：真机照片头 → EXIF 快照 → 分区模型。
 *
 * 用仓库里那张真实的小米照片头（同一份字节在设备上曾因缺位置权限被读成 0/1），
 * 钉住"拍摄"这一组字段确实能从 EXIF 解出来。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaInfoReaderTest {

    private fun header(): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("real-exif-header.jpg")!!.use { it.readBytes() }

    @Test
    fun parsesCameraFieldsFromARealPhotoHeader() {
        val exif = MediaInfoReader.parseExif(header())

        // 这份头部是截断的真机照片，字段未必全；能解出厂商或拍摄时间就说明解析链路通。
        assertTrue(
            "真实照片头至少要解出厂商或拍摄时间",
            exif.make != null || exif.dateTimeOriginal != null
        )
    }

    @Test
    fun buildsTheShootingSectionFromRealExif() {
        val exif = MediaInfoReader.parseExif(header())
        val info = MediaInfoBuilders.image(
            exif,
            FileFacts(name = "IMG_20261030_100812.jpg", sizeBytes = 3_600_000, mime = "image/jpeg", folder = "DCIM/Camera")
        )

        // task: mediainfo-i18n —— 文案进资源后仍钉「这一组能解出来」，只是改为断言资源键。
        val labels = info.sections.flatMap { section -> section.rows.map { row -> row.labelRes } }
        assertTrue(
            "拍摄时间或相机至少要出现一项",
            labels.contains(R.string.mi_label_taken_at) || labels.contains(R.string.mi_label_camera)
        )
        val summary = info.summary!!
        assertTrue("摘要要带上大小与格式", summary.any { it is InfoText.Literal && it.text.contains("MB") })
        assertTrue(summary.any { it is InfoText.Literal && it.text.contains("JPEG") })
    }

    /** 时区无关：解析后用同一个格式再写回，字符串必须与输入一致。 */
    @Test
    fun exifDateRoundTripsTheCameraClock() {
        val millis = MediaInfoReader.parseExifDate("2026:09:21 12:53:20")
        assertNotNull(millis)
        val back = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date(millis!!))
        assertEquals("2026:09:21 12:53:20", back)
    }

    @Test
    fun exifDateRejectsJunk() {
        assertNull(MediaInfoReader.parseExifDate(null))
        assertNull(MediaInfoReader.parseExifDate(""))
        assertNull(MediaInfoReader.parseExifDate("2026"))
    }

    @Test
    fun mediaStoreIsoDateParses() {
        assertNotNull(MediaInfoReader.parseMediaDate("2026-10-30T10:08:12.000Z"))
        assertNotNull(MediaInfoReader.parseMediaDate("2026-10-30 10:08:12"))
        assertNull(MediaInfoReader.parseMediaDate("nope"))
    }

    @Test
    fun brokenBytesYieldAnEmptySnapshotInsteadOfThrowing() {
        val exif = MediaInfoReader.parseExif(ByteArray(64) { 0x42 })

        assertEquals(null, exif.make)
        assertEquals(null, exif.dateTimeOriginal)
    }
}
