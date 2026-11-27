package com.liangqing.photos.deck

import androidx.annotation.StringRes
import com.tabula.v3.R
import com.tabula.v3.data.repository.NasDuplicatePolicy

/**
 * 「NAS 重复」页的类型筛选（r650，用户报障「这个相册的浏览器也要有筛选功能」）。
 *
 * 这一页按「同字节」分组展示，一组一张卡。筛选**在组内**做：
 * 只留下符合类型的那几份；一份组内剩下的不足 2 份时，这一组就没有「冗余」了
 * （留一份、其余可释放的前提是 ≥2 份），整组隐藏 —— 否则会留下一张只有一行、
 * 按了也没东西可清的卡。
 */
enum class NasDuplicateTypeFilter(@StringRes val labelRes: Int) {
    ALL(R.string.ndt_all),
    IMAGE(R.string.ndt_image),
    VIDEO(R.string.ndt_video);

    /** 这一份是否符合当前筛选。 */
    fun accepts(displayName: String): Boolean = when (this) {
        ALL -> true
        IMAGE -> !DeckMediaSource.isVideoKey(displayName)
        VIDEO -> DeckMediaSource.isVideoKey(displayName)
    }
}

/** 纯函数：按类型筛组。单测见 `NasDuplicateTypeFilterTest`。 */
object NasDuplicateTypeFiltering {

    fun apply(
        groups: List<NasDuplicatePolicy.Group>,
        filter: NasDuplicateTypeFilter
    ): List<NasDuplicatePolicy.Group> {
        if (filter == NasDuplicateTypeFilter.ALL) return groups
        return groups.mapNotNull { group ->
            val kept = group.members.filter { filter.accepts(it.displayName) }
            // 剩不足 2 份就不是「重复」了：整组不显示。
            if (kept.size < 2) null else group.copy(members = kept)
        }
    }

    /** 冗余副本数（每组留一份，只数其余的）—— 与 [NasDuplicateItems.redundantCount] 同口径。 */
    fun redundantCount(groups: List<NasDuplicatePolicy.Group>): Int =
        groups.sumOf { (it.members.size - 1).coerceAtLeast(0) }

    /** 可释放字节（每组 sizeBytes × 其余份数）。 */
    fun releasableBytes(groups: List<NasDuplicatePolicy.Group>): Long =
        groups.sumOf { it.wastedBytes }
}
