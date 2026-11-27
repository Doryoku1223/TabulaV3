package com.liangqing.photos.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasDates
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.restoringQuarantined
import com.liangqing.photos.sync.restoringQuarantinedNas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * task: step3 —— 撤销/还原回收用到的两处持久化读口。
 *
 * 抽这一层是为了不把 `NasBacklogCacheRepository` / `NasScanSnapshotRepository`（都要求 Room DAO）
 * 拖进构造函数：生产实现直接转调它们，单测传内存实现即可纯 JVM 构造本类。
 */
internal interface RecoveryStorage {
    /** 等价于宿主的 `cache.save(cacheScopeKey(), report)`。 */
    suspend fun saveBacklog(scopeKey: String, report: BacklogReport)

    /** 等价于宿主那个「按祖先链逐级失效快照」的入口。 */
    suspend fun invalidateSnapshotPaths(scopeKey: String, paths: Set<String>, roots: Collection<String>)
}

// task: step3 —— 「撤销栈 / 还原回收」这一块从 NasSyncViewModel 原位搬出。
//
// 边界为什么是这几个函数：它们共同回答同一个问题 —— **文件已经搬走（或刚搬回），本地清单
// 怎么跟着回去**。rememberForUndo / quarantinedForUndo / removedByOriginPath 是撤销栈，
// restoreUndoneEntries / restoreQuarantinedEntries / mergeRestoredPaths 是三条合并路径，
// invalidateSnapshots / repairBacklogFromDisk 是让磁盘真相能被看见的失效与兜底，
// undoNasQuarantine 是把它们串起来的那个动作。扫描计划器、批量隔离（cleanBacklog）、
// 牌堆路由（disposeFromDeck）都留在宿主 —— 它们不属于这条链。
//
// 为什么可测：全部依赖走构造参数，不持有 ViewModel；Room 缓存 / 目录快照收在
// [RecoveryStorage] 后面，连接、计数、账本、日志都是函数 —— 单测里传假实现即可直接构造。

/**
 * task: step3 —— 撤销/还原后的清单回收动作。
 *
 * 行为与搬出前逐行一致：只做反向 MOVE + 本地清单 / Room 缓存 / 目录快照，不改扫描口径。
 */
