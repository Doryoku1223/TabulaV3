package com.tabula.v3.ui.screens

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 回收站分组排布。最要紧的一条是**守恒**：分组只是换种摆法，
 * 少一张就是"照片在回收站里凭空消失"。
 */
@RunWith(RobolectricTestRunner::class)
class RecycleGroupingTest {

    private fun image(name: String, album: String?, deletedAt: Long) = ImageFile(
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

    private val shots = listOf(
        image("a.jpg", "Camera", 30L),
        image("b.jpg", "WeChat", 10L),
        image("c.jpg", "Camera", 50L),
        image("d.jpg", null, 20L)
    )

    private fun tiles(cells: List<RecycleCell>) = cells.filterIsInstance<RecycleCell.Tile>().map { it.image.displayName }
    private fun headers(cells: List<RecycleCell>) = cells.filterIsInstance<RecycleCell.Header>()

    @Test
    fun `不分组时只有照片，按删除时间倒序`() {
        val cells = RecycleGrouping.cells(shots, groupByAlbum = false, sortDescending = true)

        assertEquals(listOf("c.jpg", "a.jpg", "d.jpg", "b.jpg"), tiles(cells))
        assertEquals(0, headers(cells).size)
    }

    @Test
    fun `分组时每组一个标题，计数正确`() {
        val cells = RecycleGrouping.cells(shots, groupByAlbum = true, sortDescending = true)

        assertEquals(
            listOf("Camera" to 2, "未分类" to 1, "WeChat" to 1),
            headers(cells).map { it.album to it.count }
        )
    }

    @Test
    fun `降序时最近删过东西的组排前面，哪怕字母序靠后`() {
        // WeChat 只有 10L，Camera 有 50L：按字母 WeChat 会抢在前面，但用户刚删的在 Camera。
        val cells = RecycleGrouping.cells(shots, groupByAlbum = true, sortDescending = true)

        assertEquals("Camera", headers(cells).first().album)
    }

    @Test
    fun `升序时最早删的组排前面`() {
        val cells = RecycleGrouping.cells(shots, groupByAlbum = true, sortDescending = false)

        assertEquals("WeChat", headers(cells).first().album)
        // 组间与组内同向：升序 = 最早删的组在前，组内也是最早删的在前。
        assertEquals(listOf("b.jpg", "d.jpg", "a.jpg", "c.jpg"), tiles(cells))
    }

    @Test
    fun `拿不到相册名的归进未分类，一张都不能丢`() {
        val cells = RecycleGrouping.cells(shots, groupByAlbum = true, sortDescending = true)

        assertEquals(shots.size, tiles(cells).size)
        assertEquals(shots.map { it.displayName }.toSet(), tiles(cells).toSet())
        assertEquals(1, headers(cells).count { it.album == RecycleGrouping.UNGROUPED })
    }

    @Test
    fun `空白相册名也算未分类`() {
        val withBlank = listOf(image("e.jpg", "   ", 9L))

        val cells = RecycleGrouping.cells(withBlank, groupByAlbum = true, sortDescending = true)

        assertEquals(RecycleGrouping.UNGROUPED, headers(cells).single().album)
    }
}
