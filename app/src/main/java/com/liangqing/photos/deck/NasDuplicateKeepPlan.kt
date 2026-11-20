package com.liangqing.photos.deck

import com.tabula.v3.data.repository.NasDuplicatePolicy

/**
 * r663（用户：「我自己可以选择，保留一份、还是两份或者是多份」）：
 * 组内「保留谁」从"单选一份"升级为"多选保留集"。
 *
 * 红线不变：保留集 ≥1 时移走的只是其余副本；**保留集为空**等价于"整组都不要"，
 * 调用方必须走二次确认（一份不留是另一个意图）。
 */
object NasDuplicateKeepPlan {

    /** 缺省保留：路径序第一份 —— 与旧「缺省 = 路径序第一份」一致，不选也不会把一组的最后一份搬走。 */
    fun defaultKeep(group: NasDuplicatePolicy.Group): Set<String> =
        group.members.map { it.path }.filter { it.isNotBlank() }.distinct().take(1).toSet()

    fun toggle(keep: Set<String>, path: String): Set<String> =
        if (path in keep) keep - path else keep + path

    /** 要移走的副本 = 组内不在保留集里的全部路径（保留集为空时 = 整组）。 */
    fun victimsOf(group: NasDuplicatePolicy.Group, keep: Set<String>): List<String> =
        group.members.map { it.path }.filter { it.isNotBlank() && it !in keep }.distinct()

    fun memberCount(group: NasDuplicatePolicy.Group): Int =
        group.members.count { it.path.isNotBlank() }

    /** 动作行文案：保留 N 份，其余 M 份移隔离。 */
    fun actionLabel(group: NasDuplicatePolicy.Group, keep: Set<String>): String {
        val total = memberCount(group)
        val kept = keep.count { it.isNotBlank() }.coerceAtMost(total)
        val moved = (total - kept).coerceAtLeast(0)
        return when {
            kept <= 0 -> "整组都不要"
            moved <= 0 -> "全部保留"
            else -> "保留 $kept 份，其余 $moved 份移隔离"
        }
    }
}
