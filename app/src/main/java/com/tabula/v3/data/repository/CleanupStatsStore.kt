package com.tabula.v3.data.repository

import android.content.Context

/**
 * r249：清理战果的累计统计（用户拍板 §0.4 #2）。
 *
 * 「累计清理 N 张 · X MB」——**全 App 所有软删路径共用一个计数**（牌堆上滑、相册多选、
 * 重复清单、NAS 清单……都走 `softDeleteToRecycleBin` 一条链），在链路尾端累加，
 * 而不是各页面各记一份。持久化在独立 prefs，只增不减（回收站彻底删除/还原都不回退累计——
 * 它统计的是「历史上一共决定清理过多少」，不是当前占用）。
 *
 * 「回收站现存待释放」不算在这里：那是 `deletedImages` 的实时快照，由调用方现算。
 */
class CleanupStatsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class Stats(val count: Long, val bytes: Long)

    fun load(): Stats = Stats(
        count = prefs.getLong(KEY_COUNT, 0L),
        bytes = prefs.getLong(KEY_BYTES, 0L)
    )

    /**
     * 累加一次清理（张数 + 字节），返回累加后的最新值，调用方直接驱动 UI。
     *
     * r594（用户拍板 B）：同时写一份**按日账本**（[CleanupLedger]），供统计页显示
     * 今天/本周/本月。总数与日档是两个口径，别混：
     * - 总数含升级前的历史（那时没有日期），所以**总数 ≥ 日档合计**是正常状态；
     * - 日档从本版开始记，界面必须写明，不能拿「总数 − 日档」冒充某一天。
     */
    fun addCleaned(
        count: Int,
        bytes: Long,
        atMillis: Long = System.currentTimeMillis()
    ): Stats {
        val next = Stats(
            count = (prefs.getLong(KEY_COUNT, 0L) + count).coerceAtLeast(0L),
            bytes = (prefs.getLong(KEY_BYTES, 0L) + bytes).coerceAtLeast(0L)
        )
        val days = CleanupLedger.bump(
            days = CleanupLedger.parse(prefs.getString(KEY_DAILY, null)),
            nowMillis = atMillis,
            count = count,
            bytes = bytes
        )
        prefs.edit()
            .putLong(KEY_COUNT, next.count)
            .putLong(KEY_BYTES, next.bytes)
            .putString(KEY_DAILY, CleanupLedger.serialize(days))
            .apply()
        return next
    }

    /** 今天 / 本周 / 本月（日档口径，本版起）。 */
    fun summary(nowMillis: Long = System.currentTimeMillis()): CleanupLedger.Summary =
        CleanupLedger.summarize(
            days = CleanupLedger.parse(prefs.getString(KEY_DAILY, null)),
            nowMillis = nowMillis
        )

    /**
     * P3-06（r868）：导出用的**按日账本原文**。
     *
     * 单独开一个读口而不是让 UI 直接碰 prefs：账本格式（`yyyyMMdd:count:bytes;…`）只属于
     * [CleanupLedger]，界面不该知道分隔符长什么样。`parse` 已丢弃坏行，返回的列表可直接渲染。
     */
    fun days(): List<CleanupLedger.Day> =
        CleanupLedger.parse(prefs.getString(KEY_DAILY, null))

    companion object {
        private const val PREFS_NAME = "cleanup_stats"
        private const val KEY_COUNT = "total_cleaned_count"
        private const val KEY_BYTES = "total_cleaned_bytes"

        /** r594：`yyyyMMdd:count:bytes;…`，见 [CleanupLedger]。 */
        private const val KEY_DAILY = "daily_ledger"
    }
}
