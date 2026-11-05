package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r200 ④：后台周期扫描的「允许时段」判定。
 *
 * WorkManager 的 Constraints 只能管充电/网络，管不了「晚上才跑」，所以时段要在 Worker 启动时
 * 自己判一次。跨午夜（22→8）是最容易写反的一支，必须钉住。
 */
class NasSchedulePolicyTest {

    private fun schedule(
        enabled: Boolean = true,
        startHour: Int = 0,
        endHour: Int = 0
    ) = NasSchedule(enabled = enabled, startHour = startHour, endHour = endHour)

    @Test
    fun `首尾相同视为全天 任何小时都允许`() {
        for (hour in 0..23) {
            assertTrue("全天不该拦住 $hour 点", NasSchedulePolicy.isWithinWindow(hour, 0, 0))
            assertTrue(NasSchedulePolicy.isWithinWindow(hour, 8, 8))
        }
    }

    @Test
    fun `白天窗口 8 到 22 含头不含尾`() {
        assertTrue(NasSchedulePolicy.isWithinWindow(8, 8, 22))
        assertTrue(NasSchedulePolicy.isWithinWindow(21, 8, 22))
        assertFalse(NasSchedulePolicy.isWithinWindow(7, 8, 22))
        assertFalse(NasSchedulePolicy.isWithinWindow(22, 8, 22))
        assertFalse(NasSchedulePolicy.isWithinWindow(23, 8, 22))
    }

    @Test
    fun `跨午夜窗口 22 到 8 是两段并集`() {
        assertTrue(NasSchedulePolicy.isWithinWindow(22, 22, 8))
        assertTrue(NasSchedulePolicy.isWithinWindow(23, 22, 8))
        assertTrue(NasSchedulePolicy.isWithinWindow(0, 22, 8))
        assertTrue(NasSchedulePolicy.isWithinWindow(7, 22, 8))
        assertFalse(NasSchedulePolicy.isWithinWindow(8, 22, 8))
        assertFalse(NasSchedulePolicy.isWithinWindow(12, 22, 8))
        assertFalse(NasSchedulePolicy.isWithinWindow(21, 22, 8))
    }

    @Test
    fun `总开关关掉时窗口内也不跑`() {
        assertFalse(NasSchedulePolicy.shouldRunAt(schedule(enabled = false), 3))
        assertTrue(NasSchedulePolicy.shouldRunAt(schedule(enabled = true), 3))
    }

    @Test
    fun `窗口外不该触发扫描`() {
        assertFalse(NasSchedulePolicy.shouldRunAt(schedule(startHour = 22, endHour = 8), 12))
        assertTrue(NasSchedulePolicy.shouldRunAt(schedule(startHour = 22, endHour = 8), 23))
    }

    @Test
    fun `窗口与周期标签`() {
        assertEquals("全天", NasSchedulePolicy.windowLabel(0, 0))
        assertEquals("08:00–22:00", NasSchedulePolicy.windowLabel(8, 22))
        assertEquals("22:00–08:00", NasSchedulePolicy.windowLabel(22, 8))
        assertEquals("每 12 小时", NasSchedulePolicy.periodLabel(12))
    }

    @Test
    fun `周期只认预设值 防止 WorkManager 低于 15 分钟下限`() {
        assertTrue(NasSchedulePolicy.isValidPeriodHours(6))
        assertTrue(NasSchedulePolicy.isValidPeriodHours(12))
        assertTrue(NasSchedulePolicy.isValidPeriodHours(24))
        assertFalse(NasSchedulePolicy.isValidPeriodHours(0))
        assertFalse(NasSchedulePolicy.isValidPeriodHours(-1))
        assertFalse(NasSchedulePolicy.isValidPeriodHours(7))
    }
}
