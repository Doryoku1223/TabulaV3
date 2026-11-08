package com.tabula.v3.ui.components

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * r278（方案三/六，用户拍板）：宫格右侧月度时间轴的纯逻辑。
 *
 * - 轴上的刻度 = 该相册里**实际有照片**的月份集合（降序）；
 * - 键 = year*12 + monthIndex(0-based)，可比较可反解；
 * - 跳转目标 = 分组后的宫格 item 序号（组头也占一个 item，必须一起数）。
 *
 * 月份取 `dateModified`（与排序/时间筛选同源）；分组组头用的是拍摄时间（EXIF），
 * 个别编辑过的照片两者可能差一个月 —— 界面如实按此口径，不装一致。
 */
object MonthTimelinePolicy {

    /** yyyy*12 + monthIndex(0-based)。 */
    fun monthKey(millis: Long): Int =
        YearMonth.from(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())).let {
            it.year * 12 + it.monthValue - 1
        }

    fun keyToYearMonth(key: Int): YearMonth = YearMonth.of(key / 12, key % 12 + 1)

    /** 相册里实际有照片的月份，降序（新→旧）。 */
    fun distinctMonthsDesc(millisList: List<Long>): List<Int> =
        millisList.filter { it > 0L }.map { monthKey(it) }.distinct().sortedDescending()

    /**
     * 刻度文案：今年内的月份只写「10月」，跨年的写「2025年12月」——
     * 轴是从新到旧竖排的，跨年处不加年份会读错。
     */
    fun label(key: Int, currentYear: Int): String {
        val ym = keyToYearMonth(key)
        return if (ym.year == currentYear) "${ym.monthValue}月" else "${ym.year}年${ym.monthValue}月"
    }

    /**
     * 走一遍宫格 cells（按渲染顺序），得到「月份 → 第一个瓦片的 LazyGrid item 序号」。
     * 组头占一个 item，必须一起数，否则跳转会偏。
     *
     * @param cellMonthKeys 按 cells 顺序：组头传 null，瓦片传其照片的 monthKey（被筛掉的不在其中）。
     */
    fun firstIndexByMonth(cellMonthKeys: List<Int?>): Map<Int, Int> {
        val map = HashMap<Int, Int>()
        cellMonthKeys.forEachIndexed { index, key ->
            if (key != null && !map.containsKey(key)) map[key] = index
        }
        return map
    }
}
