package com.tabula.v3.data.repository

/**
 * r454：把「左滑过 / 翻过去的照片」从整理池里永久剔除，直到用户在设置页手动重置。
 *
 * 与 r452 的冷却池是**两套独立状态**：冷却是 7/12/24 天的临时轮转，
 * 已浏览集合没有过期时间。两者分开存，避免 `RandomWalkPick` 的「抽干重开一轮」
 * 把看过的照片又放回来。
 *
 * 抽成纯函数是为了能单测；`RecommendationEngine.getRecommendedBatch` 在入口调用，
 * 所有推荐模式（随机漫步 / 相似 / 日期 / 大小）共用同一口径。
 */
internal object SeenKeysFilter {

    /**
     * @param items 已排除屏蔽图集后的候选条目。
     * @param seenKeys 持久化的已浏览 key 集合。
     * @param keyOf 取条目身份；用 ImageFile.key（URI 基，照片/视频两张表不会撞号）。
     */
    fun <T> withoutSeen(items: List<T>, seenKeys: Set<String>, keyOf: (T) -> String): List<T> =
        if (seenKeys.isEmpty()) items else items.filterNot { keyOf(it) in seenKeys }
}
