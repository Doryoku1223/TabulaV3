package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** r303：滚动条进度映射（顶部 0 → 底部 1，行内偏移参与计算）。 */
class ScrollbarProgressTest {

    @Test
    fun `顶部返回 0`() {
        assertEquals(0f, ScrollbarProgress.fraction(0, 0, 100, 50, 5), 0.0001f)
    }

    @Test
    fun `滚到底恰好 1`() {
        // total 50、可见 5 ⇒ 可滚动 45 项；第一可见项 = 45 就是到底。
        assertEquals(1f, ScrollbarProgress.fraction(45, 0, 100, 50, 5), 0.0001f)
    }

    @Test
    fun `行内偏移参与计算`() {
        // 第 0 项滚出半行 ⇒ 0.5/45
        assertEquals(0.5f / 45f, ScrollbarProgress.fraction(0, 50, 100, 50, 5), 0.0001f)
        // 第 9 项 + 半行 ⇒ 9.5/45
        assertEquals(9.5f / 45f, ScrollbarProgress.fraction(9, 50, 100, 50, 5), 0.0001f)
    }

    @Test
    fun `单调不减`() {
        var last = -1f
        for (i in 0..45) {
            val f = ScrollbarProgress.fraction(i, 0, 100, 50, 5)
            assertEquals(true, f >= last)
            last = f
        }
    }

    @Test
    fun `内容一屏放得下返回 0`() {
        assertEquals(0f, ScrollbarProgress.fraction(0, 0, 100, 5, 5), 0.0001f)
        assertEquals(0f, ScrollbarProgress.fraction(0, 0, 100, 3, 5), 0.0001f)
    }

    @Test
    fun `没有行高时忽略行内偏移`() {
        assertEquals(9f / 45f, ScrollbarProgress.fraction(9, 700, 0, 50, 5), 0.0001f)
    }

    @Test
    fun `空数据与超范围都不崩`() {
        assertEquals(0f, ScrollbarProgress.fraction(0, 0, 0, 0, 0), 0.0001f)
        assertEquals(1f, ScrollbarProgress.fraction(999, 0, 100, 50, 5), 0.0001f)
        assertEquals(0f, ScrollbarProgress.fraction(-3, 0, 100, 50, 5), 0.0001f)
    }
}
