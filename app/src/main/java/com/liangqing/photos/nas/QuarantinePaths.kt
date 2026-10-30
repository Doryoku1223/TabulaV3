package com.liangqing.photos.nas

/**
 * 隔离区路径 ⇄ 原路径 的反向映射（§5.2）。
 *
 * 隔离时保留了完整相对路径（`_liangqing_quarantine/<执行月份>/<原相对路径>`），
 * 所以还原不需要任何额外台账 —— 但这也意味着**映射算错就会把文件放回别处**，
 * 因此这里宁可对不规整的路径返回 null 让上层拒绝，也不猜。
 */
object QuarantinePaths {

    private val MONTH = Regex("""\d{4}-\d{2}""")

    /**
     * @return 该隔离条目应还原回的原路径；无法安全判定时返回 null。
     */
    fun originalOf(path: NasPath, photosRoot: NasPath, quarantineRoot: NasPath): NasPath? {
        if (!path.startsWith(quarantineRoot) || path.value == quarantineRoot.value) return null

        val segments = path.value.removePrefix("${quarantineRoot.value}/").split('/')
        if (segments.size < 2) return null
        if (!MONTH.matches(segments[0])) return null

        val originalRelative = segments.drop(1)
        // 目录穿越与二次隔离都直接拒绝：宁可还原不了，也不能把文件放到没预期的位置。
        if (originalRelative.any { it == ".." || it == "." || it.isEmpty() }) return null

        return photosRoot.child(originalRelative.joinToString("/"))
    }

    /** 该条目属于哪一次处理批次（隔离目录里的 YYYY-MM 段）。 */
    fun monthOf(path: NasPath, quarantineRoot: NasPath): String? {
        if (!path.startsWith(quarantineRoot)) return null
        val first = path.value.removePrefix("${quarantineRoot.value}/").substringBefore('/')
        return if (MONTH.matches(first)) first else null
    }
}
