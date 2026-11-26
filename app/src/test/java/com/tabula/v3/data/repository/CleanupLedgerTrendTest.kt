package com.tabula.v3.data.repository

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P3-03（r869）：最近 N 天序列的纯函数护栏。
 *
 * 钉住：连续性（没有记录的日子要补 0）、升序、区间边界（第 N 天在内、第 N+1 天在外）、跨月/跨年。
 */
class CleanupLedgerTrendTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisOf(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun `empty ledger still yields a continuous zero series`() {
        val points = CleanupLedgerTrend.lastDays(
            days = emptyList(),
            nowMillis = millisOf(2026, 11, 26),
            span = 7,
            zone = zone
        )
        assertEquals(7, points.size)
        assertTrue("没有记录的日子必须是 0，而不是缺失", points.all { it.count == 0L && it.bytes == 0L })
        assertEquals("2026-11-26 的整数键", 20261126, points.last().dayKey)
        assertEquals("最早一天应是 6 天前", 20261120, points.first().dayKey)
    }

    @Test
    fun `series is ascending and today is the last point`() {
        val days = listOf(
            CleanupLedger.Day(20261126, 9, 900),
            CleanupLedger.Day(20261120, 2, 200)
        )
        val points = CleanupLedgerTrend.lastDays(days, millisOf(2026, 11, 26), 7, zone)
        assertEquals(points.sortedBy { it.dayKey }, points)
        assertEquals(9L, points.last().count)
        assertEquals(2L, points.first().count)
    }

    @Test
    fun `records outside the window are ignored`() {
        val days = listOf(
            CleanupLedger.Day(20261119, 100, 1),   // span 7（11-20..11-26）之外的最近一天
            CleanupLedger.Day(20261126, 3, 30)
        )
        val points = CleanupLedgerTrend.lastDays(days, millisOf(2026, 11, 26), 7, zone)
        assertEquals("窗口外的那一天不能挤进来", 7, points.size)
        assertEquals(3L, points.sumOf { it.count })
    }

    @Test
    fun `crossing a month boundary keeps the series correct`() {
        val days = listOf(CleanupLedger.Day(20261031, 5, 50))
        val points = CleanupLedgerTrend.lastDays(days, millisOf(2026, 11, 2), 7, zone)
        assertEquals(7, points.size)
        assertEquals(20261027, points.first().dayKey)
        assertTrue("跨月那一天要在序列里", points.any { it.dayKey == 20261031 && it.count == 5L })
        assertEquals(20261102, points.last().dayKey)
    }

    @Test
    fun `crossing a year boundary keeps the series correct`() {
        val points = CleanupLedgerTrend.lastDays(emptyList(), millisOf(2027, 1, 2), 5, zone)
        assertEquals(
            listOf(20261229, 20261230, 20261231, 20270101, 20270102),
            points.map { it.dayKey }
        )
    }

    @Test
    fun `non positive span yields empty list instead of throwing`() {
        assertTrue(CleanupLedgerTrend.lastDays(emptyList(), millisOf(2026, 11, 26), 0, zone).isEmpty())
        assertTrue(CleanupLedgerTrend.lastDays(emptyList(), millisOf(2026, 11, 26), -3, zone).isEmpty())
    }
}
