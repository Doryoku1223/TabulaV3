package com.tabula.v3.data.repository

import com.tabula.v3.data.model.ImageFile

/**
 * r251：视频重复查重 v1（用户拍板 §0.4 #4，保守口径）。
 *
 * 判定：**时长（秒级取整）+ 分辨率 + 大小（±2%）三者一致**才成组——
 * 抓的是「同一视频的多个副本」（复制/转存/微信传了一圈又存回来）。
 * 转码过的副本（时长同但码率变）v1 故意不抓：误报代价（删错视频）远高于漏报，
 * 等真机数据看命中率再决定是否放宽。
 *
 * 硬规矩（与照片侧 [SimilarPairPolicy] 同源）：
 * - `durationMillis == null` 的条目（拿不到时长）一律不参与——不把"不知道"演成"不是"；
 * - 宽高有一边为 0 的不参与；
 * - 小于 1 MB 的不参与——短视频探针/占位文件会滚出几千组噪音（r240 教训）。
 *
 * 组内聚簇：桶内按大小升序走一遍，成员与**簇基准（最小）**大小差 ≤2% 即并入；
 * 超出则开新簇。组序：按「可释放空间」（组内除最大一件外的字节和）降序——先清大的。
 */
object VideoDuplicatePolicy {

    const val MIN_BYTES = 1L * 1024L * 1024L
    const val SIZE_TOLERANCE = 0.02f
    const val MIN_GROUP_MEMBERS = 2

    fun groupVideos(videos: List<ImageFile>): List<List<ImageFile>> {
        val eligible = videos.filter {
            it.isVideo && it.durationMillis != null && it.durationMillis > 0L &&
                it.width > 0 && it.height > 0 && it.size >= MIN_BYTES
        }
        // 桶键：时长秒 + 分辨率。同桶内按大小升序贪心聚簇（±2%）。
        val buckets = eligible.groupBy {
            Triple(it.durationMillis!! / 1000L, it.width to it.height, Unit)
        }
        val groups = buckets.values.flatMap { bucket ->
            val sorted = bucket.sortedBy { it.size }
            val clusters = ArrayList<MutableList<ImageFile>>()
            for (v in sorted) {
                val last = clusters.lastOrNull()
                if (last != null && v.size <= last.first().size * (1 + SIZE_TOLERANCE)) {
                    last.add(v)
                } else {
                    clusters.add(mutableListOf(v))
                }
            }
            clusters.filter { it.size >= MIN_GROUP_MEMBERS }
        }
        return groups.sortedByDescending { group ->
            val sortedDesc = group.sortedByDescending { it.size }
            sortedDesc.drop(1).sumOf { it.size }
        }
    }

    /** 一组的可释放空间（保留最大一件，其余都是候选删除）。 */
    fun savableBytes(group: List<ImageFile>): Long =
        group.sortedByDescending { it.size }.drop(1).sumOf { it.size }
}
