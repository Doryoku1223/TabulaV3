package com.liangqing.photos.ui

import android.content.res.Resources
import androidx.compose.runtime.Immutable
import com.tabula.v3.R

/**
 * r861（P1-01）：`CollectionScreen` 的派生数据一次性收口。
 *
 * 为什么要有这个类：那段逻辑原本是 11 个裸局部 `val`（`shown` / `byId` / `browserItems` /
 * `browserItemsById` / `shownOrdered` / `displayItems` / `displayTimes` / `monthKeys` / `monthCounts` …），
 * 在 dex 里**每一个都是一个寄存器** —— 实测 `CollectionScreen` 已经到 188（红线 255，但 P1-01 关注的
 * 是"随手加个参数就爆"）。收进一个 `@Immutable` 容器后，主函数只留 1 个引用，
 * 计算过程也整体挪进 [build]（独立方法，不再占用主函数的寄存器）。
 *
 * 为什么标 `@Immutable`：字段全是 `List`/`Map` 类型的只读视图，构造后再不改写 ⇒
 * 对 Compose 而言整体稳定，跳过判定与改前一致（这些量本来就是 `remember` 出来的稳定值）。
 *
 * ⚠️ 缓存键的口径必须与改前**逐条**相同，否则会出现"筛选变了但列表没刷新"这种最难查的 bug：
 * 见 [build] 上方的键说明。
 */
@Immutable
internal class CollectionDerived(
    /** 筛选 + 排序 + 搜索之后的结果（不含分组标题）。 */
    val shown: List<CollectionEntry>,
    /** [shown] 按 id 的索引（缩略图按 id 取原条目）。 */
    val byId: Map<String, CollectionEntry>,
    /** [shown] 映射成的 [BrowserItem]（分组前的基准序列）。 */
    val browserItems: List<BrowserItem>,
    /** [browserItems] 按 id 的索引（r319：避免分组时的 O(n²) 查找）。 */
    val browserItemsById: Map<String, BrowserItem>,
    /** FOLDER 分组时按文件夹名重排过的 [shown]（r537）。 */
    val shownOrdered: List<CollectionEntry>,
    /** 真正交给网格的序列：分组开时含标题项（`isHeader = true`）。 */
    val displayItems: List<BrowserItem>,
    /** 与 [displayItems] 逐项对齐的时间（分组标题项为 null）。 */
    val displayTimes: List<Long?>,
    /** 月份键（右缘时间轴用）。 */
    val monthKeys: List<Int>,
    /** 每个月多少项（r500：气泡第二行报的是目标月份项数）。 */
    val monthCounts: Map<Int, Int>
) {

    companion object {

        /**
         * 一次算出全部派生量。
         *
         * 与改前保持一致的缓存语义（调用方用 `remember` 的键来保证粒度）：
         * - [shown] 只依赖 `entries / filter / sort / searchText / now`
         * - [browserItems] 还要 `showMotionBadges`（r542：Live 标注跟着开关走）
         * - [shownOrdered] / [displayItems] / [displayTimes] 还要 `groupPeriod`
         *
         * 合并成一个 `remember` 后，键变粗（任一变化就整段重算）。这是**有意的取舍**：
         * 每次筛选/分组/搜索切换本来就只发生一次，重算是毫秒级；而"键分太细"才是真风险
         * （漏一个键 = 界面不刷新）。搜索输入是逐字符变化的，所以调用方把 `searchText` 放最后合并。
         */
        fun build(
            entries: List<CollectionEntry>,
            filter: CollectionFilter,
            sort: CollectionSort,
            searchText: String,
            groupPeriod: com.tabula.v3.ui.screens.GalleryGrouping.Period,
            showMotionBadges: Boolean,
            now: Long,
            // task: i18n-pure —— 容器本身拿不到 Context，组头「N 项」按复数形态取，Resources 由调用方传入。
            resources: Resources
        ): CollectionDerived {
            val shown = run {
                val base = CollectionSorts.apply(CollectionFilters.apply(entries, filter, now), sort)
                if (searchText.isBlank()) base
                else base.filter { it.title.contains(searchText.trim(), ignoreCase = true) }
            }
            val byId = entries.associateBy { it.id }

            val browserItems = shown.map { it.toBrowserItem(showMotionBadges, resources) }
            val browserItemsById = browserItems.associateBy { it.id }

            // r537：FOLDER 模式先按文件夹排序 —— groupByTime 按「连续同标签」切组，
            // 输入是时间序时同一文件夹的照片不相邻会碎成多组。
            val shownOrdered = if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.FOLDER) {
                shown.sortedBy { it.folderGroupLabel() }
            } else shown

            val displayItems = if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE) {
                browserItems
            } else {
                com.tabula.v3.ui.screens.GalleryGrouping
                    .groupByTime(
                        shownOrdered, groupPeriod, millisOf = { it.timeMillis },
                        labelOverride = if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.FOLDER) {
                            { it.folderGroupLabel() }
                        } else null
                    )
                    .flatMap { g ->
                        listOf(headerItem(g.label, g.count, resources)) +
                            g.items.map { entry ->
                                browserItemsById[entry.id] ?: entry.toBrowserItem(showMotionBadges, resources)
                            }
                    }
            }

            val displayTimes = if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE) {
                shown.map { it.timeMillis }
            } else {
                com.tabula.v3.ui.screens.GalleryGrouping
                    .groupByTime(
                        shownOrdered, groupPeriod, millisOf = { it.timeMillis },
                        labelOverride = if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.FOLDER) {
                            { it.folderGroupLabel() }
                        } else null
                    )
                    .flatMap { g -> listOf<Long?>(null) + g.items.map { it.timeMillis } }
            }

            val monthKeys = CollectionViewInfo.monthKeys(displayTimes)
            val monthCounts = run {
                val counts = monthKeys.associateWith { 0 }.toMutableMap()
                displayTimes.forEach { t ->
                    if (t != null) {
                        val k = CollectionViewInfo.monthKeys(listOf(t)).firstOrNull() ?: return@forEach
                        counts[k]?.let { counts[k] = it + 1 }
                    }
                }
                counts
            }

            return CollectionDerived(
                shown = shown,
                byId = byId,
                browserItems = browserItems,
                browserItemsById = browserItemsById,
                shownOrdered = shownOrdered,
                displayItems = displayItems,
                displayTimes = displayTimes,
                monthKeys = monthKeys,
                monthCounts = monthCounts
            )
        }

        /** r322：分组标题项 —— 大标题左、张数右（与相册页组头同一层级）。 */
        private fun headerItem(label: String, count: Int, resources: Resources) = BrowserItem(
            id = "header:$label",
            title = label,
            subtitle = resources.getQuantityString(R.plurals.cs_item_count, count, count),
            isVideo = false,
            isHeader = true
        )

        private fun CollectionEntry.toBrowserItem(showMotionBadges: Boolean, resources: Resources): BrowserItem {
            // 只算一次 badge（两次调用会各建一遍列表）。
            val badges = entryBadges(showMotionBadges, resources.getString(R.string.cs_recording_badge))
            return BrowserItem(
                id = id,
                title = title,
                subtitle = subtitle,
                isVideo = isVideo,
                badges = badges.texts,
                isLive = badges.isLive,
                subtitleMaxLines = subtitleMaxLines,
                hdrProbe = hdrProbe
            )
        }
    }
}
