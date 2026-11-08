package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** r278：宫格右侧月度时间轴的纯逻辑。钉住：月份键、去重降序、跨年文案、跳转索引映射。 */
class MonthTimelinePolicyTest {

    private fun millis(y: Int, mo: Int, d: Int = 15): Long =
        LocalDateTime.of(y, mo, d, 12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `月份键可反解且单调`() {
        val k = MonthTimelinePolicy.monthKey(millis(2026, 11))
        assertEquals(2026, MonthTimelinePolicy.keyToYearMonth(k).year)
        assertEquals(11, MonthTimelinePolicy.keyToYearMonth(k).monthValue)
        assertTrue(MonthTimelinePolicy.monthKey(millis(2026, 11)) > MonthTimelinePolicy.monthKey(millis(2025, 12)))
    }

    @Test
    fun `去重并降序_新到旧`() {
        val times = listOf(
            millis(2026, 11, 8), millis(2026, 11, 2), millis(2026, 10, 1), millis(2025, 12, 25)
        )
        assertEquals(
            listOf(
                MonthTimelinePolicy.monthKey(millis(2026, 11)),
                MonthTimelinePolicy.monthKey(millis(2026, 10)),
                MonthTimelinePolicy.monthKey(millis(2025, 12))
            ),
            MonthTimelinePolicy.distinctMonthsDesc(times)
        )
    }

    @Test
    fun `今年内只写月_跨年带年份`() {
        val k2026_11 = MonthTimelinePolicy.monthKey(millis(2026, 11))
        val k2025_12 = MonthTimelinePolicy.monthKey(millis(2025, 12))
        assertEquals("11月", MonthTimelinePolicy.label(k2026_11, currentYear = 2026))
        assertEquals("2025年12月", MonthTimelinePolicy.label(k2025_12, currentYear = 2026))
    }

    @Test
    fun `跳转索引取每月第一个瓦片_组头占位一起数`() {
        // cells 顺序：11月组头(null)、11月瓦片、10月组头(null)、10月瓦片、10月瓦片
        val cells = listOf<Int?>(
            null, MonthTimelinePolicy.monthKey(millis(2026, 11)),
            null, MonthTimelinePolicy.monthKey(millis(2026, 10)), MonthTimelinePolicy.monthKey(millis(2026, 10))
        )
        val map = MonthTimelinePolicy.firstIndexByMonth(cells)
        assertEquals(1, map[MonthTimelinePolicy.monthKey(millis(2026, 11))])
        assertEquals(3, map[MonthTimelinePolicy.monthKey(millis(2026, 10))])
    }

    @Test
    fun `时间为零或缺失的月份不进轴`() {
        val times = listOf(0L, millis(2026, 11))
        assertEquals(
            listOf(MonthTimelinePolicy.monthKey(millis(2026, 11))),
            MonthTimelinePolicy.distinctMonthsDesc(times)
        )
    }
}
