package com.tabula.v3.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** r244：双窗共享缩放与删除护栏的红测试。 */
class PairZoomPolicyTest {

    @Test
    fun `缩放钳在 1 到 4 倍且 NaN 回落 1 倍`() {
        assertEquals(1f, PairZoomPolicy.clampScale(0.4f), 0f)
        assertEquals(4f, PairZoomPolicy.clampScale(9f), 0f)
        assertEquals(2.5f, PairZoomPolicy.clampScale(2.5f), 0.001f)
        assertEquals(1f, PairZoomPolicy.clampScale(Float.NaN), 0f)
    }

    @Test
    fun `只有大于 1 倍才算放大态`() {
        assertFalse(PairZoomPolicy.isZoomed(1f))
        assertFalse(PairZoomPolicy.isZoomed(1.005f))
        assertTrue(PairZoomPolicy.isZoomed(1.02f))
        assertTrue(PairZoomPolicy.isZoomed(3f))
    }

    @Test
    fun `未放大时不能平移_放大后按超出量给边界`() {
        assertEquals(0f, PairZoomPolicy.maxPan(1f, 1000f), 0f)
        assertEquals(500f, PairZoomPolicy.maxPan(2f, 1000f), 0.001f)
        assertEquals(1500f, PairZoomPolicy.maxPan(4f, 1000f), 0.001f)
    }

    @Test
    fun `平移被钳在正负边界内`() {
        assertEquals(500f, PairZoomPolicy.clampPan(900f, 2f, 1000f), 0.001f)
        assertEquals(-500f, PairZoomPolicy.clampPan(-900f, 2f, 1000f), 0.001f)
        assertEquals(120f, PairZoomPolicy.clampPan(120f, 2f, 1000f), 0.001f)
        assertEquals(0f, PairZoomPolicy.clampPan(120f, 1f, 1000f), 0f)
        assertEquals(0f, PairZoomPolicy.clampPan(Float.NaN, 2f, 1000f), 0f)
    }

    @Test
    fun `点击落点换成归一化中心且越界钳住`() {
        val c = PairZoomPolicy.centerFromTap(300f, 200f, 1000f, 400f)
        assertEquals(0.3f, c.first, 0.001f)
        assertEquals(0.5f, c.second, 0.001f)
        assertEquals(0.5f to 0.5f, PairZoomPolicy.centerFromTap(5f, 5f, 0f, 0f))
        assertEquals(1f, PairZoomPolicy.centerFromTap(9999f, 0f, 100f, 100f).first, 0f)
    }

    @Test
    fun `点一下放大一档_到 4 倍后回到 1 倍`() {
        assertEquals(2f, PairZoomPolicy.tapStep(1f), 0f)
        assertEquals(3f, PairZoomPolicy.tapStep(2f), 0f)
        assertEquals(4f, PairZoomPolicy.tapStep(3f), 0f)
        assertEquals(1f, PairZoomPolicy.tapStep(4f), 0f)
    }

    @Test
    fun `双指捏合按距离比例累乘且非法比例不改动`() {
        assertEquals(2f, PairZoomPolicy.pinchScale(1f, 2f), 0.001f)
        assertEquals(1.5f, PairZoomPolicy.pinchScale(3f, 0.5f), 0.001f)
        assertEquals(2f, PairZoomPolicy.pinchScale(2f, 0f), 0f)
        assertEquals(2f, PairZoomPolicy.pinchScale(2f, Float.NaN), 0f)
    }

    @Test
    fun `1 倍时上滑超阈值且垂直主导才删`() {
        assertTrue(PairZoomPolicy.shouldDeleteOnSwipe(false, -200f, 0f))
        assertFalse(PairZoomPolicy.shouldDeleteOnSwipe(true, -200f, 0f))
        assertFalse(PairZoomPolicy.shouldDeleteOnSwipe(false, -100f, 0f))
        assertFalse(PairZoomPolicy.shouldDeleteOnSwipe(false, -200f, -300f))
        assertFalse(PairZoomPolicy.shouldDeleteOnSwipe(false, 200f, 0f))
    }

    // r247：1× 水平主导滑切换上/下一组；放大后绝不切；阈值 90px、垂直占优不切。

    @Test
    fun `1 倍时左滑切下一组右滑切上一组`() {
        assertEquals(1, PairZoomPolicy.horizontalSwitch(false, -120f, 0f))
        assertEquals(-1, PairZoomPolicy.horizontalSwitch(false, 120f, 0f))
        assertEquals(0, PairZoomPolicy.horizontalSwitch(false, -80f, 0f))
    }

    @Test
    fun `水平切组_放大后与垂直主导一律不切`() {
        assertEquals(0, PairZoomPolicy.horizontalSwitch(true, -300f, 0f))
        assertEquals(1, PairZoomPolicy.horizontalSwitch(false, -300f, 200f))  // 水平主导：300 > 200
        assertEquals(0, PairZoomPolicy.horizontalSwitch(false, 120f, 200f))
    }
}
