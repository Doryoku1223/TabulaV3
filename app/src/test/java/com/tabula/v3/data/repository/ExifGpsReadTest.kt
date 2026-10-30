package com.tabula.v3.data.repository

import androidx.exifinterface.media.ExifInterface
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

/**
 * 卡片「地点」这一行的第一步是读 EXIF GPS。
 *
 * 模拟器里的测试图全都没有定位信息，所以真机报"打开了也不显示"时，无法判断是
 * 「照片没 GPS」「读不出来」还是「系统不给地名」。这条用一张**手工写进 GPS 段的 JPEG**
 * 把第一段钉死：只要 ExifInterface 能读出来，越界就只可能是后两步。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExifGpsReadTest {

    private fun sample(): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("gps-test.jpg")!!.use { it.readBytes() }

    @Test
    fun readsLatLongFromAStreamLikeTheAppDoes() {
        val exif = ExifInterface(ByteArrayInputStream(sample()))
        val out = FloatArray(2)

        assertTrue("必须能从流里读出 GPS 坐标", exif.getLatLong(out))
        assertTrue("纬度应接近杭州 30.27", out[0] in 30.0f..30.6f)
        assertTrue("经度应接近杭州 120.15", out[1] in 119.9f..120.4f)
    }

    @Test
    fun readsTheGpsTagsDirectly() {
        val exif = ExifInterface(ByteArrayInputStream(sample()))
        assertNotNull(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        assertNotNull(exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE))
    }
}
