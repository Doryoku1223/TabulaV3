package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r598：最大 20 张照片的排序纯函数。
 *
 * 钉四条：①视频排除；②size=0 排除；③降序+条数上限；④结果稳定（同 size 按 id 兜底）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TopLargeFilesTest {

    private fun image(id: Long, size: Long, video: Boolean = false) = ImageFile(
        id = id,
        uri = android.net.Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_$id.jpg",
        dateModified = 1_700_000_000_000L + id,
        size = size,
        width = 100,
        height = 100,
        bucketDisplayName = "Camera",
        isVideo = video
    )

    @Test
    fun `视频排除_零字节排除_按大小降序`() {
        val got = topLargeFiles(
            listOf(
                image(1, 100),
                image(2, 5000),
                image(3, 3000, video = true),
                image(4, 0),
                image(5, 8000)
            )
        )
        assertEquals(listOf(5L, 2L, 1L), got.map { it.id })
    }

    @Test
    fun `条数上限生效`() {
        val many = (1..30L).map { image(it, it * 1000) }
        assertEquals(20, topLargeFiles(many).size)
        assertEquals(30000L, topLargeFiles(many).first().size)
    }

    @Test
    fun `空库返回空`() {
        assertTrue(topLargeFiles(emptyList()).isEmpty())
    }

    // ---- r871（P3-05）：视频一档 ----

    @Test
    fun `视频档只收视频_降序_上限`() {
        val many = (1..30L).map { image(it, it * 1000, video = true) } +
            listOf(image(100, 999_000))   // 一张巨大的照片，不许混进视频档
        val got = topLargeVideos(many)
        assertEquals(20, got.size)
        assertTrue("视频档里不许出现照片", got.all { it.isVideo })
        assertEquals("最大的视频应排第一", 30000L, got.first().size)
    }

    @Test
    fun `照片档与视频档互补不重叠`() {
        val all = listOf(
            image(1, 500),
            image(2, 900, video = true),
            image(3, 0),
            image(4, 0, video = true)
        )
        assertEquals(listOf(1L), topLargeFiles(all).map { it.id })
        assertEquals(listOf(2L), topLargeVideos(all).map { it.id })
        assertTrue(topLargeVideos(emptyList()).isEmpty())
    }
}
