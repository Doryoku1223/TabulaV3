package com.tabula.v3.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r242：固定框 + 同步卷动的几何与手势红测试。
 * 钉死用户三条口径：两张都满宽完整显示 / 横图不卷动竖图才卷动 / 上滑删除不误触卷动。
 */
class PairScrollPolicyTest {

    private val width = 1080f
    private val viewport = 2000f
    private val info = 64f
    private val divider = 1f

    private fun h(w: Int, hgt: Int) = PairScrollPolicy.fullWidthHeight(width, w, hgt)
    private fun total(a: Float, b: Float) = PairScrollPolicy.contentHeight(a, b, info, divider)

    @Test
    fun `满宽高度按显示宽高算且不裁切`() {
        assertEquals(810f, h(4, 3), 0.01f)       // 1080 / (4/3)
        assertEquals(1440f, h(3, 4), 0.01f)     // 1080 / (3/4)
        assertEquals(1080f, h(1, 1), 0.01f)
    }

    @Test
    fun `宽高为 0 或非法时高度返回 0 不产生无穷大`() {
        assertEquals(0f, h(0, 100), 0f)
        assertEquals(0f, h(100, 0), 0f)
        assertEquals(0f, PairScrollPolicy.fullWidthHeight(0f, 4, 3), 0f)
    }

    @Test
    fun `极端长截图钳在 4 倍以内不把整条内容撑爆`() {
        val clamped = PairScrollPolicy.fullWidthHeight(width, 1, 100)
        assertEquals(width * 4f, clamped, 0.01f)
    }

    @Test
    fun `两张横图不卷动`() {
        val land = h(4, 3)
        val t = total(land, land)
        assertEquals(1749f, t, 0.01f)
        assertFalse("横图对能装进一屏，按用户口径不启用同步卷动", PairScrollPolicy.needsScroll(t, viewport))
        assertEquals(0f, PairScrollPolicy.maxScroll(t, viewport), 0.01f)
    }

    @Test
    fun `两张竖图才卷动`() {
        val port = h(3, 4)
        val t = total(port, port)
        assertEquals(3009f, t, 0.01f)
        assertTrue("竖图对装不下，必须同步卷动", PairScrollPolicy.needsScroll(t, viewport))
        assertEquals(1009f, PairScrollPolicy.maxScroll(t, viewport), 0.01f)
    }

    @Test
    fun `一横一竖按几何判定为卷动`() {
        val t = total(h(4, 3), h(3, 4))
        assertTrue(PairScrollPolicy.needsScroll(t, viewport))
    }

    @Test
    fun `scrollY 被钳在负的 maxScroll 到 0 之间`() {
        val t = total(h(3, 4), h(3, 4))
        assertEquals(0f, PairScrollPolicy.clampScroll(200f, t, viewport), 0.01f)
        assertEquals(-1009f, PairScrollPolicy.clampScroll(-5000f, t, viewport), 0.01f)
        assertEquals(-500f, PairScrollPolicy.clampScroll(-500f, t, viewport), 0.01f)
    }

    @Test
    fun `视野中心决定删除目标是第一张还是第二张`() {
        val port = h(3, 4)
        val firstBlock = port + info + divider / 2f
        assertEquals(0, PairScrollPolicy.focusIndex(0f, firstBlock, viewport))
        val t = total(port, port)
        assertEquals(
            1,
            PairScrollPolicy.focusIndex(-PairScrollPolicy.maxScroll(t, viewport), firstBlock, viewport)
        )
    }

    @Test
    fun `横图不卷动时上滑直接是删除手势`() {
        assertTrue(PairScrollPolicy.shouldDelete(scrollable = false, atBottom = false, dragY = -200f, dragX = 0f))
    }

    @Test
    fun `竖图卷动中没到底绝不删除`() {
        assertFalse(
            PairScrollPolicy.shouldDelete(scrollable = true, atBottom = false, dragY = -200f, dragX = 0f)
        )
    }

    @Test
    fun `竖图滚到底再超滚才删除`() {
        assertTrue(
            PairScrollPolicy.shouldDelete(scrollable = true, atBottom = true, dragY = -200f, dragX = 0f)
        )
    }

    @Test
    fun `短距离上滑与横向主导都不触发删除`() {
        assertFalse(PairScrollPolicy.shouldDelete(false, false, -100f, 0f))
        assertFalse(PairScrollPolicy.shouldDelete(false, false, -200f, -300f))
        assertFalse(PairScrollPolicy.shouldDelete(true, true, 200f, 0f))
    }
}
