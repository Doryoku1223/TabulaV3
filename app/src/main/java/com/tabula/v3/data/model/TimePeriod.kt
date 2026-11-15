@file:Suppress("DestructuringDeclarationWithTooManyEntries") // r532：序列化键四/五元解构是有意结构

package com.tabula.v3.data.model

import java.util.Calendar

/**
 * r222：月份 Tab 三级下钻的时间段（用户拍板方案：月层多选 + 日层单月拖选，并集生效）。
 *
 * 统一表示为「某年某月内的 [dayLo, dayHi] 日区间」：整月 = 1..当月天数，不需要单独的标记位。
 * 同月多段允许存在（比如 3-5 号和 20-22 号），跨月不合并 —— 段的身份就是「月内的日子」，
 * UI 上的标签（chips ✕）与序列化都按这个粒度来。
 *
 * 时间口径与 [CleanupScopeFilter] 的 RANGE 分支一致：本地时区自然日，
 * 起于 00:00:00.000、止于 23:59:59.999（复用 [CalendarRangePolicy] 的起止毫秒，两边不会漂移）。
 */
data class TimePeriod(
    val year: Int,
    val month: Int,
    val dayLo: Int,
    val dayHi: Int
) {
    init {
        require(month in 1..12) { "month must be 1..12, got $month" }
    }

    val isWholeMonth: Boolean
        get() = dayLo <= 1 && dayHi >= daysInMonth(year, month)

    fun toStartMillis(): Long = CalendarRangePolicy.dayStartMillis(year, month, dayLo.coerceIn(1, 31))
    fun toEndMillis(): Long = CalendarRangePolicy.dayEndMillis(year, month, dayHi.coerceIn(1, 31))

    /** 毫秒是否落在本段内（含两端）。 */
    fun contains(millis: Long): Boolean = millis in toStartMillis()..toEndMillis()

    /** 同年同月才谈得上重叠 —— 跨月段本来就合并不了。 */
    fun overlapsSameMonth(other: TimePeriod): Boolean =
        year == other.year && month == other.month && dayLo <= other.dayHi + 1 && other.dayLo <= dayHi + 1

    fun mergedWith(other: TimePeriod): TimePeriod =
        TimePeriod(year, month, minOf(dayLo, other.dayLo), maxOf(dayHi, other.dayHi))

    /** 回显标签：整月「2026年11月」，日段「11/3 – 11/5」（跨月段本就不存在，见类注释）。 */
    fun label(): String =
        if (isWholeMonth) "${year}年${month}月"
        else if (dayLo == dayHi) "$month/$dayLo"
        else "$month/$dayLo – $month/$dayHi"

    companion object {
        fun wholeMonth(year: Int, month: Int): TimePeriod =
            TimePeriod(year, month, 1, daysInMonth(year, month))

        fun days(year: Int, month: Int, lo: Int, hi: Int): TimePeriod =
            TimePeriod(year, month, lo.coerceIn(1, daysInMonth(year, month)), hi.coerceIn(1, daysInMonth(year, month)))

        fun daysInMonth(year: Int, month: Int): Int =
            CalendarRangePolicy.daysInMonth(year, month)

        /**
         * 规整：同年同月的重叠/相邻段合并（3-5 与 5-7 → 3-7），按 (year, month, dayLo) 排序。
         * UI 每次改动选择后都过一遍，保证存储与回执永远是最简形态。
         */
        fun normalize(list: List<TimePeriod>): List<TimePeriod> {
            val sorted = list.sortedWith(compareBy({ it.year }, { it.month }, { it.dayLo }))
            val out = ArrayList<TimePeriod>(sorted.size)
            for (p in sorted) {
                val last = out.lastOrNull()
                if (last != null && last.overlapsSameMonth(p)) {
                    out[out.lastIndex] = last.mergedWith(p)
                } else {
                    out.add(p)
                }
            }
            return out
        }

        /** 持久化：`;` 分隔的 `y|m|lo|hi`，坏段跳过、空串 = 未选。 */
        fun serialize(list: List<TimePeriod>): String =
            list.joinToString(";") { "${it.year}|${it.month}|${it.dayLo}|${it.dayHi}" }

        fun deserialize(raw: String?): List<TimePeriod> {
            if (raw.isNullOrBlank()) return emptyList()
            val out = ArrayList<TimePeriod>()
            raw.split(';').forEach { part ->
                val nums = part.split('|').mapNotNull { it.toIntOrNull() }
                if (nums.size == 4) {
                    // r532：四元解构是「year|month|lo|hi」序列化格式的直接映射（文件级 Suppress 消报）
                val (y, m, lo, hi) = nums
                if (m in 1..12 && lo in 1..31 && hi in lo..31) {
                        // days() 把 2 月 30 日这类钳回当月天数；钳完仍合法才收
                        val p = TimePeriod.days(y, m, lo, hi)
                        if (p.dayHi >= p.dayLo) out.add(p)
                    }
                }
            }
            return normalize(out)
        }
    }
}
