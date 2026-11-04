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
}
