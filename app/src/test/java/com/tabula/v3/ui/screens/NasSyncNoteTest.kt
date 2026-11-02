package com.tabula.v3.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 图库「NAS 清单」段头说明文字的格式化规则（r134 抽出）。 */
class NasSyncNoteTest {

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply { set(year, month - 1, day, hour, minute, 0) }.timeInMillis

    @Test fun `今天只写时刻`() {
        val now = millisAt(2026, 11, 3, 10, 0)
        val scanned = millisAt(2026, 11, 3, 7, 58)
        val note = nasSyncNote(scanned, now)
        assertEquals("同步差异 · 07:58 更新", note)
    }

    @Test fun `更早的日期带月日`() {
        val now = millisAt(2026, 11, 3, 10, 0)
        val scanned = millisAt(2026, 11, 1, 22, 5)
        val note = nasSyncNote(scanned, now)
        assertEquals("同步差异 · 11-01 22:05 更新", note)
    }

    @Test fun `跨年也走带日期分支`() {
        val now = millisAt(2026, 1, 1, 0, 30)
        val scanned = millisAt(2025, 12, 31, 23, 10)
        val note = nasSyncNote(scanned, now)
        assertTrue(note.startsWith("同步差异 · 12-31"))
    }

    @Test fun `格式不含年份`() {
        val now = millisAt(2026, 11, 3, 10, 0)
        val scanned = millisAt(2026, 11, 3, 9, 15)
        val note = nasSyncNote(scanned, now)
        assertEquals(false, note.contains("2026"))
    }
}
