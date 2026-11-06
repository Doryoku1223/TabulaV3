package com.tabula.v3.data.repository

import com.tabula.v3.data.model.ImageFile
/**
 * r250：回收站自动过期纯策略（用户拍板 §0.4 #8）。
 *
 * 规矩：
 * - 只有 `deletedAt > 0` 且早于「now - days 天」的条目算过期——`deletedAt == 0` 是
 *   老版本「先真删再记账」的遗留（年龄未知），**一律不判过期**，不把不知道演成已过期。
 * - 过期条目交给调用方的「彻底删除」链路（`commitTrashDelete`，去向走用户既定
 *   `recycleDeleteMode`），本策略只管筛选。
 */
object RecycleExpirePolicy {

    /** 过期天数：回收站里躺满 30 天的条目视为可清。 */
    const val EXPIRE_DAYS = 30

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun cutoff(nowMillis: Long, days: Int): Long = nowMillis - days.toLong() * DAY_MS

    fun expired(
        entries: List<ImageFile>,
        nowMillis: Long,
        days: Int = EXPIRE_DAYS
    ): List<ImageFile> {
        val cutoff = cutoff(nowMillis, days)
        // 左闭右开：正好第 30 天的还不算过期（「超 30 天」是严格大于）。
        return entries.filter { it.deletedAt in 1 until cutoff }
    }
}
