package com.tabula.v3.ui.screens

import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 清空弹窗的分相册明细。最要紧的是**守恒**：明细里各项加起来必须等于回收站总项数，
 * 否则用户在按下"清空"前看到的就是假账。
 */
@RunWith(RobolectricTestRunner::class)
class RecycleClearSummaryTest {

    private fun image(name: String, album: String?, deletedAt: Long = 1L) = ImageFile(
        id = name.hashCode().toLong(),
        uri = Uri.parse("content://media/external/images/media/${name.hashCode()}"),
        displayName = name,
        dateModified = deletedAt,
        size = 1000L,
        width = 100,
        height = 100,
        bucketDisplayName = album,
        deletedAt = deletedAt
    )

    private fun total(summary: RecycleClearSummary.Summary) =
        summary.shown.sumOf { it.count } + summary.restCount

    @Test
    fun `按项数降序，同数量按相册名升序`() {
        val images = listOf(
            image("a", "WeChat"),
            image("b", "Camera"),
            image("c", "Camera"),
            image("d", "Screenshots")
        )

        val summary = RecycleClearSummary.summarize(images)

        assertEquals(
            listOf("Camera" to 2, "Screenshots" to 1, "WeChat" to 1),
            summary.shown.map { it.album to it.count }
        )
        assertEquals(0, summary.restAlbums)
    }

    @Test
    fun `相册数等于上限时全部列完，不折叠`() {
        val images = listOf(image("a", "A"), image("b", "B"), image("c", "C"))

        val summary = RecycleClearSummary.summarize(images, maxLines = 3)

        assertEquals(3, summary.shown.size)
        assertEquals(0, summary.restAlbums)
        assertEquals(3, RecycleClearSummary.lines(images, maxLines = 3).size)
    }

    @Test
    fun `超过上限时最后一行折叠剩余，总项数守恒`() {
        val images = listOf(
            image("a", "A"), image("a2", "A"), image("a3", "A"),
            image("b", "B"), image("b2", "B"),
            image("c", "C"),
            image("d", "D"), image("d2", "D")
        )

        val summary = RecycleClearSummary.summarize(images, maxLines = 3)

        assertEquals(listOf("A" to 3, "B" to 2), summary.shown.map { it.album to it.count })
        assertEquals(2, summary.restAlbums)
        assertEquals(3, summary.restCount)
        assertEquals(images.size, total(summary))
    }

    @Test
    fun `行数不超过上限`() {
        val images = (1..10).map { image("p$it", "album-$it") }

        val lines = RecycleClearSummary.lines(images, maxLines = 3)

        assertEquals(3, lines.size)
        assertTrue(lines.last().startsWith("另有 8 个相册"))
    }

    @Test
    fun `空列表没有明细行`() {
        assertEquals(emptyList<String>(), RecycleClearSummary.lines(emptyList()))
        assertEquals(0, RecycleClearSummary.summarize(emptyList()).shown.size)
    }

    @Test
    fun `拿不到相册名的归进未分类`() {
        val lines = RecycleClearSummary.lines(listOf(image("a", null), image("b", "  ")))

        assertEquals(listOf("未分类 · 2 项"), lines)
    }

    @Test
    fun `同一相册的多张合并成一行`() {
        val images = listOf(image("a", "Camera"), image("b", "Camera"), image("c", "Camera"))

        assertEquals(listOf("Camera · 3 项"), RecycleClearSummary.lines(images))
    }

    @Test
    fun `上限为 1 时只留折叠行，项数仍守恒`() {
        val images = listOf(image("a", "A"), image("b", "B"), image("c", "C"))

        val summary = RecycleClearSummary.summarize(images, maxLines = 1)

        assertTrue(summary.shown.isEmpty())
        assertEquals(3, summary.restAlbums)
        assertEquals(3, total(summary))
    }
}
