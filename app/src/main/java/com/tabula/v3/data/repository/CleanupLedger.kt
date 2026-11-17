package com.tabula.v3.data.repository

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * r594（用户拍板 B）：「历史累计整理量」的**按日账本**。
 *
 * 背景：`CleanupStatsStore` 只有两个累加数（总数 / 总字节），能回答「一共清了多少」，
 * 回答不了「这个月清了多少」。而用户要的是进度感 —— 今天/本周/本月各清了多少。
 *
 * 三件硬约束（都在这里落实，别在界面各写一遍）：
 * 1. **只增不减**：统计的是「历史上一共决定清理过多少」，回收站还原/彻底删除都不回退。
 * 2. **不做反推**：升级前没有按日账本，历史总量不可按日期拆分 —— 老账仍留在
 *    `CleanupStatsStore` 的总数里，日档从本版开始记。界面必须写清这一点，
 *    不能拿「总数 − 日档合计」冒充某天。
 * 3. **日期用整数键**（yyyyMMdd）：跨月/跨年比较仍是单调的，`today/week/month`
 *    都能退化成整数区间比较，不依赖时区库的边界行为。
 */
object CleanupLedger {

    /** 只留最近 400 天：日档是给「今天/本周/本月」用的，再久的信息量低于存储成本。 */
    const val MAX_DAYS = 400

    /** 一天 + 一类动作的累计（一天只有一行）。 */
    data class Day(val dayKey: Int, val count: Long, val bytes: Long)

    /**
     * @param recorded* 只统计**有日档**的部分（本版之后），与总数不同源；
     *   界面上的「累计」要取 `CleanupStatsStore` 的总数，这里只用于校验/兜底。
     */
    data class Summary(
        val todayCount: Long,
        val todayBytes: Long,
        val weekCount: Long,
        val weekBytes: Long,
        val monthCount: Long,
        val monthBytes: Long,
        val recordedCount: Long,
        val recordedBytes: Long
    )

    fun dayKey(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val d = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return d.year * 10000 + d.monthValue * 100 + d.dayOfMonth
    }

    /** 坏行（缺字段 / 非数字）整行丢弃 —— 账本可以少一条，绝不能让统计页崩。 */
    fun parse(raw: String?): List<Day> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';').mapNotNull { line ->
            val parts = line.split(':')
            if (parts.size != 3) return@mapNotNull null
            val key = parts[0].toIntOrNull() ?: return@mapNotNull null
            val count = parts[1].toLongOrNull() ?: return@mapNotNull null
            val bytes = parts[2].toLongOrNull() ?: return@mapNotNull null
            if (key < 19000101) return@mapNotNull null
            Day(key, count.coerceAtLeast(0), bytes.coerceAtLeast(0))
        }
    }

    fun serialize(days: List<Day>): String =
        days.joinToString(";") { "${it.dayKey}:${it.count}:${it.bytes}" }

    /**
     * 累加一次整理，返回**新列表**（按日期倒序、截到 [MAX_DAYS]）。
     * 同一天多次整理合并到一行，靠的是 `dayKey` 相等。
     */
    fun bump(
        days: List<Day>,
        nowMillis: Long,
        count: Int,
        bytes: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Day> {
        if (count <= 0 && bytes <= 0L) return days
        val key = dayKey(nowMillis, zone)
        val addCount = count.coerceAtLeast(0).toLong()
        val addBytes = bytes.coerceAtLeast(0L)
        val existing = days.firstOrNull { it.dayKey == key }
        val merged = if (existing == null) {
            days + Day(key, addCount, addBytes)
        } else {
            days.map {
                if (it.dayKey == key) it.copy(count = it.count + addCount, bytes = it.bytes + addBytes)
                else it
            }
        }
        return merged.sortedByDescending { it.dayKey }.take(MAX_DAYS)
    }

    fun summarize(
        days: List<Day>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Summary {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val todayKey = dayKey(nowMillis, zone)
        val monthKey = today.year * 100 + today.monthValue
        // 周一为一周之始（中文语境下「本周」默认从周一起算）。
        val weekStart: LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekStartKey = weekStart.year * 10000 + weekStart.monthValue * 100 + weekStart.dayOfMonth

        var todayCount = 0L
        var todayBytes = 0L
        var weekCount = 0L
        var weekBytes = 0L
        var monthCount = 0L
        var monthBytes = 0L
        var allCount = 0L
        var allBytes = 0L
        for (d in days) {
            allCount += d.count
            allBytes += d.bytes
            if (d.dayKey == todayKey) {
                todayCount += d.count
                todayBytes += d.bytes
            }
            // 区间比较靠 yyyyMMdd 的单调性：跨月、跨年都成立，不做额外日期运算。
            if (d.dayKey in weekStartKey..todayKey) {
                weekCount += d.count
                weekBytes += d.bytes
            }
            if (d.dayKey / 100 == monthKey) {
                monthCount += d.count
                monthBytes += d.bytes
            }
        }
        return Summary(
            todayCount = todayCount,
            todayBytes = todayBytes,
            weekCount = weekCount,
            weekBytes = weekBytes,
            monthCount = monthCount,
            monthBytes = monthBytes,
            recordedCount = allCount,
            recordedBytes = allBytes
        )
    }
}
