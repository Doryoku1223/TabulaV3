package com.liangqing.photos.phone

import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.PhoneEntry

/**
 * @param outOfScopeIdentities 手机上**存在、但在备份范围之外**的身份。
 *
 * 这份清单是安全阀：备份范围一收窄，范围外的照片就不在 [entriesByIdentity] 里了；
 * 若引擎把它当成"手机上删掉了"，就会把 NAS 上对应的文件全部搬进隔离区 ——
 * 实测用户就这样被误隔离了一大批。引擎必须能用它把这类身份**排除在删除之外**。
 */
data class PhoneSnapshot(
    val entriesByIdentity: Map<Identity, List<PhoneEntry>>,
    val outOfScopeIdentities: Set<Identity>,
    val rowsRead: Int,
    val unreadableRows: List<String>
) {
    val isComplete: Boolean get() = unreadableRows.isEmpty()

    val totalEntries: Int get() = entriesByIdentity.values.sumOf { it.size }
}

/** 手机上一个文件夹（`RELATIVE_PATH`）里有多少媒体，供"备份范围"选择用。 */
data class PhoneFolder(
    val relativePath: String,
    val itemCount: Int,
    val sampleName: String,
    val hasVideo: Boolean
)

class PhoneMediaSource(private val rowSource: MediaRowSource) {

    /**
     * @param scope 只统计这些文件夹（`RELATIVE_PATH` 前缀，以 `/` 结尾）。**空集合 = 全部**。
     *
     * 范围外的行不会被丢弃，而是作为 [PhoneSnapshot.outOfScopeIdentities] 交给引擎：
     * 它们既不该出现在"手机独有"清单里，也**绝不能**被当成"手机删除了"去镜像删 NAS。
     */
    fun snapshot(scope: Set<String> = emptySet()): PhoneSnapshot {
        val rows = allRows()
        val unreadable = mutableListOf<String>()
        val inScope = LinkedHashMap<Identity, MutableList<PhoneEntry>>()
        val outOfScope = LinkedHashSet<Identity>()
        var read = 0

        rows.forEach { row ->
            val size = row.sizeBytes
            if (size == null) {
                // 没有字节数就无法构成身份。静默跳过会让这条照片凭空"消失"，
                // 差集于是把它读成一次删除 —— 必须记账并让整轮扫描判为不完整。
                unreadable += row.uri
                return@forEach
            }
            val identity = Identities.of(row.displayName, size)
            val inRange = scope.isEmpty() || scope.any { folder -> row.relativePath.startsWith(folder) }
            if (!inRange) {
                outOfScope += identity
                return@forEach
            }
            read++
            inScope.getOrPut(identity) { mutableListOf() } += PhoneEntry(
                identity = identity,
                uri = row.uri,
                relativePath = row.relativePath,
                mediaType = row.mediaType,
                isLocalEntity = !row.isCloudPlaceholder,
                isTrashed = row.isTrashed,
                dateTakenMillis = row.dateTakenMillis
            )
        }

        val deterministic = inScope.entries
            .sortedBy { it.key.key }
            .associate { (identity, copies) -> identity to copies.sortedBy { entry -> entry.uri } }

        return PhoneSnapshot(deterministic, outOfScope, read, unreadable)
    }

    /**
     * 手机上的文件夹清单（按路径排序），用于"备份范围"多选。
     *
     * **按前两级归并**：真实相册常常是 TeslaCam/RecentClips/2026-10-08_09-00-00/ 这种一段一个文件夹，
     * 逐条列出来本机实测有 27472 个，既选不过来，也会让选择页在组合时卡死（实测 ANR）。
     */
    fun folders(): List<PhoneFolder> {
        val grouped = allRows()
            .groupBy { groupKeyOf(it.relativePath) }
            // 归并键为空 = 这条记录没有 RELATIVE_PATH。它不对应任何文件夹，而且空串当范围前缀
            // 会匹配整个库 —— 列出来让人勾，等于"勾了没勾都一样"，是纯误导。这类记录留在库里，
            // 按"范围外"处理（永不参与镜像删除）。
            .filterKeys { it.isNotEmpty() }
        return grouped.entries
            .sortedBy { it.key }
            .map { (path, rows) ->
                PhoneFolder(
                    relativePath = path,
                    itemCount = rows.size,
                    sampleName = rows.first().displayName,
                    hasVideo = rows.any { it.mediaType == MediaType.VIDEO }
                )
            }
    }

    /**
     * 按身份找回手机上的 URI，供"隔离区还原后，是否在手机端也恢复"用。
     * 只返回当前仍存在的行；找不到就说明手机上确实没有了。
     */
    fun urisForIdentities(identities: Collection<Identity>): Map<Identity, List<String>> {
        if (identities.isEmpty()) return emptyMap()
        val wanted = identities.mapTo(HashSet()) { it.key }
        val result = HashMap<Identity, MutableList<String>>()
        allRows().forEach { row ->
            val size = row.sizeBytes ?: return@forEach
            val identity = Identities.of(row.displayName, size)
            if (identity.key !in wanted) return@forEach
            result.getOrPut(identity) { mutableListOf() } += row.uri
        }
        return result
    }

    private fun allRows(): List<MediaRow> =
        rowSource.query(MediaTable.IMAGES) + rowSource.query(MediaTable.VIDEOS)

    companion object {
        /** 把文件夹路径归一成"以 / 结尾"，避免 DCIM/Camera 与 DCIM/Camera/ 被当成两个范围。 */
        fun normalizeFolder(path: String): String {
            val trimmed = path.trim().trim('/')
            return if (trimmed.isEmpty()) "" else "$trimmed/"
        }

        /** 取路径的前两段作为归并键；不足两段就原样。 */
        internal fun groupKeyOf(relativePath: String): String {
            val segments = relativePath.trim('/').split('/').filter { it.isNotEmpty() }
            val keep = segments.take(2)
            return if (keep.isEmpty()) "" else keep.joinToString("/") + "/"
        }
    }
}
