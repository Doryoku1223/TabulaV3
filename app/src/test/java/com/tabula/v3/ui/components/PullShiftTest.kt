package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 下拉位移映射。最要紧的一条是**静止时为 0**：
 * 只要有一点点残值，图库页停在那儿就是永远歪一截，而且会跟着每次刷新越攒越多。
 */
class PullShiftTest {

    private val max = 72f * 3f // 随便一个像素量级（216px）

    @Test
    fun `没拉的时候位移是 0`() {
        assertEquals(0f, PullShift.offsetPx(0f, max), 0.001f)
    }

    @Test
    fun `拉满时正好等于上限，不多滑`() {
        assertEquals(max, PullShift.offsetPx(1f, max), 0.001f)
    }

    @Test
    fun `一半进度就滑一半，线性跟手`() {
        assertEquals(max / 2f, PullShift.offsetPx(0.5f, max), 0.001f)
    }

    @Test
    fun `越界的进度被夹住，不会把内容甩出屏幕`() {
        assertEquals(0f, PullShift.offsetPx(-1.5f, max), 0.001f)
        assertEquals(max, PullShift.offsetPx(3f, max), 0.001f)
    }

    @Test
    fun `上限为 0 或负数时不动`() {
        assertEquals(0f, PullShift.offsetPx(1f, 0f), 0.001f)
        assertEquals(0f, PullShift.offsetPx(1f, -50f), 0.001f)
    }

    @Test
    fun `刷新中位移必须归零，不能一直悬在下方`() {
        assertEquals(0f, PullShift.offsetPx(1f, max, refreshing = true), 0.001f)
        assertEquals(0f, PullShift.offsetPx(0.4f, max, refreshing = true), 0.001f)
    }

    @Test
    fun `进度只增不减时位移单调增`() {
        val samples = (0..10).map { PullShift.offsetPx(it / 10f, max) }
        assertEquals(samples.sorted(), samples)
    }
}
