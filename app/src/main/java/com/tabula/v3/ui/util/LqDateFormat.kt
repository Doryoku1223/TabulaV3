package com.tabula.v3.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.format.SignStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoField
import java.util.Locale
import java.util.TimeZone

/**
 * 全 App 统一的**展示时间格式**（r749）。
 *
 * ## 为什么要收口
 * 收口前有 15 处 `SimpleDateFormat` + 4 个私有 formatter，同一个时间在不同页面写成
 * `2026-11-01 09:30` / `11-01 09:30` / `2026年11月1日` / `2026 Nov` —— 各页面自己定口径，
 * 改一处不会同步到别处。
 *
 * ## 边界（刻意不做）
 * - **不动解析**：`MediaInfoReader` 用 `SimpleDateFormat.parse` 读 EXIF 字符串，那是输入格式。
 * - **不动数据键**：NAS 的 `yyyy-MM` 月份分组键是身份标识，不是给人看的。
 * - **不动相对时间**：「刚刚 / 3 分钟前」是另一套语义，Statistics 里保留。
 *
 * 这里只提供「时间戳 → 给人看的字符串」的几种既有口径，输出与收口前逐字一致
 * （包括 `TopBar` 那个「yyyy MMM」在异常大年份下不能冒出 `+` 号的怪例）。
 */
object LqDateFormat {

    /** 信息面板 / 崩溃日志：`2026-11-01 09:30:15`。 */
    fun full(
        millis: Long,
        locale: Locale = Locale.US,
        zone: TimeZone = TimeZone.getDefault()
    ): String = format("yyyy-MM-dd HH:mm:ss", millis, locale, zone)

    /** 历史 / 统计 / 卡片副标题：`2026-11-01 09:30`。 */
    fun dateTime(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        zone: TimeZone = TimeZone.getDefault()
    ): String = format("yyyy-MM-dd HH:mm", millis, locale, zone)

    /** NAS 扫描状态 / 重复页 / 同步页：`11-01 09:30`。 */
    fun shortDateTime(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        zone: TimeZone = TimeZone.getDefault()
    ): String = format("MM-dd HH:mm", millis, locale, zone)

    /** 当天扫描提示：`09:30`。 */
    fun time(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        zone: TimeZone = TimeZone.getDefault()
    ): String = format("HH:mm", millis, locale, zone)

    /**
     * 文件日期顶部信息：**跟随系统语言**。
     *
     * zh：`2026年11月1日`；en：`Nov 1, 2026`；ja：`2026/11/01`。
     *
     * 名字沿用历史（`chineseDay`），输出已不再固定中文：原来写死
     * `ofPattern("yyyy年M月d日", Locale.CHINA)`，英文环境下这一行（集合页顶部信息）
     * 会显示中文年月日。改为 `ofLocalizedDate(MEDIUM)` —— 语序/分隔符/月份写法全部交给
     * locale，第三种语言不会再崩。需要固定语言时显式传 `locale`。
     */
    fun chineseDay(
        millis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(locale)
        .withZone(zone)
        .format(Instant.ofEpochMilli(millis))

    /**
     * 时间未知就写调用方给的文案；保留四清单原来的口径。
     *
     * task: i18n-18 —— 未知文案由调用方按当前语言从资源取（
     * `R.string.i18n_collection_time_unknown`），本层不依赖 `Context`，也不再内置中文兜底。
     */
    fun isoDayOrUnknown(
        millis: Long?,
        unknownText: String,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        if (millis == null) return unknownText
        return DateTimeFormatter.ISO_LOCAL_DATE
            .withZone(zone)
            .format(Instant.ofEpochMilli(millis))
    }

    /**
     * 牌堆顶栏：`2026 Nov`。
     *
     * ⚠️ 不能用 `ofPattern("yyyy MMM")`：java.time 对超过 4 位的年份会加 `+` 号
     * （时间戳被错乘 1000 时旧测试钉的是 `58802 Dec`，不是 `+58802 Dec`）。
     * 显式用 SignStyle.NOT_NEGATIVE 保持与旧 SimpleDateFormat 输出一致。
     */
    private val monthYearFormatter: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendValue(ChronoField.YEAR_OF_ERA, 4, 10, SignStyle.NOT_NEGATIVE)
        .appendLiteral(' ')
        .appendText(ChronoField.MONTH_OF_YEAR, TextStyle.SHORT)
        .toFormatter(Locale.ENGLISH)

    fun monthYear(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
        monthYearFormatter.withZone(zone.toZoneId()).format(Instant.ofEpochMilli(millis))

    /**
     * task: i18n-preview —— 「顶部显示方式」示例日期固定用的时间戳：2026-01-15 12:00 UTC。
     *
     * 引导页（[com.tabula.v3.ui.screens.PersonalizationScreen]）与设置页底栏
     * （[com.tabula.v3.ui.screens.TopBarModeSheet]）两处示例共用，故收在这里，
     * 避免同一个语义的值出现两份。
     *
     * 为什么固定：示例只是预览，不能随「今天」漂移（今天 Nov 明天 Dec）。
     * 为什么取月中正午：本函数按设备时区渲染，12:00 UTC 在 UTC-12 ~ UTC+14
     * 全域都还是 1 月，示例不因时区变成 12 月 / 2 月。
     */
    const val PREVIEW_MILLIS: Long = 1_768_478_400_000L

    private fun format(
        pattern: String,
        millis: Long,
        locale: Locale,
        zone: TimeZone
    ): String = DateTimeFormatter.ofPattern(pattern, locale)
        .withZone(zone.toZoneId())
        .format(Instant.ofEpochMilli(millis))
}
