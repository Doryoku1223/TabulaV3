package com.tabula.v3.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * r203：时间日历页纯逻辑。重点钉住三件容易错的事：
 * 月历格子的上/下月占位、范围起止毫秒的当天边界、按 dateModified 聚合不能串月。
 */
class CalendarRangePolicyTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun item(year: Int, month: Int, day: Int, uri: String, hour: Int = 12) =
        CalendarRangePolicy.TimeItem(at(year, month, day, hour), uri)

    private fun fields(millis: Long): List<Int> =
        Calendar.getInstance().apply { timeInMillis = millis }.let {
            listOf(
                it.get(Calendar.YEAR), it.get(Calendar.MONTH) + 1,
                it.get(Calendar.DAY_OF_MONTH), it.get(Calendar.HOUR_OF_DAY),
                it.get(Calendar.MINUTE), it.get(Calendar.SECOND), it.get(Calendar.MILLISECOND)
            )
        }

    @Test fun `月历42格_2026年11月从周日开始_首格就是1号`() {
        val cells = CalendarRangePolicy.cells(2026, 11)
        assertEquals(42, cells.size)
        assertEquals(CalendarRangePolicy.DayCell(1, true), cells[0])
        assertEquals(CalendarRangePolicy.DayCell(30, true), cells[29])
        assertEquals(CalendarRangePolicy.DayCell(1, false), cells[30])
        assertFalse("下月占位不可选", cells.last().inMonth)
    }

    @Test fun `月历42格_2026年12月从周二开始_前两格是上月尾`() {
        val cells = CalendarRangePolicy.cells(2026, 12)
        assertEquals(CalendarRangePolicy.DayCell(29, false), cells[0])
        assertEquals(CalendarRangePolicy.DayCell(30, false), cells[1])
        assertEquals(CalendarRangePolicy.DayCell(1, true), cells[2])
    }

    @Test fun `闰年二月29天_平年二月28天`() {
        assertEquals(29, CalendarRangePolicy.daysInMonth(2024, 2))
        assertEquals(28, CalendarRangePolicy.daysInMonth(2026, 2))
        assertEquals(31, CalendarRangePolicy.daysInMonth(2026, 12))
    }

    @Test fun `当天起止毫秒_正好差一天减一毫秒`() {
        val start = CalendarRangePolicy.dayStartMillis(2026, 11, 5)
        val end = CalendarRangePolicy.dayEndMillis(2026, 11, 5)
        assertEquals(listOf(2026, 11, 5, 0, 0, 0, 0), fields(start))
        assertEquals(listOf(2026, 11, 5, 23, 59, 59, 999), fields(end))
        assertEquals(86_399_999L, end - start)
    }

    @Test fun `范围起止_起于首日零点_止于末日末刻`() {
        val (start, end) = CalendarRangePolicy.rangeMillis(
            CalendarRangePolicy.Selection(2026, 11, 7, 3) // 反方向拖动也要归正
        )
        assertEquals(listOf(2026, 11, 3, 0, 0, 0, 0), fields(start))
        assertEquals(listOf(2026, 11, 7, 23, 59, 59, 999), fields(end))
    }

    @Test fun `按天聚合_只数目标年月_封面取当天第一张`() {
        val items = listOf(
            item(2026, 11, 5, "uri-a", 8),
            item(2026, 11, 5, "uri-b", 20),
            item(2026, 11, 3, "uri-c"),
            item(2026, 10, 31, "uri-prev"),
            item(2026, 12, 1, "uri-next")
        )
        val map = CalendarRangePolicy.summarize(items, 2026, 11)
        assertEquals(2, map.size)
        assertEquals(2, map[5]?.count)
        assertEquals("uri-a", map[5]?.coverUri)
        assertEquals(1, map[3]?.count)
        assertNull("上月那天不该出现在11月", map[31])
        assertNull("没照片的日子不建条目", map[4])
    }

    @Test fun `范围内张数_无照片的天算0`() {
        val items = listOf(
            item(2026, 11, 3, "uri-3"),
            item(2026, 11, 5, "uri-5a"),
            item(2026, 11, 5, "uri-5b"),
            item(2026, 11, 7, "uri-7")
        )
        val map = CalendarRangePolicy.summarize(items, 2026, 11)
        assertEquals(4, CalendarRangePolicy.totalInRange(map, 3, 7))
        assertEquals(3, CalendarRangePolicy.totalInRange(map, 3, 5))
        assertEquals(0, CalendarRangePolicy.totalInRange(map, 8, 9))
    }

    @Test fun `范围文案_单天不带破折号_跨天带`() {
        assertEquals("11/5", CalendarRangePolicy.formatRange(CalendarRangePolicy.Selection(2026, 11, 5, 5)))
        assertEquals("11/3 – 11/7", CalendarRangePolicy.formatRange(CalendarRangePolicy.Selection(2026, 11, 3, 7)))
    }

    @Test fun `从scope毫秒反推chip文案`() {
        val sel = CalendarRangePolicy.Selection(2026, 11, 3, 7)
        val (start, end) = CalendarRangePolicy.rangeMillis(sel)
        assertEquals("11/3 – 11/7", CalendarRangePolicy.formatRangeFromMillis(start, end))
        assertNull("没选过范围", CalendarRangePolicy.formatRangeFromMillis(0L, end))
        assertNull("起止颠倒", CalendarRangePolicy.formatRangeFromMillis(end, start - 1))
    }

    @Test fun `记住上次_编解码往返`() {
        val sel = CalendarRangePolicy.Selection(2026, 11, 7, 3)
        val decoded = CalendarRangePolicy.decode(CalendarRangePolicy.encode(sel))
        assertEquals(sel, decoded)
        assertEquals(3, decoded!!.lo)
        assertEquals(7, decoded.hi)
    }

    @Test fun `记住上次_坏数据一律当没存过`() {
        assertNull(CalendarRangePolicy.decode(null))
        assertNull(CalendarRangePolicy.decode(""))
        assertNull(CalendarRangePolicy.decode("2026|11|3"))
        assertNull(CalendarRangePolicy.decode("a|b|c|d"))
        assertNull(CalendarRangePolicy.decode("2026|13|3|7"))
        assertNull(CalendarRangePolicy.decode("2026|2|30|31"))
    }

    @Test fun `切月份_跨年正确`() {
        assertEquals(2026 to 11, CalendarRangePolicy.moveMonth(2026, 12, -1))
        assertEquals(2027 to 1, CalendarRangePolicy.moveMonth(2026, 12, 1))
        assertEquals(2025 to 12, CalendarRangePolicy.moveMonth(2026, 1, -1))
    }

    @Test fun `范围毫秒能直接被CleanupScopeFilter的RANGE用`() {
        val (start, end) = CalendarRangePolicy.rangeMillis(
            CalendarRangePolicy.Selection(2026, 11, 5, 5)
        )
        val inRange = at(2026, 11, 5, 23)
        val outRange = at(2026, 11, 6, 0)
        assertTrue(inRange in start..end)
        assertFalse(outRange in start..end)
    }
}
