package com.tabula.v3.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r945：详情抽屉给画面的让位高度。
 *
 * 缺陷背景：`ViewerInfoSheetHeight = 380.dp` 是固定估价，横屏视频全屏（视口约 411dp）时
 * 让完再扣控制条预留 52dp，画面高度归零（视频整块消失）。
 */
class ViewerInfoSheetReserveTest {

    @Test
    fun `竖屏 891dp 仍取偏好值 380，观感与修复前一致`() {
        assertEquals(380.dp, ViewerInfoSheetReserve.of(891.dp))
    }

    @Test
    fun `横屏 411dp 按 45 百分比封顶，不再把画面挤成 0`() {
        val reserved = ViewerInfoSheetReserve.of(411.dp)
        assertEquals(411.dp * 0.45f, reserved)
        // 画面剩余：视口 − 让位 − 控制条预留 52dp，必须为正
        val leftForVideo = 411.dp - reserved - 52.dp
        assert(leftForVideo > 0.dp) { "横屏画面剩余高度必须 > 0，实际 $leftForVideo" }
    }

    @Test
    fun `极小视口按比例缩，不出现负值`() {
        assertEquals(45.dp, ViewerInfoSheetReserve.of(100.dp))
        assertEquals(0.dp, ViewerInfoSheetReserve.of(0.dp))
    }

    @Test
    fun `偏好值小于上限时保持偏好值`() {
        assertEquals(120.dp, ViewerInfoSheetReserve.of(891.dp, preferred = 120.dp))
    }
}
