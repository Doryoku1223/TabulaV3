package com.tabula.v3.ui.components

import com.tabula.v3.data.model.Album
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r935：图库瓦片拖拽落点的纯函数。
 *
 * 这条路径以前只能靠手指在模拟器上试 —— 现在把「按下标搬」换成「按 id 搬」，
 * 边界（列表在拖动中变短、被拖的相册没了、目标越界）都能在 JVM 上钉住。
 */
class AlbumDropReorderTest {

    private fun albums(vararg ids: String) = ids.map { Album(id = it, name = it) }

    @Test
    fun `往后搬一格`() {
        val order = albumOrderAfterDrop(albums("a", "b", "c"), "a", 1)
        assertEquals(listOf("b", "a", "c"), order)
    }

    @Test
    fun `搬到最后一位`() {
        val order = albumOrderAfterDrop(albums("a", "b", "c"), "a", 2)
        assertEquals(listOf("b", "c", "a"), order)
    }

    @Test
    fun `搬回第一位`() {
        val order = albumOrderAfterDrop(albums("a", "b", "c"), "c", 0)
        assertEquals(listOf("c", "a", "b"), order)
    }

    @Test
    fun `落在自己身上算没动`() {
        assertNull(albumOrderAfterDrop(albums("a", "b", "c"), "b", 1))
    }

    @Test
    fun `被拖的相册已经不在列表里`() {
        // 长按之后、松手之前外部刷新把这张相册删了
        assertNull(albumOrderAfterDrop(albums("a", "c"), "b", 1))
    }

    @Test
    fun `目标位越界就夹到末尾`() {
        // 拖动中列表变短，落点仍然按当前列表长度收口，不能越界
        assertEquals(listOf("b", "c", "a"), albumOrderAfterDrop(albums("a", "b", "c"), "a", 9))
    }

    @Test
    fun `目标位是负数就夹到开头`() {
        assertEquals(listOf("c", "a", "b"), albumOrderAfterDrop(albums("a", "b", "c"), "c", -1))
    }

    @Test
    fun `只有一张相册时不动`() {
        assertNull(albumOrderAfterDrop(albums("a"), "a", 0))
    }
}
