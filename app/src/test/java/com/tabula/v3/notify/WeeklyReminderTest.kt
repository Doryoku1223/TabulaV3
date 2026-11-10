package com.tabula.v3.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r362：克制版周提醒的四个闸门逐个钉死。这条通知打扰的是用户本人，
 * 任何一道闸漏了都是"又来烦我"——默认关 / 有重复才发 / 无权限不发 / 一周最多一条。
 */
class WeeklyReminderTest {

    private val enabled = true
    private val hasDuplicates = true
    private val granted = true
    private val lastWeek = 100L
    private val thisWeek = 101L

    @Test
    fun defaultOffNeverNotifies() {
        assertFalse(WeeklyReminder.shouldNotify(false, hasDuplicates, granted, 0L, thisWeek))
    }

    @Test
    fun noDuplicatesNeverNotifies() {
        assertFalse(WeeklyReminder.shouldNotify(enabled, false, granted, 0L, thisWeek))
    }

    @Test
    fun noPermissionNeverNotifies() {
        assertFalse(WeeklyReminder.shouldNotify(enabled, hasDuplicates, false, 0L, thisWeek))
    }

    @Test
    fun sameWeekNeverRepeats() {
        assertFalse(WeeklyReminder.shouldNotify(enabled, hasDuplicates, granted, thisWeek, thisWeek))
    }

    @Test
    fun nextWeekNotifiesOnce() {
        assertTrue(WeeklyReminder.shouldNotify(enabled, hasDuplicates, granted, lastWeek, thisWeek))
    }

    @Test
    fun firstTimeNotifies() {
        assertTrue(WeeklyReminder.shouldNotify(enabled, hasDuplicates, granted, 0L, thisWeek))
    }

    @Test
    fun allGatesRequiredTogether() {
        // 只缺一道闸（开关）就不发——四闸是 AND 关系，不是打分。
        assertFalse(WeeklyReminder.shouldNotify(false, false, granted, lastWeek, thisWeek))
    }

    @Test
    fun weekIndexIsRollingSevenDays() {
        assertEquals(0L, WeeklyReminder.weekIndexOf(0L))
        assertEquals(1L, WeeklyReminder.weekIndexOf(WeeklyReminder.WEEK_MILLIS))
        assertEquals(2L, WeeklyReminder.weekIndexOf(WeeklyReminder.WEEK_MILLIS * 2 + 1))
        assertEquals(0L, WeeklyReminder.weekIndexOf(-5L))
    }
}
