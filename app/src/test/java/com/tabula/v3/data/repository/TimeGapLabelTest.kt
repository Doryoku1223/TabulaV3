package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r576（查重余量②）：当前对的拍摄间隔标签。
 *
 * 钉四档：≤5s 连拍级别 / ≤10 分钟同场景重拍 / ≤24 小时按小时 / 更长按天。
 * 阈值与 metaScore「连拍级别」25 分档同口径（≤5s），不许漂移。
 */
class TimeGapLabelTest {

    private val base = 1_700_000_000_000L

    @Test
    fun `五秒内是连拍级别`() {
        assertEquals("间隔 1.0 秒 · 连拍级别", SimilarPairPolicy.timeGapLabel(base, base + 1_000))
        assertEquals("间隔 5.0 秒 · 连拍级别", SimilarPairPolicy.timeGapLabel(base, base + 5_000))
    }

    @Test
    fun `五秒外进同场景重拍档`() {
        val label = SimilarPairPolicy.timeGapLabel(base, base + 6_000)
        assertTrue(label, label.contains("同场景重拍"))
    }

    @Test
    fun `十分钟档与检测器时间窗同值`() {
        // TIME_WINDOW_MS = 10 分钟：窗内还能进「同场景重拍」，窗外就该按小时算
        assertEquals("间隔 9 分钟 · 同场景重拍", SimilarPairPolicy.timeGapLabel(base, base + 9 * 60_000))
        val outOfWindow = SimilarPairPolicy.timeGapLabel(base, base + 11 * 60_000)
        assertTrue(outOfWindow, outOfWindow.contains("小时") || outOfWindow.contains("天"))
    }

    @Test
    fun `按小时与按天`() {
        assertEquals("间隔 3 小时", SimilarPairPolicy.timeGapLabel(base, base + 3 * 3_600_000L))
        assertEquals("间隔 2 天", SimilarPairPolicy.timeGapLabel(base, base + 2 * 3_600_000L * 24))
    }

    @Test
    fun `pairKindLabel_字节相等为完全相同副本_不等为视觉相似`() {
        assertEquals("完全相同的副本", SimilarPairPolicy.pairKindLabel(1000L, 1000L))
        assertEquals("视觉相似", SimilarPairPolicy.pairKindLabel(1000L, 2000L))
    }

    @Test
    fun `先后顺序不影响标签`() {
        assertEquals(
            SimilarPairPolicy.timeGapLabel(base, base + 2_000),
            SimilarPairPolicy.timeGapLabel(base + 2_000, base)
        )
    }
}
