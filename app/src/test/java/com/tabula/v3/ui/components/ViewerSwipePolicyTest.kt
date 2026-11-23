package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 查看器处置手势的纯判定。
 *
 * r745：原来那组「本机页只认本机回调 / 远端页只认远端回调」的用例已删 ——
 * 查看器合并成一条列表 + 一套回调后，这个分叉不存在了（守卫见 ViewerPipelineUnificationTest）。
 */
class ViewerSwipePolicyTest {

    @Test fun `拖动跟手带阻尼且方向一致`() {
        assertEquals(35f, ViewerSwipePolicy.dragOffset(100f), 0.001f)
        assertEquals(-35f, ViewerSwipePolicy.dragOffset(-100f), 0.001f)
        assertEquals(0f, ViewerSwipePolicy.dragOffset(0f), 0.001f)
    }

    @Test fun `拖动缩放最多缩8且不会小于092`() {
        assertEquals(1f, ViewerSwipePolicy.dragScale(0f), 0.001f)
        assertEquals(0.92f, ViewerSwipePolicy.dragScale(180f), 0.001f)
        assertEquals(0.92f, ViewerSwipePolicy.dragScale(900f), 0.001f)
    }

    @Test fun `删除向上飞得远_归类向下让位一点`() {
        val h = 2000f
        val del = ViewerSwipePolicy.flingOffset(h, true)
        val cls = ViewerSwipePolicy.flingOffset(h, false)
        assertTrue("删除应向上", del < 0f)
        assertTrue("归类应向下", cls > 0f)
        assertTrue("归类幅度应小于删除", kotlin.math.abs(cls) < kotlin.math.abs(del))
        assertEquals(-1500f, del, 0.001f)
        assertEquals(900f, cls, 0.001f)
    }

    @Test fun `没过阈值不处置_过了才处置`() {
        assertFalse(ViewerSwipePolicy.shouldAct(179f, 0f))
        assertFalse(ViewerSwipePolicy.shouldAct(-179f, 0f))
        assertTrue(ViewerSwipePolicy.shouldAct(181f, 0f))
        assertTrue(ViewerSwipePolicy.shouldAct(-181f, 0f))
    }

    @Test fun `横向主导的拖动不能当成删除或归类`() {
        assertFalse(ViewerSwipePolicy.shouldAct(200f, 300f))
        assertFalse(ViewerSwipePolicy.shouldAct(-200f, 180f))
        assertTrue(ViewerSwipePolicy.shouldAct(200f, 100f))
    }

    // r304：远端页在查看器里处置完最后一项时，列表会变空 ——
    // 旧写法 initialIndex.coerceIn(0, total - 1) 在 total = 0 时是 coerceIn(0, -1)，
    // 空区间直接抛 IllegalArgumentException（崩溃）。这条钉住「空列表给 0，不崩」。
    @Test fun `空列表的初始页回 0 而不是抛异常`() {
        assertEquals(0, ViewerSwipePolicy.initialPage(0, 0))
        assertEquals(0, ViewerSwipePolicy.initialPage(3, 0))
    }

    @Test fun `初始页越界要夹回合法区间`() {
        assertEquals(0, ViewerSwipePolicy.initialPage(-1, 5))
        assertEquals(4, ViewerSwipePolicy.initialPage(9, 5))
        assertEquals(2, ViewerSwipePolicy.initialPage(2, 5))
    }
}
