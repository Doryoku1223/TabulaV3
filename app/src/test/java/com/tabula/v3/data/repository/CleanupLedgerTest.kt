package com.tabula.v3.data.repository

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r594 护栏：「历史累计整理量」的按日账本。
 *
 * 用户拍板 B 要的是「今天/本周/本月各清了多少」。这条链最容易错的地方不是 UI，是**日期边界**：
 * 周一算不算上周、跨年那一周归哪个月、坏行会不会把整份账读崩。全部钉在这里。
 */
class CleanupLedgerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millisOf(y: Int, m: Int, d: Int, hour: Int = 20): Long =
        LocalDate.of(y, m, d).atTime(LocalTime.of(hour, 0)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun parseAndSerializeRoundTrip() {
        val days = listOf(
            CleanupLedger.Day(20261117, 12, 1024),
            CleanupLedger.Day(20261116, 3, 2048)
        )
        assertEquals(days, CleanupLedger.parse(CleanupLedger.serialize(days)))
    }

    @Test
    fun malformedLinesAreDroppedNotFatal() {
        // 合法只剩两条（20261117 与 20261114）；中间三条分别缺字段 / 张数非数字 / 字节非数字。
        val raw = "20261117:12:1024;garbage;20261116:abc:1;20261115:5:xx;20261114:7:70;"
        val parsed = CleanupLedger.parse(raw)
        assertEquals(listOf(20261117, 20261114), parsed.map { it.dayKey })
        assertEquals(7L, parsed[1].count)
        assertEquals(70L, parsed[1].bytes)
    }

    @Test
    fun emptyOrNullIsEmpty() {
        assertTrue(CleanupLedger.parse(null).isEmpty())
        assertTrue(CleanupLedger.parse("").isEmpty())
    }

    @Test
    fun bumpAccumulatesSameDay() {
        val now = millisOf(2026, 11, 17)
        var days = CleanupLedger.bump(emptyList(), now, 5, 500, zone)
        days = CleanupLedger.bump(days, now, 7, 700, zone)
        assertEquals(1, days.size)
        assertEquals(12L, days.first().count)
        assertEquals(1200L, days.first().bytes)
    }

    @Test
    fun bumpInsertsNewDayNewestFirst() {
        val days = CleanupLedger.bump(
            listOf(CleanupLedger.Day(20261116, 1, 1)),
            millisOf(2026, 11, 17), 2, 2, zone
        )
        assertEquals(listOf(20261117, 20261116), days.map { it.dayKey })
    }

    @Test
    fun bumpIgnoresEmptyClean() {
        val before = listOf(CleanupLedger.Day(20261116, 1, 1))
        assertEquals(before, CleanupLedger.bump(before, millisOf(2026, 11, 17), 0, 0, zone))
    }

    @Test
    fun todayWeekMonthWindowsSplitCorrectly() {
        // 2026-11-17 是周二 ⇒ 本周从周一 11-16 起算；11-15 是上周日（不算本周，但算本月）。
        val days = listOf(
            CleanupLedger.Day(20261117, 100, 1000),
            CleanupLedger.Day(20261116, 50, 500),
            CleanupLedger.Day(20261115, 20, 200),
            CleanupLedger.Day(20261031, 5, 50)
        )
        val s = CleanupLedger.summarize(days, millisOf(2026, 11, 17), zone)
        assertEquals(100L, s.todayCount)
        assertEquals(1000L, s.todayBytes)
        assertEquals("本周=周二+周一", 150L, s.weekCount)
        assertEquals("本月=11 月全部（不含 10/31）", 170L, s.monthCount)
        assertEquals(175L, s.recordedCount)
        assertEquals(1750L, s.recordedBytes)
    }

    @Test
    fun mondayCountsAsWeekStartNotLastWeek() {
        // 2026-11-16 恰好是周一：它自己那天必须算进「本周」（previousOrSame 而非 previous）。
        val days = listOf(CleanupLedger.Day(20261116, 9, 90))
        val s = CleanupLedger.summarize(days, millisOf(2026, 11, 16), zone)
        assertEquals(9L, s.todayCount)
        assertEquals(9L, s.weekCount)
    }

    @Test
    fun weekCrossingNewYearStillWorks() {
        // 2026-01-01（周四）所在周从 2025-12-29 起；跨年比较靠 yyyyMMdd 单调性，不该掉数据。
        val days = listOf(
            CleanupLedger.Day(20260101, 3, 30),
            CleanupLedger.Day(20251231, 4, 40),
            CleanupLedger.Day(20251229, 5, 50),
            CleanupLedger.Day(20251228, 6, 60)
        )
        val s = CleanupLedger.summarize(days, millisOf(2026, 1, 1), zone)
        assertEquals(3L, s.todayCount)
        assertEquals("本周跨年应含 12/29–1/1", 12L, s.weekCount)
        assertEquals("本月只有 1 月的", 3L, s.monthCount)
    }

    @Test
    fun ledgerIsTrimmedToMaxDays() {
        val base = (1..CleanupLedger.MAX_DAYS + 20).map {
            CleanupLedger.Day(20260000 + it, 1, 1)
        }
        var days = base
        repeat(20) { i ->
            days = CleanupLedger.bump(days, millisOf(2026, 11, 17), 1, 1, zone)
        }
        // 同一天只占一行，所以这里只验证「不会无限增长」与「最新一天在最前」
        assertTrue(days.size <= CleanupLedger.MAX_DAYS)
        assertEquals(20261117, days.first().dayKey)
    }
}
