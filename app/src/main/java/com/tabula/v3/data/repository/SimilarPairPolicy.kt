package com.tabula.v3.data.repository

/**
 * r240：相似照片的「连边 / 配对」纯规则层。
 *
 * 判定从 SimilarGroupDetector 抽出来做成纯函数，理由和 r233 的 DuplicateInventory 一样：
 * 连边阈值直接决定用户会不会把一整段连拍误判成重复，必须能被 JVM 单测一条条钉住，
 * 而不是埋在 600 行带 Context / 缓存 / 并查集的检测器里。
 *
 * 检测器与「重复照片清理」页共用这一份，不允许各自演化出第二套阈值。
 */
object SimilarPairPolicy {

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
     * 是否把两张照片连进同一组。
     *
     * r240 之前：指纹缺失可靠元数据硬连、指纹距离放到 14、也不要求同分辨率。
     * 现在：指纹必须存在且 ≤ [MAX_HASH_DISTANCE]、分辨率必须相同，元数据只设下限。
     */
    /** 只看画面：代表图校验用这个（那里没有、也不该有元数据分）。 */
    fun contentMatches(hashDistance: Int?, sameResolution: Boolean): Boolean {
        if (hashDistance == null || hashDistance > MAX_HASH_DISTANCE) return false
        return sameResolution
    }

    fun shouldConnect(
        hashDistance: Int?,
        metaScore: Float,
        sameResolution: Boolean
    ): Boolean = contentMatches(hashDistance, sameResolution) && metaScore >= MIN_META_SCORE

    fun contentMatches(
        hashDistance: Int?,
        sameResolution: Boolean,
        exactFingerprint: Boolean
    ): Boolean {
        if (!sameResolution) return false
        // 指纹算不出来时，只认「字节数 + 分辨率」全等的真副本；
        // 连拍字节数不同，绝不会因为「拍得近」被混进来。
        if (hashDistance == null) return exactFingerprint
        return hashDistance <= MAX_HASH_DISTANCE
    }

    fun shouldConnect(
        hashDistance: Int?,
        metaScore: Float,
        sameResolution: Boolean,
        exactFingerprint: Boolean
    ): Boolean {
        if (!contentMatches(hashDistance, sameResolution, exactFingerprint)) return false
        val minScore = if (hashDistance == null) MIN_EXACT_META_SCORE else MIN_META_SCORE
        return metaScore >= minScore
    }

    /**
     * 把一组拆成「两张一对」：以建议保留那张为基准，其余每张各配一对。
     *
     * 这样界面一次只比两张，用户逐对决定删哪张；N 张产生 N-1 对，不会重复也不会漏。
     * 返回的是 key 对（keepKey, candidateKey），UI 自己映射回 ImageFile。
     */
    fun pairKeys(members: List<DupMember>): List<Pair<String, String>> {
        val keep = DuplicateInventory.keepOf(DupGroup("pair", members)) ?: return emptyList()
        return members.filterNot { it.key == keep.key }.map { keep.key to it.key }
    }
}
