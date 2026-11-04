package com.tabula.v3.data.repository

import com.tabula.v3.data.model.Album
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r163：图集默认排序 = 按张数倒序，order/name 只做并列兜底。
 *
 * 这条规则同时管住两个入口：图库首页的手机图集网格、下滑归档时的标签排列。
 * 界面上的「重置标签排序」也是回到这里。
 */
class AlbumDefaultOrderTest {

    private fun album(name: String, count: Int, order: Int) = Album(
        id = name,
        name = name,
        coverImageId = null,
        order = order,
        imageCount = count
    )

    @Test
    fun `张数多的排在前面，即使它的 order 更大`() {
        val sorted = listOf(
            album("zzlqA", count = 1, order = 0),
            album("zzlqBB", count = 5, order = 1),
            album("zzlqCCC", count = 3, order = 2)
        ).sortedWith(AlbumManager.defaultOrderComparator).map { it.name }

        assertEquals(listOf("zzlqBB", "zzlqCCC", "zzlqA"), sorted)
    }

    @Test
    fun `张数并列时按 order 升序`() {
        val sorted = listOf(
            album("zzlqX", count = 2, order = 9),
            album("zzlqY", count = 2, order = 3),
            album("zzlqZ", count = 2, order = 6)
        ).sortedWith(AlbumManager.defaultOrderComparator).map { it.name }

        assertEquals(listOf("zzlqY", "zzlqZ", "zzlqX"), sorted)
    }

    @Test
    fun `张数与 order 都并列时按名称升序，保证多次刷新结果一致`() {
        val sorted = listOf(
            album("zzlqBeta", count = 4, order = 0),
            album("zzlqAlpha", count = 4, order = 0)
        ).sortedWith(AlbumManager.defaultOrderComparator).map { it.name }

        assertEquals(listOf("zzlqAlpha", "zzlqBeta"), sorted)
    }

    @Test
    fun `空图集排在最后`() {
        val sorted = listOf(
            album("zzlqEmpty", count = 0, order = 0),
            album("zzlqOne", count = 1, order = 7)
        ).sortedWith(AlbumManager.defaultOrderComparator).map { it.name }

        assertEquals(listOf("zzlqOne", "zzlqEmpty"), sorted)
    }

    // ===== 手动锁内的顺序（r169 报障：拖完一刷新就弹回） =====

    /**
     * 用户拖出来的顺序 = `reorderAlbums` 写进元数据的 order。锁内必须按它排，
     * 不能再按使用得分 —— 得分只在"有归类记录"时才有值，纯拖动的人 records 是空的，
     * 全员并列 0 分，稳定排序就退化成 bucket 查询顺序（看起来就是"按张数"）。
     */
    @Test
    fun `拖动过的图集按拖出来的顺序排，张数多的不能抢位`() {
        val dragged = listOf(
            album("zzlqA", count = 1, order = 0),
            album("Pictures", count = 1, order = 1),
            album("Camera", count = 1, order = 2),
            album("zzlqCC", count = 3, order = 3),
            album("zzlqBBB", count = 5, order = 4)
        )
        // 刻意打乱输入顺序：结果必须由 order 决定，不能由传入顺序或张数决定。
        val shuffled = listOf(dragged[4], dragged[0], dragged[3], dragged[2], dragged[1])

        val display = AlbumManager.albumsForDisplay(
            shuffled,
            lockedIds = dragged.map { it.id }.toSet()
        ).map { it.name }

        assertEquals(listOf("zzlqA", "Pictures", "Camera", "zzlqCC", "zzlqBBB"), display)
    }

    @Test
    fun `锁内没有 order 的新图集排在锁内末尾而不是插进用户顺序里`() {
        val display = AlbumManager.albumsForDisplay(
            listOf(
                album("zzlqNew", count = 9, order = Int.MAX_VALUE),
                album("zzlqA", count = 1, order = 0),
                album("zzlqB", count = 1, order = 1)
            ),
            lockedIds = setOf("zzlqNew", "zzlqA", "zzlqB")
        ).map { it.name }

        assertEquals(listOf("zzlqA", "zzlqB", "zzlqNew"), display)
    }

    @Test
    fun `没被锁住的图集按张数倒序跟在用户顺序后面`() {
        val display = AlbumManager.albumsForDisplay(
            listOf(
                album("zzlqLocked", count = 1, order = 0),
                album("zzlqBig", count = 8, order = 5),
                album("zzlqSmall", count = 2, order = 6)
            ),
            lockedIds = setOf("zzlqLocked")
        ).map { it.name }

        assertEquals(listOf("zzlqLocked", "zzlqBig", "zzlqSmall"), display)
    }

    @Test
    fun `一把锁都没有时整体回到按张数倒序`() {
        val display = AlbumManager.albumsForDisplay(
            listOf(
                album("zzlqA", count = 1, order = 0),
                album("zzlqBBB", count = 5, order = 4)
            ),
            lockedIds = emptySet()
        ).map { it.name }

        assertEquals(listOf("zzlqBBB", "zzlqA"), display)
    }
}
