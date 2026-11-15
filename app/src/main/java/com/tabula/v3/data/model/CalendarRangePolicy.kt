@file:Suppress("DestructuringDeclarationWithTooManyEntries") // r532：序列化键四/五元解构是有意结构

package com.tabula.v3.data.model

import java.util.Calendar

/**
 * r203：时间日历页（方案 A 月历网格）的纯逻辑。
 *
 * 抽出来是为了让「日历格子 / 范围起止毫秒 / 按天张数 / 记住上次」都能单测，
 * 不碰 Android 与 Compose：单测里用 [TimeItem] 传时间戳与封面字符串，
 * 生产侧由 UI 把 `ImageFile.uri.toString()` 转成 [TimeItem]。
 *
 * 时间口径与 `CleanupScopeFilter.apply` 的 RANGE 分支一致：按**本地时区**的自然日，
 * 起于当天 00:00:00.000、止于当天 23:59:59.999，`dateModified` 已是毫秒
 * （LocalImageRepository 从 MediaStore 读到秒后 ×1000）。
 */
object CalendarRangePolicy {

    /** 月历里一格：day 是格子上显示的数字，inMonth=false 是上/下月占位，不可选。 */
    data class DayCell(val day: Int, val inMonth: Boolean)

    /** 每天的聚合结果：张数 + 当天第一张封面的 content URI。 */
    data class DaySummary(val count: Int, val coverUri: String?)

    /** 给纯逻辑用的最小时间条目，避开 android.net.Uri。 */
    data class TimeItem(val dateModified: Long, val coverUri: String, val isVideo: Boolean = false)

    /** 一次选择（也是「记住上次」要存的东西）：年月 + 起止日，拖动方向无关。 */
    data class Selection(val year: Int, val month: Int, val startDay: Int, val endDay: Int) {
        val lo: Int get() = minOf(startDay, endDay)
        val hi: Int get() = maxOf(startDay, endDay)
    }

    /** 6 行 × 7 列，周日打头（与 Calendar.DAY_OF_WEEK 一致）。 */
    fun cells(year: Int, month: Int): List<DayCell> {
        require(month in 1..12) { "month must be 1..12, got $month" }
        val first = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }.get(Calendar.DAY_OF_WEEK) - 1
        val days = daysInMonth(year, month)
        val prevDays = if (month == 1) daysInMonth(year - 1, 12) else daysInMonth(year, month - 1)
        return (0 until 42).map { i ->
            val raw = i - first + 1
            when {
                raw < 1 -> DayCell(prevDays + raw, false)
                raw > days -> DayCell(raw - days, false)
                else -> DayCell(raw, true)
            }
        }
    }

    /**
     * r226 性能：改用 `java.time.YearMonth`（minSdk 31 可用），不再每次 new 一个 Calendar。
     * `isWholeMonth` / `TimePeriod.days()` / 日历格子都会调它，以前一次筛选要调几万次。
     * 结果与旧的 `getActualMaximum` 等价（公历月长与时区无关），单测钉住 2 月闰年。
     */
    fun daysInMonth(year: Int, month: Int): Int =
        java.time.YearMonth.of(year, month).lengthOfMonth()

    fun dayStartMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun dayEndMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

    /** 直接写进 `CleanupScope.rangeStartMillis / rangeEndMillis`。 */
    fun rangeMillis(sel: Selection): Pair<Long, Long> =
        dayStartMillis(sel.year, sel.month, sel.lo) to dayEndMillis(sel.year, sel.month, sel.hi)

    /**
     * 只统计目标年月的条目；没有照片的日子不会出现在 Map 里（界面据此留白）。
     * r204：封面只取**图片**——图视频混排后（r194）当天第一张可能是视频，
     * 视频 URI 过不了 BitmapFactory，格子会落成灰块。纯视频的天没有封面，只有天数与张数。
     */
    fun summarize(items: List<TimeItem>, year: Int, month: Int): Map<Int, DaySummary> {
        val cal = Calendar.getInstance()
        val counts = HashMap<Int, Int>()
        val covers = HashMap<Int, String>()
        items.forEach { item ->
            cal.timeInMillis = item.dateModified
            if (cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month - 1) {
                val day = cal.get(Calendar.DAY_OF_MONTH)
                counts[day] = (counts[day] ?: 0) + 1
                if (!item.isVideo && !covers.containsKey(day)) covers[day] = item.coverUri
            }
        }
        return counts.mapValues { (day, count) -> DaySummary(count, covers[day]) }
    }

    /** 范围内总张数：面板上的数字必须和真正进筛选的列表同源，不用近似值。 */
    fun totalInRange(summaries: Map<Int, DaySummary>, lo: Int, hi: Int): Int =
        (lo..hi).sumOf { summaries[it]?.count ?: 0 }

    fun formatRange(sel: Selection): String =
        if (sel.lo == sel.hi) "${sel.month}/${sel.lo}"
        else "${sel.month}/${sel.lo} – ${sel.month}/${sel.hi}"

    /** chip 文案从 CleanupScope 的毫秒反推，避免另存一份会漂移的状态。 */
    fun formatRangeFromMillis(startMillis: Long, endMillis: Long): String? {
        if (startMillis <= 0L || endMillis < startMillis) return null
        val start = Calendar.getInstance().apply { timeInMillis = startMillis }
        val end = Calendar.getInstance().apply { timeInMillis = endMillis }
        val m1 = start.get(Calendar.MONTH) + 1
        val m2 = end.get(Calendar.MONTH) + 1
        val d1 = start.get(Calendar.DAY_OF_MONTH)
        val d2 = end.get(Calendar.DAY_OF_MONTH)
        return when {
            m1 == m2 && d1 == d2 -> "$m1/$d1"
            m1 == m2 -> "$m1/$d1 – $m2/$d2"
            else -> "$m1/$d1 – $m2/$d2"   // 跨月范围也照实写月份，不省略
        }
    }

    fun moveMonth(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val total = year * 12 + (month - 1) + delta
        return (total / 12) to (total % 12 + 1)
    }

    /**
     * r204：月历并入月份 Tab 后，已生效范围（scope 的毫秒）要在月历上恢复高亮。
     * 跨月范围只画出落在目标年月里的那一段，与显示月无交集返回 null。
     */
    fun selectedDaysInMonth(startMillis: Long, endMillis: Long, year: Int, month: Int): IntRange? {
        if (startMillis <= 0L || endMillis < startMillis) return null
        val monthStart = dayStartMillis(year, month, 1)
        val monthEnd = dayEndMillis(year, month, daysInMonth(year, month))
        if (endMillis < monthStart || startMillis > monthEnd) return null
        val startCal = Calendar.getInstance().apply { timeInMillis = maxOf(startMillis, monthStart) }
        val endCal = Calendar.getInstance().apply { timeInMillis = minOf(endMillis, monthEnd) }
        return startCal.get(Calendar.DAY_OF_MONTH)..endCal.get(Calendar.DAY_OF_MONTH)
    }

    /** 记住上次：编成一行字符串存 SharedPreferences，坏数据一律当没存过。 */
    fun encode(sel: Selection): String =
        "${sel.year}|${sel.month}|${sel.startDay}|${sel.endDay}"

    fun decode(raw: String?): Selection? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != 4) return null
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 4) return null
        val (year, month, start, end) = nums
        if (month !in 1..12 || start !in 1..31 || end !in 1..31) return null
        if (start > daysInMonth(year, month) || end > daysInMonth(year, month)) return null
        return Selection(year, month, start, end)
    }
}
