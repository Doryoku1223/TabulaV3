package com.liangqing.photos.deck

import androidx.annotation.StringRes
import com.tabula.v3.R
import com.tabula.v3.data.repository.NasDuplicatePolicy

/**
 * r651：「NAS 重复」页的排序维度，与类型筛选一起挂在底部筛选胶囊里。
 *
 * 与相册浏览页的筛选 Dock 同构（维度分段、点选即生效），只是维度按这一页的数据决定：
 * 这里没有拍摄时间可比（快照条目只带路径 / 名称 / 字节数），所以给的是「先看哪一组」的口径。
 *
 * task: i18n-tail-3：分段名进资源；枚举常量本身仍是逻辑键，翻译只影响显示。
 */
enum class NasDuplicateSort(@StringRes val labelRes: Int) {
    /** 默认：可释放空间降序（(n-1) × 单份大小），最该处理的排前面。 */
    WASTED(R.string.nds_wasted),

    /** 单份越大越靠前：一组 60 份小图可能不如一组 2 份大视频值得先清。 */
    SIZE(R.string.nds_size),

    /** 组内份数越多越靠前。 */
    MEMBERS(R.string.nds_members);

    fun apply(groups: List<NasDuplicatePolicy.Group>): List<NasDuplicatePolicy.Group> = when (this) {
        WASTED -> groups.sortedByDescending { it.wastedBytes }
        SIZE -> groups.sortedWith(
            compareByDescending<NasDuplicatePolicy.Group> { it.sizeBytes }
                .thenByDescending { it.wastedBytes }
        )
        MEMBERS -> groups.sortedWith(
            compareByDescending<NasDuplicatePolicy.Group> { it.members.size }
                .thenByDescending { it.wastedBytes }
        )
    }
}

/**
 * 批量处置的计划：把「每组各留一份」与「整组都不要」摊成两组待隔离路径。
 *
 * 纯函数，界面只负责确认与调用 —— 这样「一组只剩一份就不再算重复」「整组都不要时
 * 不能还留一份」这两条最容易被写错的口径能被单测钉住。
 */
object NasDuplicateBatchPlan {

    /** 每组保留路径序第一份（与 ViewModel 的默认保留规则同源），返回其余副本。 */
    fun redundantOf(groups: List<NasDuplicatePolicy.Group>): List<String> =
        groups.flatMap { group ->
            group.members.map { it.path }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
                .drop(1)
        }.distinct()

    /** 整组都不要：所有副本都进隔离区，一份不留。 */
    fun allOf(groups: List<NasDuplicatePolicy.Group>): List<String> =
        groups.flatMap { group ->
            // 排序只为「同一份数据每次给出的顺序一致」，与隔离成功与否无关。
            group.members.map { it.path }.filter { it.isNotBlank() }.distinct().sorted()
        }.distinct()

    /** 这批组一共几份副本（用于确认框里的「将移走 N 份」与可释放字节）。 */
    fun memberCount(groups: List<NasDuplicatePolicy.Group>): Int = allOf(groups).size

    /** 整组都不要时可释放的字节数（不再留一份，所以是全部）。 */
    fun allBytes(groups: List<NasDuplicatePolicy.Group>): Long = groups.sumOf { it.sizeBytes * it.members.size }
}
