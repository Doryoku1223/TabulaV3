package com.tabula.v3.data.repository

/**
 * r252：NAS 侧重复文件检测 v1（用户拍板 §0.4 #5，**只读报告**——NAS 红线：一个字节都不删）。
 *
 * 判定（r644 更正文案）：这一层**只按字节数**分组 —— 这就是「候选」，不是「内容相同」的
 * 证明。真正的「是否完全一样」由 [NasContentCheck] 在用户点「校验内容」时用
 * **头 256 KB + 尾 256 KB 的 SHA-256** 判定；没校验过的组界面上写「仅大小相同」。
 * 旧文案「同字节」「字节完全相同」是假话，已在 r644 全部改掉。
 * ≥1MB 起报——小文件噪音多、清了不心疼。
 * 组序按「可释放空间」降序：(n-1) × 最小 size——留一份，其余都是候选。
 *
 * 数据源：`nas_dir_snapshot_file`（r199 全树快照，B′ 扫描的副产物，零额外请求）。
 * 快照是**上次扫描的时点数据**：本轮扫描后新上传的文件要等下一轮才进快照——如实告知用户。
 * 手机上已对齐的同内容文件也会成组（NAS 那份就是手机这份的副本）——它们本来就该用
 * 同步功能管理，本报告只提示存在，不替用户决定删哪份。
 */
object NasDuplicatePolicy {

    const val MIN_BYTES = 1L * 1024L * 1024L
    const val MIN_GROUP_MEMBERS = 2

    /** r663：带上修改时间 —— 校验结论的持久化键要能识别「文件变了」。 */
    data class Entry(
        val path: String,
        val displayName: String,
        val sizeBytes: Long,
        val modifiedAtMillis: Long? = null
    )

    data class Group(val members: List<Entry>, val sizeBytes: Long) {
        /** 留一份、其余可释放的字节数。 */
        val wastedBytes: Long get() = sizeBytes * (members.size - 1L)
    }

    fun groupBySize(items: List<Entry>): List<Group> {
        val eligible = items.filter { it.sizeBytes >= MIN_BYTES }
        return eligible.groupBy { it.sizeBytes }
            .filter { it.value.size >= MIN_GROUP_MEMBERS }
            .map { (size, members) ->
                Group(
                    members = members.sortedBy { it.path },
                    sizeBytes = size
                )
            }
            .sortedByDescending { it.wastedBytes }
    }

    /** 全部组的可释放空间合计。 */
    fun totalWasted(groups: List<Group>): Long = groups.sumOf { it.wastedBytes }

    /**
     * r638（用户拍板）：重复文件处置动作的隔离路径构造 —— 与 com.liangqing.photos.sync.SyncExecutor
     * 的 quarantinePathFor 规则**同源**（隔离区根 / 动作年月 / 备份根之下原相对路径）：
     * 保留原相对路径以便在隔离区「放回原位」无需额外存储；按动作日期分月是因为散落文件多无月份可依。
     * 独立一份是报告页动作直接走 ViewModel，不经 SyncCoordinator（那里没有 plan/actions 概念）；
     * 两处规则若要改动必须同步（注释互指）。
     */
    fun quarantinePathFor(
        quarantineRoot: com.liangqing.photos.nas.NasPath,
        month: String,
        photosRoot: com.liangqing.photos.nas.NasPath,
        nasPath: String
    ): com.liangqing.photos.nas.NasPath {
        val absolute = com.liangqing.photos.nas.NasPath.of(nasPath)
        val relative = if (absolute.startsWith(photosRoot)) {
            absolute.value.removePrefix(photosRoot.value).trim('/')
        } else {
            absolute.value.trim('/')
        }
        return quarantineRoot.child(month).child(relative)
    }
}
