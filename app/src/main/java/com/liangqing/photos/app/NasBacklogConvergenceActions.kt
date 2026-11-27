package com.liangqing.photos.app

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.sync.AutoIsolateResume
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.BacklogPlanner
import com.liangqing.photos.sync.NasStaleEntries
import com.liangqing.photos.sync.SyncPolicy
import com.liangqing.photos.sync.hidingIgnored
import com.liangqing.photos.sync.hidingQuarantinedNas
import com.tabula.v3.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// task: step2 —— 「清单收敛」这一块从 NasSyncViewModel 原位搬出。
// 原文里 applyPruned 的注释就写明「口径与 applyIgnored 同源」：两者都只收敛本地清单、
// NAS 文件零改动（忽略 = 用户声明不要；失效核对 = 磁盘上已经没有了），因此归成一个类。

/**
 * task: step2 —— 收敛动作的可观察状态。
 *
 * 每次变更 copy 一份新的；宿主只留同名 getter 转调，UI 读法与以前读 `mutableStateOf` 等价。
 */
@Immutable
internal data class NasConvergenceUi(
    /** 失效条目核对进度（按父目录 PROPFIND，不是逐文件请求）。 */
    val pruneProgress: PruneProgress = PruneProgress(),
    /** 已忽略的条目数（集合大小）。 */
    val ignoredCount: Int = 0,
    /** 缓存态已排队、正在补扫的隔离项数（0 = 没有排队）。 */
    val autoIsolateQueued: Int = 0
)

/**
 * task: step2 —— 忽略名单的存取口。
 *
 * 生产实现直接读写 [NasPreferences.ignoredIdentities]；抽这一层是为了让
 * [NasBacklogConvergenceActions] 能在纯 JVM 单测里直接构造，不必拉起 Android Context。
 */
internal interface IgnoredIdentityStore {
    fun load(): Set<String>
    fun save(keys: Set<String>)
}

/**
 * task: step2 —— 清单三载体的读写口（proposed / state / stickyBacklog）。
 *
 * 这三个载体由宿主的 `updateBacklog` 唯一写口维护；收敛动作只通过这个接口去读写，
 * 因此不需要持有 ViewModel，也不会绕过三写不变式。
 */
internal interface BacklogCarriers {
    val current: BacklogReport?
    val proposal: ProposedSync?
    val uiState: SyncUiState
    val sticky: BacklogReport?

    /** 等价于宿主的 `updateBacklog(next, planned, proposal)`。 */
    fun land(next: BacklogReport?, planned: SyncUiState.Planned? = null, proposal: ProposedSync? = null)

    /** 等价于宿主的 `updateState(next)`。 */
    fun setState(next: SyncUiState)

    /** 只改粘性清单（图库四瓦片读它）。 */
    fun setSticky(next: BacklogReport?)
}

/**
 * task: step2 —— 「清单收敛」动作：忽略名单 / 失效条目核对。
 *
 * 从 [NasSyncViewModel] 原位搬出（r304 / r486 / r487 / r614 / r775 / r780 那几段）。
 * **不是 ViewModel**：凭构造参数里的回调读写宿主状态，不持有 ViewModel，
 * 也不直接碰宿主的 state / proposed / 隔离区计数，因此可在单测里用假实现直接构造。
 *
 * 行为与搬出前逐行一致：只改本地清单 + Room 缓存，NAS 文件零改动；
 * 自动核对（silent）不发回执，手动核对才发。
 */
