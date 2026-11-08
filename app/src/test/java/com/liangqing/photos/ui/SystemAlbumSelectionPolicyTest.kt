package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemAlbumSelectionPolicyTest {

    @Test
    fun `点选在加选与取消之间切换，取消到空集仍停在空集`() {
        val added = SystemAlbumSelectionPolicy.toggle(emptySet(), "a")
        assertEquals(setOf("a"), added)
        assertEquals(emptySet<String>(), SystemAlbumSelectionPolicy.toggle(added, "a"))
        assertEquals(setOf("a", "b"), SystemAlbumSelectionPolicy.toggle(added, "b"))
    }

    @Test
    fun `全选只覆盖当前可见结果，再点一次取消全选`() {
        val visible = listOf("a", "b", "c")
        assertEquals(visible.toSet(), SystemAlbumSelectionPolicy.toggleAll(setOf("a"), visible))
        assertEquals(emptySet<String>(), SystemAlbumSelectionPolicy.toggleAll(visible.toSet(), visible))
        // 可见结果为空时不把「所有项都在选区里」当成全选态。
        assertEquals(emptySet<String>(), SystemAlbumSelectionPolicy.toggleAll(setOf("a"), emptyList()))
    }

    @Test
    fun `筛选收窄后裁掉已不可见的勾选`() {
        val selected = setOf("a", "gone", "c")
        assertEquals(setOf("a", "c"), SystemAlbumSelectionPolicy.pruneToVisible(selected, listOf("c", "a")))
    }

    @Test
    fun `批量动作按可见顺序输出，不混入不可见项`() {
        assertEquals(
            listOf("b", "a"),
            SystemAlbumSelectionPolicy.orderedKeys(setOf("a", "b", "gone"), listOf("b", "x", "a"))
        )
    }

    @Test
    fun `列表副标题与手机图集页同一套大小与日期口径`() {
        val millis = java.time.LocalDate.of(2026, 11, 8)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("414 B · 2026-11-08", SystemAlbumSelectionPolicy.subtitle(414L, millis))
    }

    @Test
    fun `时间未知时如实写明而不是拿今天顶替`() {
        assertEquals("2 KB · 时间未知", SystemAlbumSelectionPolicy.subtitle(2048L, null))
    }

    @Test
    fun `批量动作条只在多选且选区非空时出现`() {
        assertTrue(SystemAlbumSelectionPolicy.showBulkBar(true, 2))
        assertFalse(SystemAlbumSelectionPolicy.showBulkBar(true, 0))
        assertFalse(SystemAlbumSelectionPolicy.showBulkBar(false, 2))
    }
}
