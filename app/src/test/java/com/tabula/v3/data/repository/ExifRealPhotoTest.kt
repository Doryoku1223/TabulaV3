package com.tabula.v3.data.repository

import androidx.exifinterface.media.ExifInterface
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

/**
 * 现网真机照片（小米，30.766/104.134）在设备上被读成 `0/1,0/1,0/1`，
 * 所以拿它的头部在 JVM 里复现，确认是 ExifInterface 的行为还是我们的用法问题。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExifRealPhotoTest {

    private fun header(): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("real-exif-header.jpg")!!.use { it.readBytes() }

    @Test
    fun whatDoesExifInterfaceSee() {
        val exif = ExifInterface(ByteArrayInputStream(header()))
        val out = FloatArray(2)
        val ok = exif.getLatLong(out)
        println(
            "getLatLong=$ok lat=${out[0]} lon=${out[1]} | " +
                "TAG_LAT=${exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)} ref=${exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF)} | " +
                "MAKE=${exif.getAttribute(ExifInterface.TAG_MAKE)} MODEL=${exif.getAttribute(ExifInterface.TAG_MODEL)} | " +
                "DT=${exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)}"
        )
    }
}
