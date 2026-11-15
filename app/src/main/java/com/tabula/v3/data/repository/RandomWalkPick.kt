package com.tabula.v3.data.repository

/**
 * r452：随机漫步批次的挑选策略（纯函数，无 Android 依赖，便于单测）。
 *
 * ── 修的是什么 bug ────────────────────────────────────────────
 * 旧实现在**批次生成时**给整批打冷却戳，整理若干组后整个池子都进了冷却期。
 * 此时「可用照片」为空，旧代码每次都从冷却池按打戳时间升序取最旧的 15 张，
 * 且**不给补回的照片重新打戳** ⇒ 时间戳不变、排序不变，
 * 于是每一组都恒定是同一批照片，用户看到「左滑过的照片又出现在下一组」。
 * `clearAllPickRecords()` 又只在「总数 ≤ batchSize」时才触发，池子几千张永远不自愈。
 *
 * 真机证据（2026-11-12）：`tabula_pick_timestamps.xml` 4077 条 / 322 个时间戳 /
 * 每组恰好 15 条；最后一次打戳 17:00 只有 14 条（可用只剩 14 张），之后 4 小时
 * （含多次重启重抽批次）**0 条新戳**。
 *
 * ── 两条修复 ──────────────────────────────────────────────────
 * ① 可用为空 → `resetCooldown = true`，调用方清空冷却池、从全库重抽一轮（界面不中断）。
 * ② 可用不足但非空 → 从冷却池补，且把补回的 key 一并放进 [Outcome.recordKeys]
 *    重新打戳，让它们排到队尾，下一批轮转到另一组，不再恒定同一批。
 */
internal object RandomWalkPick {

    data class Outcome(
        /** 本批次的 key 顺序。 */
        val batchKeys: List<String>,
        /** 可用照片已耗尽：调用方需清空冷却池，表示重开一轮。 */
        val resetCooldown: Boolean,
        /** 需要写入/刷新冷却戳的 key（含从冷却池补回的）。 */
        val recordKeys: List<String>
    )

    fun pick(
        allKeys: List<String>,
        cooldownKeys: Set<String>,
        /** key -> 上次打戳时间；仅用于冷却池补回时的排序。 */
        pickedAt: Map<String, Long>,
        batchSize: Int
    ): Outcome {
        if (batchSize <= 0 || allKeys.isEmpty()) return Outcome(emptyList(), false, emptyList())

        // 照片表与视频表混池时可能有重复 key：先去重，避免批次内出现两张同一照片。
        val distinct = allKeys.distinct()
        val available = distinct.filter { it !in cooldownKeys }
        val cooldown = distinct.filter { it in cooldownKeys }

        // 池子抽干：清空冷却重开一轮。随机洗牌后取一批，而不是把最旧那批再端上来。
        if (available.isEmpty() && cooldown.isNotEmpty()) {
            val fresh = distinct.shuffled().take(batchSize)
            return Outcome(batchKeys = fresh, resetCooldown = true, recordKeys = fresh)
        }

        val newlyPicked = available.shuffled().take(batchSize)
        val batch = newlyPicked.toMutableList()

        // 可用不足时从冷却池补最旧的；补回的也要重新打戳（见类注释 ②）。
        val toppedUp = mutableListOf<String>()
        if (batch.size < batchSize && cooldown.isNotEmpty()) {
            for (key in cooldown.sortedBy { pickedAt[it] ?: 0L }) {
                if (batch.size >= batchSize) break
                if (key !in batch) {
                    batch.add(key)
                    toppedUp.add(key)
                }
            }
        }

        return Outcome(
            batchKeys = batch,
            resetCooldown = false,
            recordKeys = newlyPicked + toppedUp
        )
    }

    /**
     * r504（A3 用户拍板 B「时间聚拢」）：批次内翻卡顺序 = 拍摄时间**新→旧**，
     * 同一次活动/同一天的照片不被随机拆散（效果图像用户确认）。
     * 选哪一批仍由 [pick] 的随机漫步决定，这里只重排这批的先后；
     * 拍摄时间未知（null）的排在队尾，彼此保持原相对顺序。
     */
    fun <T> sortByNewestFirst(items: List<T>, timeOf: (T) -> Long?): List<T> =
        items.sortedWith(compareByDescending { t: T -> timeOf(t) ?: Long.MIN_VALUE })
}
