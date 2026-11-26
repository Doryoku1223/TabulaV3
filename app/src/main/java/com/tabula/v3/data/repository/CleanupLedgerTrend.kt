package com.tabula.v3.data.repository

import java.time.Instant
import java.time.ZoneId

/**
 * P3-03（r869）：账本的「最近 N 天」序列 —— 统计看板的柱状图数据源（纯函数）。
 *
 * 为什么单独成函数而不是在界面里 `days.filter { ... }`：
 * ① 界面要点名「哪一天是 0」，就必须**按日期生成连续序列**（账本里没有记录的日子整天缺失），
 *    这段日期推进在界面里写一遍、测试里再写一遍必然对不齐（跨月/跨年最容易错）；
 * ② 它是纯函数，可以用 `ZoneId` 注入时区，单测不依赖机器时区。
 *
 * 与 [CleanupLedger.summarize] 同一口径：日期用整数键 `yyyyMMdd`，区间比较靠它的单调性。
 */
object CleanupLedgerTrend {

    /** 一个点：某天的张数与字节（没有记录的日子补 0 点，保证序列连续）。 */
    data class Point(val dayKey: Int, val count: Long, val bytes: Long)

    /**
     * 最近 [span] 天（含今天）的序列，**按日期升序**（最早在左，今天在右 —— 柱状图的读法）。
     *
     * @param span 天数，必须 ≥ 1；传 0 或负数返回空列表（不抛，界面不必再判）
     */
    fun lastDays(
        days: List<CleanupLedger.Day>,
        nowMillis: Long,
        span: Int = 7,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Point> {
        if (span <= 0) return emptyList()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val byKey = days.associateBy { it.dayKey }
        return (span - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val key = date.year * 10000 + date.monthValue * 100 + date.dayOfMonth
            val hit = byKey[key]
            Point(dayKey = key, count = hit?.count ?: 0L, bytes = hit?.bytes ?: 0L)
        }
    }
}
