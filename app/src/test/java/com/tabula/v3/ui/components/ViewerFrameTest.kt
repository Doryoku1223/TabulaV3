package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r254：画面框边距的算术。这些数字就是"查看器贴不贴边"的唯一事实，
 * 改前手机上是 27px（10dp），用户读作"紧贴屏幕两边"。
 */
class ViewerFrameTest {

    private val phoneWidth = 1080f
    private val phoneDensity = 2.625f   // 420dpi

    @Test
    fun phoneGetsSixteenDpEachSideInsteadOfFivePercent() {
        val max = ViewerFrame.maxWidthPx(phoneWidth, phoneDensity)
        assertEquals(996f, max, 0.5f)                       // 1080 − 2×16dp(42px)
        assertEquals(42f, (phoneWidth - max) / 2f, 0.5f)    // 每侧 42px = 16dp
        assertTrue("必须比改前的 95%（1026）更窄", max < phoneWidth * ViewerFrame.WIDTH_FRACTION)
    }

    /** 宽屏上 5% 本来就比 16dp 宽，仍由比例那条说话 —— 收紧不能把画面挤小。 */
    @Test
    fun wideScreensStillUseTheFractionCap() {
        val max = ViewerFrame.maxWidthPx(2560f, phoneDensity)
        assertEquals(2560f * ViewerFrame.WIDTH_FRACTION, max, 0.5f)
    }

    @Test
    fun neverNegativeOnAbsurdlySmallContainers() {
        assertEquals(0f, ViewerFrame.maxWidthPx(50f, phoneDensity), 0.01f)
    }

    @Test
    fun heightCapUnchangedAtNinetyPercent() {
        assertEquals(2160f, ViewerFrame.maxHeightPx(2400f), 0.5f)
    }
}
