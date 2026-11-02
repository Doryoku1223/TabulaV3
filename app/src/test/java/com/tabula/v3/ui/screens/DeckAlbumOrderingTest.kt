package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.RecommendMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 牌堆图集收纳与推荐排序的纯函数（r127 从 DeckScreen 抽出，行为一字未改）。
 * 阈值常量：触发收纳 = 30 个系统图集，"小" ≤ 5 张，收纳比例上限 80%。
 * ImageFile 构造含 Uri.parse，走 Robolectric。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeckAlbumOrderingTest {

    private fun album(id: Long, name: String, count: Int, systemPath: String? = null) =
        Album(id = "$name-$id", name = name, imageCount = count, systemAlbumPath = systemPath)

    private fun system(n: Int) = (1..n).map { album(it.toLong(), "sys$it", 9) }

    // ---- consolidateAlbums ----

    @Test fun `系统图集未达阈值不收纳`() {
        val albums = system(30)
        val (shown, other) = consolidateAlbums(albums, emptySet())
        assertEquals(30, shown.size)
        assertTrue(other.isEmpty())
    }

    @Test fun `超阈值后小相册被收进其他相册`() {
        // 40 个系统相册：10 个小的(≤5张) + 30 个大的
        val albums = (1..10).map { album(it.toLong(), "small$it", 3, "DCIM/small$it") } +
            system(30)
        val (shown, other) = consolidateAlbums(albums, emptySet())
        // 收纳比例 10/40 = 25% ≤ 80%，全部小的收进去
        assertEquals(10, other.size)
        assertEquals(30, shown.size)
        assertTrue(other.all { it.imageCount <= 5 })
    }

    @Test fun `固定相册不被收纳`() {
        val albums = (1..10).map { album(it.toLong(), "small$it", 3, "DCIM/small$it") } +
            system(30)
        val (shown, other) = consolidateAlbums(albums, pinnedNames = setOf("small1", "small2"))
        assertEquals(8, other.size)
        assertTrue(shown.any { it.name == "small1" && it.imageCount == 3 })
        assertFalse(other.any { it.name == "small1" })
    }

    @Test fun `收纳比例超上限时逐步降低门槛`() {
        // 40 个系统相册全是 3 张：小(≤5) = 40 全收 → 比例 100% 超 80% → 降到 ≤4 仍 40 → …
        // 直到 ≤1 仍 40 全收（40/40=100%>80%），smallThreshold 降到 1 后循环退出 → candidates 空 → 全显示
        val albums = (1..40).map { album(it.toLong(), "sys$it", 3, "DCIM/s$it") }
        val (shown, other) = consolidateAlbums(albums, emptySet())
        // 比例上限保护最终放弃收纳：全 40 都直接展示
        assertEquals(40, shown.size)
        assertTrue(other.isEmpty())
    }

    @Test fun `Tabula自建图集不参与收纳判定`() {
        // 35 个系统 + 10 个 Tabula：系统 35 超阈值，但 35 全是 9 张（不小）→ candidates 空 → 全显示
        val albums = system(35) + (1..10).map {
            album(1000L + it, "tab$it", 3, "Pictures/Tabula/tab$it")
        }
        val (shown, other) = consolidateAlbums(albums, emptySet())
        assertEquals(45, shown.size)
        assertTrue(other.isEmpty())
    }

    // ---- orderForCleanupMode ----

    private fun img(id: Long, taken: Long?, size: Long, modified: Long = 100L) = ImageFile(
        id = id, uri = android.net.Uri.parse("content://media/external/images/media/$id"),
        displayName = "i$id", dateModified = modified, size = size, width = 1, height = 1,
        bucketDisplayName = null, dateTaken = taken
    )

    @Test fun `时间倒序取拍摄时间`() {
        val images = listOf(img(1, 300L, 1L), img(2, 500L, 1L), img(3, null, 1L, modified = 400L))
        val ordered = orderForCleanupMode(images, RecommendMode.DATE_DESC, 3)
        assertEquals(listOf(2L, 3L, 1L), ordered.map { it.id }) // null 拍摄时间退回修改时间
    }

    @Test fun `大小升序并截取批大小`() {
        val images = listOf(img(1, null, 30L), img(2, null, 10L), img(3, null, 20L))
        val ordered = orderForCleanupMode(images, RecommendMode.SIZE_ASC, 2)
        assertEquals(listOf(2L, 3L), ordered.map { it.id })
    }
}
