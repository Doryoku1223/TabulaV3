package com.tabula.v3.data.repository

import androidx.compose.runtime.Immutable

/**
 * r233：重复/相似清单的纯计算层。
 *
 * 判定本身**不在这里** —— 沿用 `SimilarGroupDetector`（dHash + 多维打分 + 并查集），
 * 这里只回答三个问题：**每组留哪张、其余是哪些、能腾出多少空间**，以及确认框该写什么。
 * 阈值、连边规则一律不复制第二份（那条路已经因为"两处各自演化"翻过车）。
 *
 * 输入刻意用 [DupMember] 而不是 `ImageFile`：`ImageFile` 带 `Uri`（Android 类），
 * 纯 JVM 单测造不出干净的样本；换成这个窄形状后每条规则都能直接钉住。
 */
@Immutable // r586n：全 val 基础类型本就 stable，显式钉住
data class DupMember(
    val key: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    /** 修改时间（毫秒），用于"字节相同就取更早那张"的二级判据。 */
    val timeMillis: Long
)

@Immutable // r586n：全 val 成员的不可变容器，显式钉住
data class DupGroup(val id: String, val members: List<DupMember>)

object DuplicateInventory {

    /**
     * 每组建议保留的一张：**字节最大**（压缩过、截图副本、被二次编码的一定更小）。
     *
     * 为什么不用现成的 medoid：`SimilarGroupDetector` 的代表图取的是**组中心**或时间端点，
     * 不是质量判断 —— 拿来当"建议保留"会稳定留下中间那张，而不是原图。
     * 字节相同就取时间更早的（原图通常先拍），再相同按 key 排，保证同样输入永远同一个答案。
     */
    fun keepOf(group: DupGroup): DupMember? = group.members.maxWithOrNull(KEEP_ORDER)

    /**
     * 「该保留哪张」的排序：字节大 > 时间早 > key 小。
     * 写成显式 Comparator 而不是 compareBy 三列 —— 第三列要的是 key **小** 的那张，
     * 用 `compareBy { it.key }` 配 maxWith 会稳定选到 key 大的那张（第一次就踩了）。
     */
    private val KEEP_ORDER = Comparator<DupMember> { a, b ->
        val bySize = a.sizeBytes.compareTo(b.sizeBytes)
        if (bySize != 0) return@Comparator bySize
        val byTime = b.timeMillis.compareTo(a.timeMillis)
        if (byTime != 0) return@Comparator byTime
        b.key.compareTo(a.key)
    }

    /**
     * 一键清理只吃"完全相同"：**与保留张字节数相同、分辨率也相同**的成员。
     *
     * 检测引擎的连边最松可以到汉明 ≤14，那已经把连拍、挪了一步重拍的都收进组了
     * （实测常量见 `SimilarGroupDetector.shouldConnect`）。
     * 让"一键清理全部重复"去删那种组，等于替用户把连拍删光 —— 所以这一键只清
     * 字节与分辨率两项硬相等的成员，其余相似组仍要一组组自己确认。
     */
    fun exactMembers(group: DupGroup): List<DupMember> {
        val keep = keepOf(group) ?: return emptyList()
        val same = group.members.filter {
            it.sizeBytes == keep.sizeBytes && it.width == keep.width && it.height == keep.height
        }
        // 全组都同字节同尺寸才算"这组可一键清"；只剩 keep 一张就没得删。
        return if (same.size >= 2) same else emptyList()
    }

    /** 一键清理的删除集：每组可清成员里扣掉保留张（幂等：重复调用不会越删越多）。 */
    fun exactDeletePlan(groups: List<DupGroup>): List<DupMember> =
        groups.flatMap { g -> exactMembers(g).filterNot { it.key == keepOf(g)?.key } }
            .distinctBy { it.key }

    /** 某组手动「保留这张、其余进回收站」的删除集。 */
    fun deletePlanFor(group: DupGroup): List<DupMember> =
        group.members.filterNot { it.key == keepOf(group)?.key }

    fun freedBytes(plan: List<DupMember>): Long = plan.sumOf { it.sizeBytes }

    /**
     * 确认框正文（形态照 `RecycleClearSummary.lines`：先给总量，再给可核对的分项）。
     * 单位一律"组 / 项 / 约可释放"，不许出现"张"与"项"混用。
     */
    fun summaryLines(groups: List<DupGroup>, plan: List<DupMember>): List<String> = listOf(
        "共 ${groups.size} 组 · 要移入回收站 ${plan.size} 项",
        "约可释放 ${formatBytes(freedBytes(plan))}",
        "只清字节数与分辨率都相同的；连拍和角度相近的不会自动删"
    )

    // 字节格式化不自己写第二份：App 里已有 StorageStatsManager.formatBytesShort（同包），
    // 再复制一份就是第 4 个各自漂移的实现。
    fun formatBytes(bytes: Long): String = StorageStatsManager.formatBytesShort(bytes)
}
