package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 备份工具重编码后，同一张照片在两侧会变成两个身份（键是「名字+大小」）。
 * 这类配对只用于**解释**"NAS 多出几千张"，不进引擎、不产生动作。
 */
class SizeMismatchDetectorTest {

    private fun nasOnly(name: String, size: Long, path: String = "Camera/$name") = NasOnlyItem(
        identity = Fixtures.identity(name, size),
        paths = listOf(path),
        sizeBytes = size
    )

    private fun phoneOnly(name: String, size: Long, uri: String = "content://m/$name") = PhoneOnlyItem(
        identity = Fixtures.identity(name, size),
        uris = listOf(uri),
        relativePaths = listOf("DCIM/Camera/"),
        mediaType = MediaType.IMAGE
    )

    @Test
    fun sameNameDifferentSizeIsPaired() {
        val result = SizeMismatchDetector.detect(
            nasOnly = listOf(nasOnly("IMG_1.jpg", 500_000)),
            phoneOnly = listOf(phoneOnly("IMG_1.jpg", 800_000))
        )

        assertEquals(1, result.size)
        val pair = result.single()
        assertEquals("IMG_1.jpg", pair.displayName)
        assertEquals(500_000L, pair.nasSizeBytes)
        assertEquals(800_000L, pair.phoneSizeBytes)
        assertTrue(pair.nasPaths.isNotEmpty())
        assertTrue(pair.phoneUris.isNotEmpty())
    }

    @Test
    fun differentNamesAreNotPaired() {
        val result = SizeMismatchDetector.detect(
            nasOnly = listOf(nasOnly("IMG_1.jpg", 500_000)),
            phoneOnly = listOf(phoneOnly("IMG_2.jpg", 800_000))
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun oneSideEmptyYieldsNothing() {
        assertTrue(SizeMismatchDetector.detect(emptyList(), listOf(phoneOnly("a.jpg", 1))).isEmpty())
        assertTrue(SizeMismatchDetector.detect(listOf(nasOnly("a.jpg", 1)), emptyList()).isEmpty())
    }

    /** 同名有多个版本时，每个 NAS 版本都要和每个手机版本配对，不能只留一条。 */
    @Test
    fun multipleVersionsOfTheSameNameAreAllPaired() {
        val result = SizeMismatchDetector.detect(
            nasOnly = listOf(nasOnly("IMG_9.jpg", 100), nasOnly("IMG_9.jpg", 200)),
            phoneOnly = listOf(phoneOnly("IMG_9.jpg", 300))
        )

        assertEquals(2, result.size)
        assertEquals(listOf(100L, 200L), result.map { it.nasSizeBytes })
    }

    /** 视频同样适用：同一段视频被重新封装后大小会变。 */
    @Test
    fun videosAreDetectedToo() {
        val result = SizeMismatchDetector.detect(
            nasOnly = listOf(nasOnly("VID_1.mp4", 1_000_000)),
            phoneOnly = listOf(
                PhoneOnlyItem(
                    identity = Fixtures.identity("VID_1.mp4", 1_200_000),
                    uris = listOf("content://m/vid"),
                    relativePaths = listOf("DCIM/Camera/"),
                    mediaType = MediaType.VIDEO
                )
            )
        )

        assertEquals(1, result.size)
        assertTrue(result.single().isVideo)
    }
}
