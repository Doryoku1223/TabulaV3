package com.liangqing.photos.sync

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * r487：判定 NAS 独有清单里的「幽灵条目」——文件已被搬进隔离区或在 NAS 上删除，
 * 但目录快照仍记着它，于是清单继续列出这一项：缩略图 404 显示灰格、
 * 隔离 MOVE 也 404 失败（r486 起失败不摘项）⇒ 用户看到「照片不显示，也删不掉」。
 *
 * 全是纯函数，网络探测与数据库写入留在 ViewModel，判据在这里被单测钉死。
 *
 * ── 安全红线 ──────────────────────────────────────────────
 * 只有**所有副本都被确认不存在**、且**每条副本所在目录都成功列到**，才允许摘除。
 * 目录探测失败（网络抖动 / 401 / 解析为空）一律把该目录记为 unknown ⇒ 涉及条目全部保留。
 * 宁可漏清，绝不因为一次请求失败就把还在 NAS 上的照片从清单里抹掉。
 */
object NasStaleEntries {

    /** 文件所在目录（路径里没有 / 时返回空串，调用方须忽略）。 */
    fun parentOf(path: String): String = path.substringBeforeLast('/', "")

    /** 文件名的短形；用文件名而不是完整路径比对，避开 WebDAV href 前后缀差异。 */
    fun fileNameOf(path: String): String = path.substringAfterLast('/')

    /** 需要 PROPFIND 复核的目录清单（去重、去空）。 */
    fun directoriesOf(items: List<NasOnlyItem>): List<String> =
        items.asSequence()
            .flatMap { it.paths.asSequence() }
            .map(::parentOf)
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

    /**
     * @param listed 目录 → 该目录**真实存在的文件名**集合。只放 `DirListing.Found` 且非空的结果。
     * @param unknownDirs 探测失败 / 结果为空 / 没列到的目录；这些目录涉及的身份一律保留。
     * @return 可以安全从本地清单摘除的身份键。
     */
    fun keysToPrune(
        items: List<NasOnlyItem>,
        listed: Map<String, Set<String>>,
        unknownDirs: Set<String>
    ): Set<String> = items.filter { item ->
        val paths = item.paths.filter { it.isNotBlank() }
        paths.isNotEmpty() && paths.all { path ->
            val dir = parentOf(path)
            dir.isNotBlank() && dir !in unknownDirs &&
                listed[dir]?.let { names -> fileNameOf(path) !in names } == true
        }
    }.mapTo(HashSet()) { it.identity.key }

    /** 被摘除条目对应的全部 NAS 路径，供快照同步删除旧行。 */
    fun pathsOf(items: List<NasOnlyItem>, keys: Set<String>): Set<String> =
        if (keys.isEmpty()) emptySet()
        else items.asSequence()
            .filter { it.identity.key in keys }
            .flatMap { it.paths.asSequence() }
            .filter { it.isNotBlank() }
            .toHashSet()

    /**
     * task: i18n-batch2 —— 一段待显示文案 = 资源键 + 参数。
     * 本对象是纯函数（JVM 可测、不碰 Context），最终字符串由调用点（NAS 动作层）解析。
     */
    data class Receipt(@StringRes val resId: Int, val args: List<Any> = emptyList())

    /** 一句话回执；把「没查到」和「查到了但都还在」分开说，别让用户猜。 */
    fun result(removed: Int, unknownDirs: Int): Receipt = when {
        removed > 0 && unknownDirs > 0 ->
            Receipt(R.string.nse_result_pruned_partial, listOf(removed, unknownDirs))
        removed > 0 ->
            Receipt(R.string.nse_result_pruned, listOf(removed))
        unknownDirs > 0 ->
            Receipt(R.string.nse_result_unknown_dirs, listOf(unknownDirs))
        else -> Receipt(R.string.nse_result_clean)
    }
}
