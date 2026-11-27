package com.tabula.v3.data.repository

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * r240：相似照片的「连边 / 配对」纯规则层；r242：放开跨分辨率识别。
 *
 * 判定从 SimilarGroupDetector 抽出来做成纯函数，理由和 r233 的 DuplicateInventory 一样：
 * 连边阈值直接决定用户会不会把一整段连拍误判成重复，必须能被 JVM 单测一条条钉住。
 * 检测器与「重复照片清理」页共用这一份，不允许各自演化出第二套阈值。
 *
 * r242 用户口径：「内容一样，分辨率不一样的照片，也要考虑到」。
 * `PerceptualHash.computeDHash` 本来就把任意尺寸图缩到固定 9×8 再算差分哈希，
 * 所以跨分辨率**不需要新算法** —— 以前是这里硬加了 `sameResolution` 才把副本挡在外面。
 *
 * ⚠️ 保险丝：指纹算不出来时（真机 G18 曾 51307 条全 FAILED）仍只认
 * 「字节数 + 分辨率全等」的真副本。否则去掉门槛会退回元数据硬连、连拍又滚成几千组。
 */
object SimilarPairPolicy {

    /**
     * task: i18n-tail-3：一段待显示标签 = 资源键 + 参数。
     * 本对象是纯函数（无 Context、JVM 可测），字符串由调用点解析。
     */
    data class Label(@StringRes val resId: Int, val args: List<Any> = emptyList())

    /** 图像指纹汉明距离上限：只认画面高度一致，连拍/挪一步重拍的不再连边。 */
    const val MAX_HASH_DISTANCE = 6

    /** 单组上限：两两对比要能人工过完，不允许再串出 30 张一组。 */
    const val MAX_GROUP_SIZE = 8

    /** 超过这个组规模后不再接收新成员。 */
    const val LARGE_GROUP_THRESHOLD = 4

    /** 元数据只做辅助：达到基础分即可，不再让「拍得近」单独把两张连起来。 */
    const val MIN_META_SCORE = 15f

    /** 指纹算不出来时的兜底门槛：只有元数据高度一致才允许靠硬相等连边。 */
    const val MIN_EXACT_META_SCORE = 55f

    /**
     * 只看画面像不像（代表图校验用，那里没有元数据分）。
     * @param exactFingerprint 指纹缺失时的唯一兜底：字节数 + 分辨率全等的真副本
     */
    fun contentMatches(hashDistance: Int?, exactFingerprint: Boolean): Boolean {
        if (hashDistance == null) return exactFingerprint
        return hashDistance <= MAX_HASH_DISTANCE
    }

    fun shouldConnect(
        hashDistance: Int?,
        metaScore: Float,
        exactFingerprint: Boolean
    ): Boolean {
        if (!contentMatches(hashDistance, exactFingerprint)) return false
        val minScore = if (hashDistance == null) MIN_EXACT_META_SCORE else MIN_META_SCORE
        return metaScore >= minScore
    }

    /**
     * r576（查重余量②）：当前对的拍摄间隔标签——用户决策的关键上下文。
     * 间隔 1 秒 = 连拍，随便删；间隔几天 = 只是场景相似，删前多看一眼。
     * 阈值与 metaScore 的「连拍级别」25 分档（≤5s）同一口径，不造第二套；
     * 10 分钟档与 SimilarGroupDetector.TIME_WINDOW_MS 同值（检测器已引用本对象，不反向依赖）。
     */
    fun timeGapLabel(keepMillis: Long, candidateMillis: Long): Label {
        val diff = kotlin.math.abs(keepMillis - candidateMillis)
        return when {
            diff <= 5_000L -> Label(R.string.spp_gap_seconds, listOf(diff / 1000.0))
            diff <= 10 * 60 * 1000L -> {
                val minutes = diff / 60_000L
                if (minutes < 1) Label(R.string.spp_gap_within_minute)
                else Label(R.string.spp_gap_minutes, listOf(minutes))
            }
            diff <= 3_600_000L * 24 -> Label(R.string.spp_gap_hours, listOf(diff / 3_600_000L))
            else -> Label(R.string.spp_gap_days, listOf(diff / (3_600_000L * 24)))
        }
    }

    /**
     * r585n2（轻量对标 DuoBolt「Exact duplicate」标签）：当前对的字节级判定——
     * 与 keep 字节相等即为「完全相同的副本」（一键清理口径的同源信号），放心删；
     * 否则只是视觉相似（哈希连边），多看一眼。
     */
    fun pairKindLabel(keepBytes: Long, candidateBytes: Long): Label =
        if (keepBytes == candidateBytes) Label(R.string.spp_pair_exact)
        else Label(R.string.spp_pair_similar)

    /**
     * 把一组拆成「两张一对」：以建议保留那张为基准，其余每张各配一对。
     * 返回的是 key 对（keepKey, candidateKey），UI 自己映射回 ImageFile。
     */
    fun pairKeys(members: List<DupMember>): List<Pair<String, String>> {
        val keep = DuplicateInventory.keepOf(DupGroup("pair", members)) ?: return emptyList()
        return members.filterNot { it.key == keep.key }.map { keep.key to it.key }
    }
}
