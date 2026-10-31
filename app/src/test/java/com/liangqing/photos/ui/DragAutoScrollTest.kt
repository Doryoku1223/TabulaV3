package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 边缘自动滚动：中间必须纹丝不动，上下边缘给出方向正确、越靠边越快的速度。
 */
class DragAutoScrollTest {

    private fun speed(y: Float) = DragAutoScroll.speedFor(
        y = y,
        viewportHeight = 1000f,
        edgePx = 100f,
        maxPx = 20f
    )

    @Test
    fun middleOfTheScreenNeverScrolls() {
        assertEquals(0f, speed(500f), 0.001f)
        assertEquals("边缘带外 1px 也不能动", 0f, speed(100.1f), 0.001f)
        assertEquals(0f, speed(899.9f), 0.001f)
    }

    @Test
    fun topEdgeScrollsUpAndBottomEdgeScrollsDown() {
        assertTrue(speed(10f) < 0f)
        assertTrue(speed(990f) > 0f)
    }

    @Test
    fun closerToTheEdgeMeansFaster() {
        assertTrue("贴边比刚进边缘带快", speed(1f) < speed(60f))
        assertTrue(speed(999f) > speed(940f))
    }

    @Test
    fun neverExceedsTheCap() {
        val capped = DragAutoScroll.speedFor(y = -500f, viewportHeight = 1000f, edgePx = 100f, maxPx = 20f)
        assertTrue(capped >= -20f)
    }

    @Test
    fun degenerateViewportIsSafe() {
        assertEquals(0f, DragAutoScroll.speedFor(10f, 0f, 100f, 20f), 0.001f)
        assertEquals(0f, DragAutoScroll.speedFor(10f, 1000f, 0f, 20f), 0.001f)
    }
}
