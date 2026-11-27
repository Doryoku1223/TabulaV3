package com.tabula.v3.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/**
 * r749：统一展示时间格式，输出必须与收口前逐字一致。
 *
 * 用固定时区/Locale，避免 CI 与真机 default 不同导致假红。
 */
class LqDateFormatTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val millis = 1_793_518_200_000L // 2026-11-01 07:30 UTC

    @Test
    fun `full keeps seconds and US locale`() {
        assertEquals("2026-11-01 07:30:00", LqDateFormat.full(millis, Locale.US, utc))
    }

    @Test
    fun `date time keeps minutes`() {
        assertEquals("2026-11-01 07:30", LqDateFormat.dateTime(millis, Locale.US, utc))
    }

    @Test
    fun `short date time drops the year`() {
        assertEquals("11-01 07:30", LqDateFormat.shortDateTime(millis, Locale.US, utc))
    }

    @Test
    fun `time is clock only`() {
        assertEquals("07:30", LqDateFormat.time(millis, Locale.US, utc))
    }

    @Test
    fun `chinese day matches collection header`() {
        // 显式传 locale：2026-11-27 起该函数跟随 locale，不能再依赖机器默认值
        //（本类注释已写明「避免 CI 与真机 default 不同导致假红」）。
        assertEquals(
            "2026年11月1日",
            LqDateFormat.chineseDay(millis, ZoneId.of("UTC"), Locale.CHINA)
        )
        // 英文环境原来会显示「2026年11月1日」；现在必须是英文语序。
        assertEquals(
            "Nov 1, 2026",
            LqDateFormat.chineseDay(millis, ZoneId.of("UTC"), Locale.US)
        )
    }

    @Test
    fun `unknown day stays explicit`() {
        // task: i18n-18 —— 未知文案改由调用方传入（生产取 R.string.i18n_collection_time_unknown）。
        // 断言的仍是同一句中文，只是作为入参显式给到；格式输出口径未变。
        assertEquals("时间未知", LqDateFormat.isoDayOrUnknown(null, "时间未知"))
        assertEquals(
            "2026-11-01",
            LqDateFormat.isoDayOrUnknown(millis, "时间未知", ZoneId.of("UTC"))
        )
    }

    @Test
    fun `month year matches old top bar including oversized year`() {
        assertEquals("2026 Nov", LqDateFormat.monthYear(millis, utc))
        // r662 守卫钉过的「时间戳被错乘 1000」样本：旧 SimpleDateFormat 输出没有 '+'。
        assertEquals("58804 Apr", LqDateFormat.monthYear(1_793_518_200_000_000L, utc))
    }

    @Test
    fun `month year keeps year before month for onboarding preview`() {
        // task: i18n-preview —— 引导页 / 设置页「顶部显示方式」示例共用 PREVIEW_MILLIS
        //（2026-01-15 12:00 UTC）。示例必须与牌堆顶栏同词序：`2026 Jan`，
        // 而不是曾经硬编码的 `Jan 2026`。
        assertEquals("2026 Jan", LqDateFormat.monthYear(LqDateFormat.PREVIEW_MILLIS, utc))
    }
}
