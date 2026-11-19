package com.liangqing.photos.deck

import com.tabula.v3.data.repository.NasDuplicatePolicy

/**
 * r642：NAS 内重复文件在「图库 → NAS 清单 → NAS 重复」里的可浏览单元。
 *
 * 用户报障：同步设置里的重复报告只有一个展开区，**看不到缩略图**、路径也挤在
 * 一行里被截断。现在重复文件改由与四份清单**同一套浏览器**（宫格 / 列表 /
 * 筛选 / 拖选 / 批量条 / 查看器）承载，设置页那行只负责跳转。
 *
 * 浏览单元 = **冗余副本**：每组按路径排序后留第一份（与
 * `NasSyncViewModel.quarantineDuplicateGroup` 的「留哪份」规则**同源**），
 * 其余副本才进清单。这样「勾选后移隔离」永远不会把一组的最后一份也搬走。
 */
data class NasDuplicateCopy(
    /** NAS 上的文件全路径 —— 清单里的 id、缩略图、查看器都用它。 */
    val path: String,
    val displayName: String,
    val sizeBytes: Long,
    /** 同组总份数（含保留的那一份）。 */
    val groupSize: Int,
    /** 同组保留的那一份路径（路径序第一）。 */
    val keptPath: String
)

object NasDuplicateItems {

    /** 把 [NasDuplicatePolicy] 的分组摊平成「每一条 = 一个冗余副本」。 */
    fun redundantCopies(groups: List<NasDuplicatePolicy.Group>): List<NasDuplicateCopy> =
        groups.flatMap { group ->
            val members = group.members.filter { it.path.isNotBlank() }.sortedBy { it.path }
            if (members.size < 2) return@flatMap emptyList()
            val keep = members.first().path
            members.drop(1).map { member ->
                NasDuplicateCopy(
                    path = member.path,
                    displayName = member.displayName.ifBlank { member.path.substringAfterLast('/') },
                    sizeBytes = if (member.sizeBytes > 0L) member.sizeBytes else group.sizeBytes,
                    groupSize = members.size,
                    keptPath = keep
                )
            }
        }

    /** 冗余副本总数（= 每组份数 − 1），图库瓦片与设置页右值都用它。 */
    fun redundantCount(groups: List<NasDuplicatePolicy.Group>): Int =
        groups.sumOf { group ->
            (group.members.count { it.path.isNotBlank() } - 1).coerceAtLeast(0)
        }

    /** 瓦片封面：第一条冗余副本的路径。取不到就是空封面（退回图标占位）。 */
    fun coverPath(groups: List<NasDuplicatePolicy.Group>): String? =
        redundantCopies(groups).firstOrNull()?.path
}
