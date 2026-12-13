package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r975：统计页「变化量」的涨跌一对色。
 *
 * 和 [LqSurfaceToneTest] 一个道理：两值逐位搬自 `StatisticsScreen` 的原字面量，
 * 页面里 12 处消费者共用它们 —— 改一档就是整页一起变，所以改这里必须同时改测试。
 */
class LqTrendToneTest {

    @Test
    fun `涨是 FF6B6B`() {
        assertEquals(Color(0xFFFF6B6B), LqTrendTone.Up)
    }

    @Test
    fun `跌是 51CF66`() {
        assertEquals(Color(0xFF51CF66), LqTrendTone.Down)
    }

    /** 涨色与 [LqViewerTone.Danger] 目前同值，但**不是同一个令牌**：
     * 合并会让「调查看器危险色」顺手改掉统计页的趋势色。这条只钉「同值」这一事实，
     * 谁改了其中一个，两条测试会一起红，逼迫先想清楚是调趋势还是调查看器。
     */
    @Test
    fun `涨色与查看器危险色同值`() {
        assertEquals(LqViewerTone.Danger, LqTrendTone.Up)
    }
}
