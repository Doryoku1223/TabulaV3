package com.liangqing.photos.ui

/**
 * r297：系统相册页补多选链时抽出的选区策略层。
 *
 * 这一页此前完全没有多选，手机图集页（`AlbumViewScreen`）把选区运算散在 Composable 里，
 * 直接照抄会把「选区跟着筛选结果走」「取消到空集仍留在多选态」这些 r293 定下的口径
 * 再漏一遍。所以把可测的部分收在这里，UI 只负责调用与渲染。
 *
 * ⚠️ 口径与手机图集 / NAS 四清单 / 回收站一致：
 * - 选区永远是「当前可见结果」的子集；筛选收窄后裁掉不可见项；
 * - 取消到空集**不退出多选**（退出只走顶栏取消 / 返回键，由 UI 保证）；
 * - 批量动作按可见顺序输出，不依赖 Set 的哈希顺序。
 *
 * 刻意不依赖 Compose / Android，纯 JVM 可测。
 */
object SystemAlbumSelectionPolicy {

    /** 点选：已选 → 取消，未选 → 加选。 */
    fun toggle(selected: Set<String>, key: String): Set<String> =
        if (key in selected) selected - key else selected + key

    /** 全选 / 取消全选，只对当前可见结果生效。 */
    fun toggleAll(selected: Set<String>, visibleKeys: List<String>): Set<String> =
        if (visibleKeys.isNotEmpty() && visibleKeys.all { it in selected }) emptySet()
        else visibleKeys.toSet()

    /** 筛选收窄后，把已不可见的勾选从选区裁掉。 */
    fun pruneToVisible(selected: Set<String>, visibleKeys: List<String>): Set<String> {
        val visible = visibleKeys.toHashSet()
        return selected.filter { it in visible }.toSet()
    }

    /** 批量动作按可见顺序输出（删除 / 复制 / 分享共用这份顺序）。 */
    fun orderedKeys(selected: Set<String>, visibleKeys: List<String>): List<String> =
        visibleKeys.filter { it in selected }

    /** 列表行副标题：与手机图集页同一套「大小 · 日期」口径，不另造一种。 */
    fun subtitle(sizeBytes: Long, timeMillis: Long?): String =
        "${formatBytes(sizeBytes)} · ${formatStamp(timeMillis)}"

    /** 批量动作条只在多选且选区非空时出现；空选区仍留在多选态等点选。 */
    fun showBulkBar(isSelectionMode: Boolean, selectedCount: Int): Boolean =
        isSelectionMode && selectedCount > 0
}