internal class NasQuarantineRecoveryActions(
    private val storage: RecoveryStorage,
    /** 缓存归属键（宿主按 endpoint|share|photosPath 拼）。 */
    private val scopeKey: () -> String,
    private val currentBacklog: () -> BacklogReport?,
    /** 等价于宿主的 `updateBacklog(next)`（三载体同时落地）。 */
    private val landBacklog: (BacklogReport) -> Unit,
    /** 当前照片根：宿主的 activeRoot 优先，没有才退回偏好里配置的根。 */
    private val photosRoot: () -> NasPath?,
    private val quarantineRoot: () -> NasPath?,
    private val nasEnabled: () -> Boolean,
    /** 宿主是否有一轮扫描在跑（`scanJob?.isActive == true`）。 */
    private val scanActive: () -> Boolean,
    private val showingCachedBacklog: () -> Boolean,
    /** 宿主的 `scanAndPlanInternal(prune = false)`（兜底重扫）。 */
    private val rescan: () -> Unit,
    private val runWithClient: suspend (suspend (NasClient) -> Unit) -> Unit,
    private val onQuarantineCountDelta: (Int) -> Unit,
    /** 累计整理账本回冲（count=-1；Store 内 coerceAtLeast(0) 防负）。 */
    private val recordCleanupStats: (Int) -> Unit,
    /**
     * 诊断日志。默认走 android.util.Log；单测传空实现 —— 否则 android.jar 的桩会抛
     * "Method i in android.util.Log not mocked"（本项目没有开 returnDefaultValues）。
     */
    private val log: (tag: String, message: String) -> Unit = { tag, message ->
        android.util.Log.i(tag, message)
    }
) {

    /**
     * r760（用户报障「NAS 独有上滑隔离后点撤销，撤销失败」）：最近一次动作的全部去向。
     *
     * 查看器上滑走的是宿主批量路径 `cleanBacklog`，它以前一个路径都不记 —— 撤销拿到的永远是
     * null，直接回一句失败；若之前牌堆里隔离过一张，还会把那张错搬回来。现在两条路都往这里落真实 MOVE。
     */
    var lastMoves: List<LastNasQuarantine> by mutableStateOf(emptyList())
        private set

    /** 落一次撤销窗口；下一次动作覆盖上一次（只撤最近一次）。 */
    fun recordMoves(moves: List<LastNasQuarantine>) {
        lastMoves = moves
    }

    /**
     * r762（用户报障「撤销后在 NAS 独有里面也没有」）：撤销窗口里「被摘掉的清单条目」。
     *
     * 隔离成功会把条目从 proposed / state / stickyBacklog 和 Room 缓存里都摘掉，
     * 而撤销以前只做反向 MOVE —— 文件回到 NAS，清单却还停在「已经搬走」的样子，
     * 用户看到的就是「隔离区里没了，NAS 独有里也没有」。这里把摘的那几条留一份，
     * 撤销成功时原样并回去。
     */
    private var quarantinedForUndo: BacklogReport? = null

    /**
     * r765（用户报障②：「隔离区松手下滑还原，NAS 独有里面找不到」）：按**原路径**留底的最近一批隔离条目。
     *
     * 隔离区还原以前只能靠「文件名@字节数」拼回身份键，拿不到字节数就整条丢弃（清单里永远少这一项）。
     * 而这一项原本就在清单里 —— 隔离时把它的原条目留一份，还原时按原路径直接取回，字节数拿不拿到都不影响。
     */
    private val removedByOriginPath = java.util.Collections.synchronizedMap(
        java.util.LinkedHashMap<String, NasOnlyItem>()
    )

    /** 摘除前留底：只留这一批 key 对应的条目，其它一概不动。 */
    fun rememberForUndo(keys: Set<String>) {
        if (keys.isEmpty()) return
        val source = currentBacklog() ?: run {
            log("LqQuarantine", "undo buffer skipped: backlog=null keys=${keys.size}")
            return
        }
        val nas = source.nasOnly.filter { it.identity.key in keys }
        val mismatch = source.sizeMismatch.filter { it.nasIdentity.key in keys }
        log(
            "LqQuarantine",
            "undo buffer vm=${System.identityHashCode(this)} keys=${keys.size} nas=${nas.size} " +
                "mismatch=${mismatch.size} fromNas=${source.nasOnly.size} fromMismatch=${source.sizeMismatch.size}"
        )
        if (nas.isEmpty() && mismatch.isEmpty()) return
        synchronized(removedByOriginPath) {
            removedByOriginPath.clear()
            nas.take(MAX_UNDO_ORIGIN_PATHS).forEach { item ->
                item.paths.forEach { path -> removedByOriginPath[path] = item }
            }
        }
        quarantinedForUndo = source.copy(
            nasOnly = nas,
            phoneOnly = emptyList(),
            phoneOnlyCount = 0,
            sizeMismatch = mismatch
        )
    }

    /** 撤销成功：把留底的条目并回清单（互联态 + 粘性态 + Room 缓存三处同口径）。 */
    private suspend fun restoreUndoneEntries() {
        val removed = quarantinedForUndo
        quarantinedForUndo = null
        if (removed == null) {
            log(
                "LqQuarantine",
                "undo restore: buffer empty vm=${System.identityHashCode(this)}"
            )
            return
        }
        val base = currentBacklog()
        val restored = if (base == null) removed else base.restoringQuarantined(removed)
        log(
            "LqQuarantine",
            "undo restore add nas=${removed.nasOnly.size} mismatch=${removed.sizeMismatch.size} " +
                "baseNas=${base?.nasOnly?.size ?: -1} baseMismatch=${base?.sizeMismatch?.size ?: -1} " +
                "-> nas=${restored.nasOnly.size}"
        )
        // task: nas-step0 —— 三个载体 + 缓存同口径（updateBacklog 负责前三者）。
        landBacklog(restored)
        runCatching { storage.saveBacklog(scopeKey(), restored) }
    }

    /**
     * r763（用户报障「隔离区下滑恢复后，NAS 独有里面恢复的比较慢」）：隔离区还原成功后
     * 立刻把这几条并回 NAS 独有清单，不再等自动扫描（15 分钟节流）。
     *
     * 隔离区页（[com.liangqing.photos.app.QuarantineViewModel]）与 NAS 清单各持一个 VM，
     * 这里只收「已经搬回 NAS 的条目」，用原路径 + 文件名 + 大小拼回身份键；拿不到大小的
     * 条目跳过（身份键离不开字节数，宁可不虚构一条）。下一轮真扫描会以磁盘为准再校一次。
     */
    suspend fun restoreQuarantinedEntries(items: List<QuarantinedItem>) {
        if (items.isEmpty()) return
        // r773（用户报障「隔离区还原后 NAS 独有出现、刷新就没了」）：还原把文件搬回各 originPath，
        // 以前一条快照都没失效 ⇒ 下次扫描按旧目录 mtime 跳过、还原的条目又被刷掉。必须失效原目录。
        invalidateSnapshots(
            items.map { it.originalPath.value }.filter { it.isNotBlank() }.toSet()
        )
        // r779（用户实测「撤销/还原后浏览器不立即呈现，过一会儿又出现在正确的位置」）：
        // 先做**路径级**定位 —— 文件刚搬回 originPath，对它所在目录发一次 Depth:1，
        // 用磁盘上的 name/size/mtime 拼出真条目。通常一个请求、几百毫秒内就能让界面更新，
        // 不再依赖留底/字节数这些随时可能取不到的料。
        val restoredPaths = items.map { it.originalPath.value }.filter { it.isNotBlank() }
        var pathMerged = 0
        if (restoredPaths.isNotEmpty()) {
            runWithClient { client -> pathMerged = mergeRestoredPaths(client, restoredPaths) }
            log(
                "LqQuarantine",
                "quarantine restore by path: paths=${restoredPaths.size} merged=+$pathMerged"
            )
        }
        if (pathMerged > 0) return
        val restored = items.mapNotNull { item ->
            // r765：先看留底里有没有同一个原路径的条目 —— 那是**原来的清单项**，路径、字节数都是真的，
            // 比用「文件名@字节数」重拼一条更准（也解决字节数拿不到就整条丢的毛病）。
            removedByOriginPath[item.originalPath.value]?.let { return@mapNotNull it }
            val size = item.sizeBytes ?: return@mapNotNull null
            NasOnlyItem(
                identity = Identities.of(item.displayName, size),
                paths = listOf(item.originalPath.value),
                sizeBytes = size,
                lastModifiedMillis = item.lastModifiedMillis
            )
        }
        log(
            "LqQuarantine",
            "quarantine restore: items=${items.size} sized=${restored.size} " +
                "baseNas=${currentBacklog()?.nasOnly?.size ?: -1}"
        )
        if (restored.isEmpty()) {
            // r778：以前这里直接 return —— 拼不出条目（字节数缺失 / 清单里没留底）时，
            // 文件已经搬回 NAS，清单却一条都不加，用户看到的就是「两边都不见了」。
            // 现在无论如何都以磁盘为准校一次。
            repairBacklogFromDisk()
            return
        }
        val base = currentBacklog()
        if (base == null) {
            // 同一条道理：这一轮还没扫过（currentBacklog 为 null）时合并没有落点。
            repairBacklogFromDisk()
            return
        }
        val merged = base.restoringQuarantinedNas(restored)
        if (merged === base) {
            repairBacklogFromDisk()
            return
        }
        log("LqQuarantine", "quarantine restore merged nas=${merged.nasOnly.size}")
        // task: nas-step0 —— 三个载体同口径（缓存另走 IO 回写）。
        landBacklog(merged)
        // 界面先更新，Room 回写放 IO（调用点来自隔离区页的 LaunchedEffect，跑在主线程）。
        withContext(Dispatchers.IO) {
            runCatching { storage.saveBacklog(scopeKey(), merged) }
        }
        // 合并只是**快速路径**；真正的真相在磁盘上，再校一次（快照已失效，只重列相关目录）。
        repairBacklogFromDisk()
    }

    /**
     * r780（真机实测）：撤销/还原/隔离后作废目录快照 —— **把祖先链一起作废**。
     *
     * 扫描剪枝自顶向下：父目录 mtime 没变就被整棵剪掉，此时只失效子目录等于没失效
     * （实测 visited=1 / pruned=318，还原的文件扫描根本看不到 → 「刷新就没了」）。
     * 所以这里带上两个根当边界（备份根 / 隔离区根），一路清到根为止。
     */
    suspend fun invalidateSnapshots(paths: Set<String>) {
        if (paths.isEmpty()) return
        val roots = listOfNotNull(
            photosRoot()?.value,
            quarantineRoot()?.value
        )
        storage.invalidateSnapshotPaths(scopeKey(), paths, roots)
    }

    /**
     * r778（用户报障「NAS 独有 ↔ 隔离区联动依旧：隔离后撤销两边都看不到 / 隔离后到隔离区恢复两边都不见了」）：
     * **以磁盘为准**重算一次清单。
     *
     * 为什么不再加一条增量逻辑：撤销（`restoreUndoneEntries`，靠 `quarantinedForUndo` 留底）与
     * 还原（`restoreQuarantinedEntries`，靠原路径留底或「文件名@字节数」重拼）是两条完全独立的
     * 合并路径，却同时「条目回不来」——说明病根不在某一条分支，而在「清单增量 vs 磁盘真相」这个范式：
     * 增量只要有一个入口取不到料（留底被下一次隔离覆盖、字节数缺失、`currentBacklog` 还是 null），
     * 条目就永久缺一条，只能等下一轮自动扫描（15 分钟节流）。
     *
     * 调用点都在「文件已经搬回原位」之后，且此前已 `invalidatePaths` 过相关目录，
     * 所以这一扫只会重列那几个目录（几个 PROPFIND），不是全量。
     */
    fun repairBacklogFromDisk() {
        if (!nasEnabled()) return
        if (scanActive()) return
        log(
            "LqQuarantine",
            "repair rescan: nasOnly=${currentBacklog()?.nasOnly?.size ?: -1} cached=${showingCachedBacklog()}"
        )
        rescan()
    }

    /**
     * r779（用户实测：「隔离→撤销 / 隔离→隔离区还原 操作后浏览器不会立即呈现效果，
     * 但是隔一段时间后又会出现在正确的位置」）——这条实测把病根钉死了：
     * **数据层最终是对的，缺的是「立即」**。以前撤销/还原各自靠一份内存留底去合成条目
     * （`quarantinedForUndo` / `removedByOriginPath` / 字节数），只要有一份取不到料就静默不加，
     * 界面自然不动；等下一轮扫描（15 分钟节流或 r778 的兜底重扫）才又「冒出来」。
     *
     * 这里改成**按路径问磁盘**：文件已经搬回 `originPath`，就对这个文件发一次 PROPFIND Depth:0，
     * 用返回的 name/size/mtime 拼出真条目并并回清单。一张照片一个几百字节的请求，
     * 通常几百毫秒内界面就更新；完全不依赖任何留底。
     *
     * @return 真正并回清单的条数（0 = 没拿到，调用方走留底合并 / 兜底重扫）
     */
    suspend fun mergeRestoredPaths(
        client: NasClient,
        paths: Collection<String>
    ): Int {
        val wanted = paths.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return 0
        val entries = ArrayList<NasOnlyItem>()
        // r779：逐个文件 PROPFIND Depth:0（几百字节），**不是**列父目录 ——
        // Camera/ 这种目录 Depth:1 单响应 13.9MB，拿它确认一张照片回没回来等于又扫一遍。
        for (path in wanted) {
            val item = runCatching { client.stat(NasPath.of(path)) }
                .getOrNull() ?: continue
            if (item.isCollection) continue
            // 尺寸拿不到就不编条目：身份键离不开字节数（与扫描口径一致）。
            val size = item.sizeBytes ?: continue
            log(
                "LqQuarantine",
                "stat ok path=$path name=${item.displayName} size=$size"
            )
            entries += NasOnlyItem(
                identity = Identities.of(item.displayName, size),
                paths = listOf(item.path.value),
                sizeBytes = size,
                lastModifiedMillis = NasDates.parseMillis(item.lastModified)
            )
        }
        if (entries.isEmpty()) return 0
        val base = currentBacklog() ?: return 0
        val merged = base.restoringQuarantinedNas(entries)
        if (merged === base) return 0
        // task: nas-step0 —— 三个载体 + 缓存同口径。
        landBacklog(merged)
        runCatching { storage.saveBacklog(scopeKey(), merged) }
        log(
            "LqQuarantine",
            "merge by path: found=${entries.size} nasOnly ${base.nasOnly.size}->${merged.nasOnly.size}"
        )
        return merged.nasOnly.size - base.nasOnly.size
    }

    /**
     * r690：撤销最近一次牌堆上滑隔离——反向 MOVE（隔离区 → 原位）。
     * 只动文件位置与计数/缓存，不触发重扫（当前牌堆不受干扰，清单下次扫描自然恢复）；
     * 累计整理账本回冲一笔（count=-1，Store 内 coerceAtLeast(0) 防负）。
     * @return true = 已放回原位；false = 失败（回执提示去隔离区手动放回）。
     */
    suspend fun undoNasQuarantine(): Boolean = withContext(Dispatchers.IO) {
        val moves = lastMoves
        log(
            "LqQuarantine",
            "undo start vm=${System.identityHashCode(this)} moves=${moves.size}"
        )
        if (moves.isEmpty()) return@withContext false
        var failures = 0
        // r779：这一轮真正搬回原位的路径 —— 撤完立刻按路径问一次磁盘，让界面**当场**更新。
        val restoredPaths = ArrayList<String>()
        var pathAdded = 0
        try {
            runWithClient { client ->
                // 按相反顺序搬回：同一身份的多份副本搬进隔离区时可能同名，逆序还原更贴近磁盘原状。
                for (move in moves.asReversed()) {
                    val outcome = client.move(
                        NasPath.of(move.quarantinePath),
                        NasPath.of(move.originPath)
                    )
                    when (outcome) {
                        is NasOutcome.Success -> {
                            restoredPaths += move.originPath
                            // r773（用户报障「撤销后列表出现、刷新就没了」）：撤销把文件搬回 originPath，
                            // 以前只失效 quarantinePath 的目录快照 —— 原目录 mtime 仍「未变」，下次扫描
                            // 按旧快照（文件已不在）跳过该目录 ⇒ 刷新后条目又消失。两个方向都必须失效。
                            invalidateSnapshots(setOf(move.quarantinePath, move.originPath))
                            onQuarantineCountDelta(-1)
                            runCatching { recordCleanupStats(-1) }
                        }
                        is NasOutcome.Failed -> {
                            failures++
                            log(
                                "LqQuarantine",
                                "undo ${move.quarantinePath} -> ${move.originPath} : ${outcome.lastError}"
                            )
                        }
                    }
                }
                // r779：搬完立刻按路径问磁盘（一个目录一次 Depth:1），把条目当场并回清单。
                if (restoredPaths.isNotEmpty()) {
                    pathAdded = mergeRestoredPaths(client, restoredPaths)
                    log("LqQuarantine", "undo merge by path: +$pathAdded")
                }
            }
            QuarantineListCache.invalidate()
        } catch (e: Exception) {
            log("LqQuarantine", "undo threw: ${e.message ?: e.javaClass.simpleName}")
            failures++
        }
        // 全部搬回才算成功；部分失败保留现场（用户可以去隔离区逐张放回）。
        if (failures == 0) {
            // r762（用户报障「撤销后在 NAS 独有里面也没有」）：文件搬回去了，清单也得同步跟着回去。
            restoreUndoneEntries()
            lastMoves = emptyList()
            // r779：按路径合并已经当场生效时**不再**整轮重扫 —— 重扫要几秒到几十秒，
            // 用户看到的正是「过一会儿才出现」。只有路径合并取不到料时才退回重扫兜底。
            if (pathAdded == 0) repairBacklogFromDisk()
            true
        } else {
            false
        }
    }

    private companion object {
        /** r765：按原路径留底的隔离条目上限 —— 够覆盖一次牌堆/查看器操作，不让它无限长。 */
        private const val MAX_UNDO_ORIGIN_PATHS = 500
    }
}
