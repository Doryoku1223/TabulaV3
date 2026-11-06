package com.tabula.v3.data.repository

import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** r251：视频重复查重 v1 保守口径。钉住：三要素成组、容差边界、噪音门槛、组序。 */
@RunWith(RobolectricTestRunner::class)
class VideoDuplicatePolicyTest {

    private fun video(
        key: String, size: Long, durationSec: Long,
        width: Int = 1920, height: Int = 1080, isVideo: Boolean = true
    ) = ImageFile(
        id = key.hashCode().toLong(), uri = android.net.Uri.parse("content://test/$key"),
        displayName = "$key.mp4", dateModified = 0L, size = size,
        width = width, height = height, bucketDisplayName = "Camera",
        isVideo = isVideo, durationMillis = durationSec * 1000L
    )

    @Test
    fun `时长分辨率大小一致的副本成组`() {
        val groups = VideoDuplicatePolicy.groupVideos(
            listOf(video("a", 10_000_000L, 60L), video("b", 10_050_000L, 60L))
        )
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].size)
    }

    @Test
    fun `大小超容差不成组`() {
        val groups = VideoDuplicatePolicy.groupVideos(
            listOf(video("a", 10_000_000L, 60L), video("b", 10_500_000L, 60L))
        )
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `时长秒级相同毫秒级抖动不影响成组`() {
        val a = video("a", 10_000_000L, 60L).copy(durationMillis = 60_400L)
        val b = video("b", 10_000_000L, 60L).copy(durationMillis = 60_900L)
        assertEquals(1, VideoDuplicatePolicy.groupVideos(listOf(a, b)).size)
    }

    @Test
    fun `分辨率不同不成组`() {
        val b = video("b", 10_000_000L, 60L).copy(width = 1280, height = 720)
        assertTrue(VideoDuplicatePolicy.groupVideos(listOf(video("a", 10_000_000L, 60L), b)).isEmpty())
    }

    @Test
    fun `小于 1 MB 与时长未知的都不参与`() {
        val tiny = video("tiny", 500_000L, 60L)
        val noDuration = video("nodur", 10_000_000L, 60L).copy(durationMillis = null)
        val photo = video("photo", 10_000_000L, 60L).copy(isVideo = false)
        assertTrue(
            VideoDuplicatePolicy.groupVideos(
                listOf(tiny, tiny.copy(uri = android.net.Uri.parse("content://test/t2")), noDuration, photo)
            ).isEmpty()
        )
    }

    @Test
    fun `组序按可释放空间降序_savableBytes 保留最大`() {
        val big = listOf(video("a", 10_000_000L, 60L), video("b", 10_050_000L, 60L))
        val small = listOf(video("c", 2_000_000L, 30L), video("d", 2_010_000L, 30L))
        val groups = VideoDuplicatePolicy.groupVideos(big + small)
        assertEquals(2, groups.size)
        assertEquals(10_050_000L, groups[0].maxOf { it.size })
        assertEquals(10_000_000L + 2_000_000L, VideoDuplicatePolicy.savableBytes(groups[0]) + VideoDuplicatePolicy.savableBytes(groups[1]))
    }
}
