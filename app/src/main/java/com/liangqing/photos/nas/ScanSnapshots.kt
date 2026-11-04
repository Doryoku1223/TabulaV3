package com.liangqing.photos.nas

/**
 * 目录级快照 —— B′ 增量扫描（剪枝）的数据基础。
 *
 * 实测依据（spec 102/103）：极空间 PROPFIND 的 HTTP 响应头不给集合级 ETag/Last-Modified，
 * 所以条件请求发不出去；但 207 多状态里**每个条目都带 `getlastmodified`**，
 * 且比对 14 个相册目录后未发现"目录 mtime 比内部最新文件还旧"的矛盾 ——
 * 说明它暴露的是真实文件系统 mtime，可以用来判断"这个目录自上次以来没动过"。
 *
 * 剪枝的代价必须算清楚：漏掉一个目录 = 少一批身份 = 规划器认为"NAS 上没有了"
 * → 可能把手机上的照片当净新增去删。所以这里的原则是**宁可多扫，不可少扫**：
 * 拿不到 mtime、快照缺失、上轮该目录没扫完整，一律不剪。
 */
data class DirSnapshot(
    /** 目录自身的 getlastmodified（毫秒）。`Depth:1` 响应含目录自身，所以列过的目录都拿得到。 */
    val mtimeMillis: Long,
    /** 上次列这个目录时看到的**全部非目录条目**（含被扩展名过滤掉的，回放时才用同一套过滤规则）。 */
    val entries: List<NasItem>
)

/** 目录路径 → 快照。整份替换式持久化：这轮没再出现的目录，它的快照也就没了。 */
typealias DirSnapshots = Map<NasPath, DirSnapshot>

object ScanPruning {

    /**
     * 这个子目录能不能跳过不列。
     *
     * 只在"这次观察到的 mtime 与快照记录的 mtime 完全相等"时才剪 ——
     * 秒级粒度下同秒内的增删会漏，但个人相册不会；而任何"mtime 变新"都会强制重列。
     */
    fun shouldSkip(observedMtimeMillis: Long?, snapshot: DirSnapshot?): Boolean {
        if (observedMtimeMillis == null || snapshot == null) return false
        return snapshot.mtimeMillis == observedMtimeMillis
    }

    /**
     * 被剪掉的目录要往下传递哪些快照：它自己的 + 它所有子目录的。
     *
     * 不带上子树的话，"父目录被剪 → 子目录快照消失 → 下轮无法再剪"，剪枝只能生效一轮。
     */
    fun carryForward(root: NasPath, snapshots: DirSnapshots): List<Pair<NasPath, DirSnapshot>> =
        snapshots.filter { (path, _) -> path.startsWith(root) }.toList()

    /**
     * 一次建好按路径排序的索引，之后每个被剪目录用二分找起点、顺着扫到前缀边界为止。
     *
     * 以前每个被剪目录都 `snapshots.filter{}` 全量过一遍（O(剪枝目录数 × 目录总数)），
     * 322 个目录时就是十万次级比较。返回结果**按原始插入顺序**排回，保证与 [carryForward]
     * 逐项完全一致（快照回放顺序会影响 `fresh` 的写入次序，不能随手改）。
     */
    class CarryIndex(snapshots: DirSnapshots) {
        private val entries: List<Map.Entry<NasPath, DirSnapshot>> = snapshots.entries.toList()
        private val orderByPath: List<Int> = entries.indices.sortedBy { entries[it].key.value }
        private val sortedKeys: List<String> = orderByPath.map { entries[it].key.value }

        fun under(root: NasPath): List<Pair<NasPath, DirSnapshot>> {
            val prefix = root.value
            var lo = sortedKeys.binarySearch(prefix).let { if (it >= 0) it else -it - 1 }
            val hits = mutableListOf<Int>()
            while (lo < sortedKeys.size) {
                val key = sortedKeys[lo]
                if (key != prefix && !key.startsWith("$prefix/")) break
                hits += orderByPath[lo]
                lo++
            }
            return hits.sorted().map { entries[it].key to entries[it].value }
        }
    }
}