internal class NasBacklogConvergenceActions(
    private val scope: CoroutineScope,
    /** 取一条资源文案（宿主是 AndroidViewModel，资源通过回调注入，便于单测）。 */
    private val strings: (Int, Array<out Any>) -> String,
    private val carriers: BacklogCarriers,
    private val policy: () -> SyncPolicy,
    /** 宿主的 `ProposedSync.planned()`（要用 buildPreview / lastProbe 等宿主私有状态）。 */
    private val plannedFor: (ProposedSync) -> SyncUiState.Planned,
    /** 当前照片根：宿主的 activeRoot 优先，没有才退回偏好里配置的根。 */
    private val configuredRoot: () -> NasPath?,
    /** 宿主的 withClient（建连、执行、异常转 Failed state、收尾关闭）。 */
    private val runWithClient: suspend (suspend (NasClient) -> Unit) -> Unit,
    /** 宿主作废目录快照（会带上备份根 / 隔离区根当祖先链边界）。 */
    private val invalidateSnapshots: suspend (Set<String>) -> Unit,
    /** 从 Room 积压缓存里摘掉这些身份。 */
    private val removeNasOnlyFromCache: suspend (Set<String>) -> Unit,
    /** 写回执（界面消费后清空）。 */
    private val onOutcome: (NasActionOutcome) -> Unit,
    /** 扫描收尾后按排队意图续做隔离（宿主的 cleanBacklog）。 */
    private val onCleanBacklog: (Set<String>) -> Unit,
    /**
     * 诊断日志。默认走 android.util.Log；单测传空实现 —— 否则 android.jar 的桩会抛
     * "Method i in android.util.Log not mocked"（本项目没有开 returnDefaultValues）。
     */
    private val log: (tag: String, message: String) -> Unit = { tag, message ->
        android.util.Log.i(tag, message)
    },
    private val ignored: IgnoredIdentityStore
) {

    var uiState: NasConvergenceUi by mutableStateOf(
        NasConvergenceUi(ignoredCount = ignored.load().size)
    )
        private set

    /**
     * r614（用户报障③）：启动自动清理失效条目的进程级闸门。
     * restoreCachedBacklog 在牌堆/同步页/图库多处都会被调，没有这个闸每翻一页就核对一遍 NAS。
     * true = 本进程已试过一次（用户原话「每次启动APP自动清理」⇒ 每进程一次即可）。
     */
    private var autoPruneAttempted = false

    /**
     * r491（P1-2 用户拍板 A）：缓存态点了隔离但被拒时记下的身份意图。
     * 扫描成功收尾后核对——身份仍在 NAS 独有清单里就自动续做（宿主 cleanBacklog），
     * 已经不在（被别的入口处理过）就丢弃并留日志。空 = 没有待续做的意图。
     */
    private var pendingAutoIsolate: Set<String>? = null

    /**
     * r594：自动续做时被跳过的项数说明，拼进这次隔离的 Done 回执里后即清空。
     * 只有「缓存态点了隔离 → 补扫 → 部分项已不在」这条路径会写它。
     */
    private var resumeSkippedNote: String? = null

    private fun ui(@StringRes id: Int, vararg args: Any): String = strings(id, args)

    /**
     * 把一批身份标为"忽略"：不再出现在任何清单里，也不再被算作差异。
     *
     * 只是记账，不动任何文件 —— 这是历史累积里唯一"零风险"的处置方式，
     * 所以放在最前面：用户常常先要的是"别再来烦我"，而不是删除。
     */
    fun ignoreIdentities(identityKeys: Set<String>) {
        if (identityKeys.isEmpty()) return
        val merged = ignored.load() + identityKeys
        ignored.save(merged)
        applyIgnored(merged)
    }

    /** 清空忽略名单：让所有差异重新出现。 */
    fun clearIgnoredIdentities() {
        ignored.save(emptySet())
        applyIgnored(emptySet())
    }

    /**
     * r304：把忽略名单落到**各处**，不只是 `state`。
     *
     * `currentBacklog` 的第一优先级是 `proposed?.backlog`，以前这里只更新 `state`
     * ⇒ 界面「已忽略 N 项」的计数涨了、清单数量却纹丝不动（设备实测 228 项不变）。
     *
     * - 有 `proposed`（本次会话刚扫过）：重新 analyze，proposed 与 state 一起换。
     * - 只有缓存态（`restoreCachedBacklog` 造的 Planned，`proposed == null`）：没有 `observed`
     *   可以重算，按同一口径过滤现有报告（[hidingIgnored]）。
     */
    private fun applyIgnored(ignoredKeys: Set<String>) {
        uiState = uiState.copy(ignoredCount = ignoredKeys.size)
        val proposal = carriers.proposal
        if (proposal != null) {
            val refreshed = proposal.copy(
                backlog = BacklogPlanner.analyze(
                    proposal.observed, policy(), ignoredKeys
                )
            )
            // task: nas-step0 —— 重算出的新清单落地：proposed 整份换、state 强制换新预览、
            // stickyBacklog 跟着换（r481：忽略也是瓦片可见的变化）。
            carriers.land(
                refreshed.backlog,
                planned = plannedFor(refreshed),
                proposal = refreshed
            )
            return
        }
        when (val current = carriers.uiState) {
            is SyncUiState.Planned -> {
                val filtered = current.backlog.hidingIgnored(ignoredKeys)
                // task: nas-step0 —— 缓存态：state 与 stickyBacklog 一起换（proposed 本来为 null）。
                // r486：以前这里写的是 `current.backlog`（**没过滤**的那份）——
                // 图库四瓦片读 stickyBacklog，于是「忽略了 1 项」瓦片计数还是旧的。
                carriers.land(filtered, planned = current.copy(backlog = filtered))
            }
            // r486：点过隔离失败后 state 会是 Failed(previous=上一份 Planned)，而
            // currentBacklog 优先读 previous —— 只改 stickyBacklog 不生效（模拟器实测：
            // 忽略后本页 228 项纹丝不动，退回重进才变 227）。
            is SyncUiState.Failed -> {
                val prev = current.previous
                if (prev != null) {
                    val filtered = prev.backlog.hidingIgnored(ignoredKeys)
                    carriers.setState(current.copy(previous = prev.copy(backlog = filtered)))
                    // 此时 state 是 Failed ⇒ 只补 stickyBacklog。
                    carriers.land(filtered)
                } else {
                    // task: nas-step0 C 类（有意保留）：只有 stickyBacklog 这一份载体（中间态）。
                    carriers.setSticky(carriers.sticky?.hidingIgnored(ignoredKeys))
                }
            }
            // 缓存态但 state 已不是 Planned（Idle / BacklogCleaned）：清单由 stickyBacklog 支撑。
            // task: nas-step0 C 类（有意保留）：同上，只补 stickyBacklog 这一份。
            else -> carriers.setSticky(carriers.sticky?.hidingIgnored(ignoredKeys))
        }
    }

    /**
     * r491：缓存态点了隔离但被拒——**记下意图**，扫描完成后自动续做，不让用户再点一次。
     * 勾中的身份 key（displayName@size）跨扫描稳定，可直接比对。
     */
    fun queueAutoIsolate(identityKeys: Set<String>) {
        pendingAutoIsolate = identityKeys
        uiState = uiState.copy(autoIsolateQueued = identityKeys.size)
    }

    /** 隔离回执拼装时取走「续做跳过」说明；发出去就清掉，别串到下一次隔离（r594）。 */
    fun takeResumeSkippedNote(): String? {
        val note = resumeSkippedNote
        resumeSkippedNote = null
        return note
    }

    /**
     * r491：扫描成功收尾后核对队列里的隔离意图 —— 身份仍在 NAS 独有清单里才自动续做，
     * 已经不在就丢弃并留日志；r594 要求把跳过的项说出来，不让用户以为「点了没反应」。
     *
     * 失败轮（state 不是 Planned）保留意图等下次，不清队列。
     */
    fun resumeAutoIsolateIfReady() {
        val pending = pendingAutoIsolate ?: return
        if (carriers.uiState !is SyncUiState.Planned) return
        pendingAutoIsolate = null
        uiState = uiState.copy(autoIsolateQueued = 0)
        val present = carriers.sticky?.nasOnly?.mapTo(HashSet()) { it.identity.key }
            ?: emptySet()
        val plan = AutoIsolateResume.plan(pending, present)
        // r594：跳过的项必须说出来。以前只写 logcat（dropped=N），界面看着就是
        // 「点了隔离，结果数字没变」——用户没法判断是失败还是本来就没了。
        resumeSkippedNote = if (plan.skipped.isEmpty()) null
        else ui(R.string.nasx_resume_skipped, plan.skipped.size)
        log("LqAutoResume", "resumed=${plan.run.size} skipped=${plan.skipped.size}")
        if (plan.hasWork) {
            onCleanBacklog(plan.run)
        } else {
            onOutcome(
                NasActionOutcome.Rejected(
                    resumeSkippedNote ?: ui(R.string.nasx_resume_nothing_left)
                )
            )
        }
    }

    /**
     * r614：缓存恢复后自动核对一次失效条目（每进程一次）。
     *
     * 调用点保留原来的两道前置：闸门没开过 **且** 缓存里确实有 NAS 独有条目。
     */
    fun attemptAutoPruneOnce(hasCandidates: Boolean) {
        if (autoPruneAttempted || !hasCandidates) return
        autoPruneAttempted = true
        pruneMissingNasEntries(silent = true)
    }

    /**
     * r775（用户报障「NAS 独有『失效条目核对』没有随扫描自动核对」）：扫描成功收尾后自动核对一次。
     *
     * 以前核对只挂在两条脆弱路径：r614 的「缓存恢复一次性」与 CollectionPages 的「进页自动补扫
     * 成功」（要 Wi-Fi + 15 分钟节流才置 autoScanStarted）。普通下拉 / 冷启动扫描收尾都不触发
     * ⇒ 用户感觉「核对没起作用」。这里在扫描收尾统一补一次，覆盖所有扫描入口。
     *
     * 安全：只读 PROPFIND、NAS 文件零改动（metadata-only，不下载照片本体）；不按计费网络跳过
     * （r775 用户拍板：量很小，且连的是自己的 NAS）；[pruneMissingNasEntries] 自带
     * `pruneProgress.running` 守卫，重复调用不会并跑。
     */
    fun autoPruneAfterScan() {
        if (carriers.uiState !is SyncUiState.Planned) return
        val backlog = carriers.sticky ?: return
        if (backlog.nasOnly.isEmpty() || uiState.pruneProgress.running) return
        // r775（用户拍板）：核对是 metadata-only —— 按父目录 PROPFIND 只列文件名/大小/日期，
        // 不下载照片本体；且连的是自己的 NAS（局域网内不走运营商流量）⇒ 不再按计费网络跳过。
        pruneMissingNasEntries(silent = true)
    }

    /**
     * r487：核对并清理「NAS 上已不存在」的幽灵条目。
     *
     * 按**父目录**发一次 PROPFIND（Depth:1）拿真实文件名集合复核清单路径：1883 项只落在
     * 百来个目录上，比逐文件请求快一个量级，也不会被单次网络抖动误判。目录探测失败一律
     * 跳过（[NasStaleEntries] 的安全红线）。只删本地清单/快照/缓存行，**NAS 文件零改动**。
     *
     * @param silent r780（真机实测）：自动跑（扫描收尾、进页）时**不许发回执** ——
     *   原来它会把「已把 N 项移入隔离区…撤销」那条回执顶掉，用户点到的「撤销」对应的其实是
     *   别的动作（甚至只是本地清单更新），于是「点了撤销没反应 / 两边都不见了」。
     *   手动点「核对」时才发回执。
     */
    // detekt SpreadOperator：必须 `*` 展开——`ui()` 是 vararg，回执带的是 Array，
    // 资源占位符数量随文案变，逐个数传要在两边写死上限。开销是复制 0~2 元素数组。
    // 抑制必须挂声明上：参数位置的 @Suppress 对表达式不生效（实测）。
    @Suppress("SpreadOperator")
    fun pruneMissingNasEntries(silent: Boolean = false) {
        if (uiState.pruneProgress.running) return
        val report = carriers.current ?: run {
            onOutcome(NasActionOutcome.Rejected(ui(R.string.nasx_prune_need_backlog)))
            return
        }
        val items = report.nasOnly
        if (items.isEmpty()) {
            onOutcome(NasActionOutcome.Rejected(ui(R.string.nasx_prune_nothing)))
            return
        }
        // r487：核对只需要「配置的备份根」，不需要本轮扫描结论。
        // 冷启动缓存态下 activeRoot 仍是 null（只有 scanAndPlan 会赋值），
        // 直接拿它会让按钮一按就回「连接没配好」——真机实测踩到。
        // 只要判空，不用它的值（detekt UnusedPrivateProperty 拦的就是"赋了不读"）。
        if (configuredRoot() == null) {
            onOutcome(
                NasActionOutcome.Rejected(
                    ui(R.string.nasx_prune_not_configured)
                )
            )
            return
        }
        val dirs = NasStaleEntries.directoriesOf(items)
        if (dirs.isEmpty()) {
            onOutcome(NasActionOutcome.Rejected(ui(R.string.nasx_prune_no_paths)))
            return
        }
        val stateBefore = carriers.uiState
        log("LqPrune", "start items=${items.size} dirs=${dirs.size}")
        uiState = uiState.copy(pruneProgress = PruneProgress(running = true, done = 0, total = dirs.size))
        scope.launch {
            val listed = HashMap<String, Set<String>>()
            val unknown = HashSet<String>()
            var done = 0
            runWithClient { client ->
                withContext(Dispatchers.IO) {
                    for (dir in dirs) {
                        val listing = runCatching { client.listDirectory(NasPath.of(dir)) }.getOrNull()
                        when (listing) {
                            is DirListing.Found -> {
                                val names = listing.entries
                                    .map { NasStaleEntries.fileNameOf(it.path.value) }
                                    .filter { it.isNotBlank() }
                                    .toHashSet()
                                // 空目录当"没读到"处理：宁可漏清，不把解析失败当成文件全没了。
                                if (names.isEmpty()) unknown += dir else listed[dir] = names
                            }
                            else -> unknown += dir
                        }
                        done += 1
                        withContext(Dispatchers.Main.immediate) {
                            uiState = uiState.copy(
                                pruneProgress = PruneProgress(running = true, done = done, total = dirs.size)
                            )
                        }
                    }
                }
            }
            // withClient 会把异常吞成 Failed；核对失败不该把当前清单换成错误页。
            if (carriers.uiState is SyncUiState.Failed && stateBefore !is SyncUiState.Failed) {
                carriers.setState(stateBefore)
            }
            val keys = NasStaleEntries.keysToPrune(items, listed, unknown)
            log("LqPrune", "done listed=${listed.size} unknown=${unknown.size} keys=${keys.size}")
            if (keys.isNotEmpty()) {
                applyPruned(keys)
                withContext(Dispatchers.IO) {
                    invalidateSnapshots(NasStaleEntries.pathsOf(items, keys))
                    removeNasOnlyFromCache(keys)
                }
            }
            uiState = uiState.copy(
                pruneProgress = PruneProgress(running = false, done = dirs.size, total = dirs.size)
            )
            // r780：自动核对一律不发回执 —— 否则会顶掉「已把 N 项移入隔离区…撤销」，
            // 用户点到的撤销对应的就是别的动作（真机实测踩到：回执变成「已清理 1 项失效条目」）。
            if (!silent) {
                val receipt = NasStaleEntries.result(keys.size, unknown.size)
                onOutcome(
                    NasActionOutcome.Done(
                        message = ui(receipt.resId, *receipt.args.toTypedArray()),
                        keys = keys
                    )
                )
            }
        }
    }

    /** r487：清理结果落到 proposed / state / stickyBacklog 三处，口径与 applyIgnored 同源。 */
    private fun applyPruned(keys: Set<String>) {
        val proposal = carriers.proposal
        if (proposal != null) {
            val filtered = proposal.backlog.hidingQuarantinedNas(keys)
            val refreshed = proposal.copy(backlog = filtered)
            // task: nas-step0 —— 三处一次对齐（proposed 整份换、state 换新预览、粘性跟着换）。
            carriers.land(filtered, planned = plannedFor(refreshed), proposal = refreshed)
            return
        }
        when (val current = carriers.uiState) {
            is SyncUiState.Planned -> {
                val filtered = current.backlog.hidingQuarantinedNas(keys)
                // task: nas-step0 —— 缓存态：state 与 stickyBacklog 一起换。
                carriers.land(filtered, planned = current.copy(backlog = filtered))
            }
            is SyncUiState.Failed -> {
                val prev = current.previous
                if (prev != null) {
                    val filtered = prev.backlog.hidingQuarantinedNas(keys)
                    carriers.setState(current.copy(previous = prev.copy(backlog = filtered)))
                    // 此时 state 是 Failed ⇒ 只补 stickyBacklog。
                    carriers.land(filtered)
                } else {
                    // task: nas-step0 C 类（有意保留）：只有 stickyBacklog 这一份载体（中间态）。
                    carriers.setSticky(carriers.sticky?.hidingQuarantinedNas(keys))
                }
            }
            // task: nas-step0 C 类（有意保留）：同上，只补 stickyBacklog 这一份。
            else -> carriers.setSticky(carriers.sticky?.hidingQuarantinedNas(keys))
        }
    }
}
