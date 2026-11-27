package com.liangqing.photos.app

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.liangqing.photos.nas.DirSnapshots
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasDates
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.tabula.v3.R
import com.tabula.v3.data.repository.DupVerdictSignature
import com.tabula.v3.data.repository.DupVerdictStore
import com.tabula.v3.data.repository.NasContentCheck
import com.tabula.v3.data.repository.NasDuplicatePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * task: step1-dup —— 「NAS 内重复组」这一块的完整 UI 状态。
 *
 * 从 [NasSyncViewModel] 原位搬出：字段与默认值一字未改，只是收进一个 @Immutable 快照。
 * 每次变更都是 copy 一份新的，Compose 读快照里的字段和以前读 `mutableStateOf` 等价。
 */
@Immutable
internal data class NasDuplicateUiState(
    /** 上次扫描快照里的重复组（按字节大小分组，已剔除「整组保留」的组）。 */
    val groups: List<NasDuplicatePolicy.Group> = emptyList(),
    val loading: Boolean = false,
    val loadedAtMillis: Long? = null,
    /** 已「整组保留」的组数（清单里不再出现；可在页面撤销）。 */
    val keptCount: Int = 0,
    val expanded: Boolean = false,
    /** 组级隔离进度（正在搬第 x / y 个副本）；null = 没在跑。 */
    val quarantineProgress: Pair<Int, Int>? = null,
    /** 组级隔离回执（写进报告展开区，离开页面不清）；null = 无。 */
    val actionMessage: String? = null,
    val verify: DupVerifyState = DupVerifyState(),
    /** 组（按 sizeBytes 键）→ 首尾抽样结论。没校验过的组不在表里（= 只保证大小相同）。 */
    val groupVerdicts: Map<Long, NasContentCheck.Verdict> = emptyMap(),
    /** 文件路径 → 解码出的像素尺寸（只对校验过的组有值；非图片/拿不到就没有这一项）。 */
    val imageSizes: Map<String, Pair<Int, Int>> = emptyMap()
)

/**
 * task: step1-dup —— 校验结论 / 「整组保留」签名的存取口。
 *
 * 生产实现是 [StoreBackedDupVerdicts]（SharedPreferences，见 `DupVerdictStore`）；
 * 抽这一层是为了让 [NasDuplicateActions] 能在纯 JVM 单测里直接构造，不必拉起 Android Context。
 */
internal interface DupVerdicts {
    fun load(): Map<String, NasContentCheck.Verdict>
    fun put(signature: String, verdict: NasContentCheck.Verdict)
    fun retainOnly(signatures: Set<String>)
    fun loadKeptGroups(): Set<String>
    fun putKeptGroup(signature: String)
    fun clearKeptGroups()
}

internal class StoreBackedDupVerdicts(private val store: DupVerdictStore) : DupVerdicts {
    override fun load(): Map<String, NasContentCheck.Verdict> = store.load()
    override fun put(signature: String, verdict: NasContentCheck.Verdict) = store.put(signature, verdict)
    override fun retainOnly(signatures: Set<String>) = store.retainOnly(signatures)
    override fun loadKeptGroups(): Set<String> = store.loadKeptGroups()
    override fun putKeptGroup(signature: String) = store.putKeptGroup(signature)
    override fun clearKeptGroups() = store.clearKeptGroups()
}

/**
 * task: step1-dup —— 「NAS 内重复组」的处置动作：盘点 / 整组保留 / 移入隔离区 / 内容校验。
 *
 * 从 [NasSyncViewModel] 原位搬出（r252 / r638 / r644 / r668 那几段）。**不是 ViewModel**：
 * 它是一个被 ViewModel 持有的普通类，凭构造参数里的回调读写宿主状态 —— 不持有 ViewModel，
 * 也不直接碰宿主的 state / proposed / 隔离区计数，因此可以在单测里用假实现直接构造。
 *
 * 行为与搬出前逐行一致：只 MOVE 不删除；失败不摘项；写回执的时机与文案都没改。
 */
internal class NasDuplicateActions(
    private val scope: CoroutineScope,
    private val verdicts: DupVerdicts,
    /** 取一条资源文案（宿主是 AndroidViewModel，资源通过回调注入，便于单测）。 */
    private val strings: (Int, Array<out Any>) -> String,
    /** 上次扫描的目录快照（本地 Room，不打网络）。 */
    private val loadSnapshotDirs: suspend () -> DirSnapshots,
    private val isEnabled: () -> Boolean,
    private val isConfigured: () -> Boolean,
    /** 当前照片根：宿主的 activeRoot 优先，没有才退回偏好里配置的根。 */
    private val photosRoot: () -> NasPath?,
    private val configuredQuarantineRoot: () -> NasPath?,
    /** 宿主的 withClient（建连、执行、异常转 Failed state、收尾关闭）。 */
    private val runWithClient: suspend (suspend (NasClient) -> Unit) -> Unit,
    private val currentState: () -> SyncUiState,
    private val onStateChanged: (SyncUiState) -> Unit,
    /** 宿主作废目录快照（会带上备份根 / 隔离区根当祖先链边界）。 */
    private val invalidateSnapshots: suspend (Set<String>) -> Unit,
    /** 宿主更新隔离区计数（内存 + 偏好成对写）。 */
    private val onQuarantineCountDelta: (Int) -> Unit,
    private val urlFor: (String) -> String,
    private val authHeader: () -> String
) {

    var uiState: NasDuplicateUiState by mutableStateOf(NasDuplicateUiState())
        private set

    /** 已「整组保留」的签名（持久化在 [DupVerdicts] 里，这里只是本进程的镜像）。 */
    private var keptSignatures: Set<String> = emptySet()

    /** 本进程内是否已经盘点过（默认只盘一次，避免每次进图库都读全树快照）。 */
    private var loadedOnce = false

    // task: dup-actions-fix —— 复位点挪到动作真正收尾之后（见 quarantineDuplicateVictims），
    // 那时协程可能已从别的调度器恢复，而点击检查在宿主线程：跨线程可见性靠 @Volatile。
    @Volatile
    private var quarantineRunning = false

    private fun ui(@StringRes id: Int, vararg args: Any): String = strings(id, args)

    /**
     * r668（用户报障：选中同组所有照片后「整组保留」不起作用）：
     * 保留 = 一个决定，组要从清单里消失，并持久化（重启/重盘都不回来）；可整体撤销。
     * 非破坏性动作，不需要二次确认。
     */
    fun keepDuplicateGroups(groups: List<NasDuplicatePolicy.Group>) {
        if (groups.isEmpty()) return
        groups.forEach { verdicts.putKeptGroup(DupVerdictSignature.of(it)) }
        keptSignatures = verdicts.loadKeptGroups()
        val removedSizes = groups.map { it.sizeBytes }.toSet()
        uiState = uiState.copy(
            keptCount = keptSignatures.size,
            groups = uiState.groups.filterNot { it.sizeBytes in removedSizes },
            actionMessage = ui(R.string.nasx_dup_kept_groups, groups.size)
        )
    }

    /** 撤销全部「整组保留」：重新按快照分组。 */
    fun clearKeptDuplicateGroups() {
        verdicts.clearKeptGroups()
        keptSignatures = emptySet()
        uiState = uiState.copy(keptCount = 0)
        loadNasDuplicates(force = true)
        // task: nas-sync-i18n —— 这一句只是页面内回执（NasDuplicateGroupsScreen 的提示条），
        // 不走 NasReceiptPolicy.fromLegacyText，改英文不会让回执类型退化。
        uiState = uiState.copy(actionMessage = ui(R.string.nasx_dup_undo_all))
    }

    /**
     * r272：报告行的展开状态提到这里（以前放在 Composable 的局部 `remember` 里，首次点击
     * 触发异步盘点后状态丢失，表现为「点了没反应、要点两次」）。配合 [NasDuplicateUiPolicy]
     * 决定何时盘点与显示什么。
     */
    fun toggleNasDupExpanded() {
        val wasExpanded = uiState.expanded
        uiState = uiState.copy(expanded = !wasExpanded)
        if (NasDuplicateUiPolicy.shouldLoadAfterToggle(
                wasExpanded = wasExpanded,
                groupsEmpty = uiState.groups.isEmpty(),
                loading = uiState.loading
            )
        ) {
            loadNasDuplicates()
        }
    }

    // ===== r638（用户拍板）：NAS 重复文件处置动作 —— 冗余副本一键移入隔离区 =====

    /**
     * 把一组重复的**冗余副本**移入 NAS 隔离区。留哪份：按路径排序后的第一份（字节完全相同，
     * 留哪份无内容差异；路径序稳定可预期，UI 写明）。其余副本逐个 MOVE 到
     * `隔离区根/动作年月/原相对路径`（与 `SyncExecutor` 隔离路径规则同源——保留原相对路径
     * 以便在隔离区放回原位）。
     *
     * 红线保持：只 MOVE 不删除（彻底删除要你自己在 NAS 厂商的 App / 网页里做）；失败不摘项（r486 口径），
     * 逐项成功才从快照摘行；报告是快照时点数据，文件已被人为移走时该副本记失败留在原地。
     */
    fun quarantineDuplicateGroup(group: NasDuplicatePolicy.Group) {
        val sorted = group.members.map { it.path }.filter { it.isNotBlank() }.distinct().sorted()
        if (sorted.size < 2) {
            uiState = uiState.copy(actionMessage = ui(R.string.nasx_dup_single_member))
            return
        }
        quarantineDuplicateVictims(sorted.drop(1), keepHint = sorted.first())
    }

    /**
     * r642：「图库 → NAS 清单 → NAS 重复」页的批量隔离。
     *
     * 清单里每一条都是**冗余副本**（每组被保留的那份不在列表里），所以按路径隔离
     * 也不会把一组的最后一份搬走 —— 与 [quarantineDuplicateGroup] 同一条红线。
     *
     * task: dup-actions-fix 核实结论：「这条靠 UI 保证」**并不严格成立**。组卡把保留集取消到空时
     * （`NasDuplicateKeepPlan.victimsOf` 返回整组）本方法会收到整组路径，整组搬走，且没有二次确认。
     * 想在本层按清单自检（读 `uiState.groups` 零 IO 即可，不动数据模型）技术上很便宜，但会把这种
     * 「整组都不要」静默变成「留一份」，与界面文案「整组都不要」冲突 —— 所以**这里不硬加**：
     * 正确的收口在调用方（保留集为空 → 走 [quarantineDuplicateWholeGroup] 那条带确认的整组入口）。
     */
    fun quarantineDuplicatePaths(paths: Collection<String>) {
        val victims = paths.filter { it.isNotBlank() }.distinct()
        if (victims.isEmpty()) return
        quarantineDuplicateVictims(victims, keepHint = null)
    }

    /**
     * r651（用户要求「考虑到整组照片都不要的情况」）：整组都不要 —— 这一组的每一份都进隔离区，
     * **一份不留**。与「保留这份、其余移隔离」是两种意图，回执文案必须分开写，
     * 否则用户看到「每组仍留一份」会以为还留着一张。
     *
     * 红线不变：只 MOVE 进隔离区（可放回），不删除。
     */
    fun quarantineDuplicateWholeGroup(group: NasDuplicatePolicy.Group) {
        val paths = group.members.map { it.path }.filter { it.isNotBlank() }.distinct()
        if (paths.isEmpty()) {
            uiState = uiState.copy(actionMessage = ui(R.string.nasx_dup_group_no_victim))
            return
        }
        quarantineDuplicateVictims(paths, keepHint = null, receiptNote = ui(R.string.nasx_dup_note_none_kept))
    }

    /** r651：批量「整组都不要」——多选若干组，全部副本一起进隔离区。 */
    fun quarantineDuplicateWholeGroups(groups: List<NasDuplicatePolicy.Group>) {
        val paths = com.liangqing.photos.deck.NasDuplicateBatchPlan.allOf(groups)
        if (paths.isEmpty()) return
        quarantineDuplicateVictims(paths, keepHint = null, receiptNote = ui(R.string.nasx_dup_note_none_kept))
    }

    private fun quarantineDuplicateVictims(
        victims: List<String>,
        keepHint: String?,
        receiptNote: String? = null
    ) {
        if (quarantineRunning) return
        if (!isEnabled() || !isConfigured()) {
            uiState = uiState.copy(actionMessage = ui(R.string.nasx_err_not_configured_isolate))
            return
        }
        val root = photosRoot() ?: run {
            uiState = uiState.copy(actionMessage = ui(R.string.nasx_err_root_missing))
            return
        }
        val quarantineRoot = configuredQuarantineRoot()
            ?: root.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
        quarantineRunning = true
        val stateBefore = currentState()
        scope.launch {
            val month = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")
                .format(java.time.LocalDate.now())
            val moved = mutableListOf<String>()
            val failures = mutableListOf<String>()
            // task: dup-actions-fix —— 外层 try 一直包到「重盘 + 写回执」之后，
            // 复位放进最外层 finally：以前在搬运结束的那个 finally 里就复位，
            // 收尾窗口（作废快照 / 重盘 / 写回执还在跑）里第二次隔离能挤进来，
            // 两条动作的 actionMessage 与重盘结果互相覆盖（数据不损坏，只是回执可能串）。
            try {
                try {
                    runWithClient { client ->
                        withContext(Dispatchers.IO) {
                            victims.forEachIndexed { idx, path ->
                                uiState = uiState.copy(quarantineProgress = Pair(idx + 1, victims.size))
                                val destination = NasDuplicatePolicy
                                    .quarantinePathFor(quarantineRoot, month, root, path)
                                val ensure = client.ensureCollection(destination.parent())
                                if (ensure is NasOutcome.Failed) {
                                    failures += ui(R.string.nasx_dup_fail_mkdir, path, ensure.lastError)
                                    return@forEachIndexed
                                }
                                when (val outcome = client.move(NasPath.of(path), destination)) {
                                    is NasOutcome.Success -> moved += path
                                    is NasOutcome.Failed ->
                                        failures += ui(R.string.nasx_dup_fail_reason, path, outcome.lastError)
                                }
                            }
                        }
                    }
                } finally {
                    // withClient 会把异常吞成 Failed state；报告页不该被换成错误页。
                    if (currentState() is SyncUiState.Failed && stateBefore !is SyncUiState.Failed) {
                        onStateChanged(stateBefore)
                    }
                    // 进度条要随搬运结束收起（这一步不是「动作结束」）。
                    uiState = uiState.copy(quarantineProgress = null)
                }
                if (moved.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        invalidateSnapshots(moved.toSet())
                    }
                    // 隔离区多了 N 个文件：缓存计数与图库四瓦片立刻跟上（markSynced 同源）。
                    QuarantineListCache.invalidate()
                    onQuarantineCountDelta(moved.size)
                    // 搬走的那批要从重复清单里消失 —— 这里必须重盘，不能走「每进程一次」的防抖。
                    loadNasDuplicates(force = true)
                }
                uiState = uiState.copy(
                    actionMessage = when {
                        failures.isEmpty() && moved.isNotEmpty() ->
                            ui(R.string.nasx_dup_moved_head, moved.size) + when {
                                receiptNote != null -> ui(R.string.nasx_dup_note_wrap, receiptNote)
                                keepHint != null -> ui(R.string.nasx_dup_note_keep, keepHint)
                                else -> ui(R.string.nasx_dup_note_one_each)
                            } + ui(R.string.nasx_dup_moved_tail)
                        failures.isEmpty() -> ui(R.string.nasx_dup_nothing_moved)
                        else -> ui(R.string.nasx_dup_partial_head, moved.size, failures.size) +
                            failures.take(3).joinToString("\n") +
                            if (failures.size > 3) ui(R.string.nasx_dup_partial_more, failures.size) else ""
                    }
                )
            } finally {
                quarantineRunning = false
            }
        }
    }

    /**
     * r642：盘点重复副本。数据源是本地全树快照，不打网络；
     * 默认**每个进程只做一次**（图库瓦片与设置页行都会调）—— 用户拉刷新或点「重新盘点」
     * 传 `force = true`，隔离完也会走一次（那里需要新结果）。
     */
    fun loadNasDuplicates(force: Boolean = false) {
        if (uiState.loading) return
        if (!force && loadedOnce) return
        if (!isEnabled() || !isConfigured()) return
        scope.launch {
            uiState = uiState.copy(loading = true)
            try {
                val snapshots = loadSnapshotDirs()
                val items = snapshots.values.flatMap { snapshot ->
                    snapshot.entries.map {
                        NasDuplicatePolicy.Entry(
                            path = it.path.value,
                            displayName = it.displayName,
                            sizeBytes = it.sizeBytes ?: 0L,
                            modifiedAtMillis = it.lastModified?.let(NasDates::parseMillis)
                        )
                    }
                }
                // r668（用户报障：整组保留「不起作用」）：保留过的组永久移出清单（可撤销）。
                keptSignatures = verdicts.loadKeptGroups()
                uiState = uiState.copy(keptCount = keptSignatures.size)
                uiState = uiState.copy(
                    groups = NasDuplicatePolicy.groupBySize(items)
                        .filterNot { DupVerdictSignature.of(it) in keptSignatures }
                )
                // r663：校验结论持久化 —— 按「大小 + 路径 + 修改时间」签名命中，文件没变不重跑。
                val signatures = uiState.groups.map { group ->
                    group.sizeBytes to DupVerdictSignature.of(group)
                }
                val cached = verdicts.load()
                uiState = uiState.copy(
                    groupVerdicts = signatures.mapNotNull { (size, sig) ->
                        cached[sig]?.let { size to it }
                    }.toMap()
                )
                verdicts.retainOnly(signatures.map { it.second }.toSet())
                uiState = uiState.copy(loadedAtMillis = System.currentTimeMillis())
                // task: dup-actions-fix —— 「本进程已盘过」只在真正盘成功后才记。
                // 以前写在 launch 之前：异常 / 取消后这一位永远为真，本进程再也不会自动盘点
                // （只能等用户手动 force）。
                loadedOnce = true
            } catch (_: Exception) {
                // task: dup-actions-fix —— 清单与时间戳成对清：只清 groups 会留下
                // 「盘点于 X + 空清单」的矛盾界面。
                uiState = uiState.copy(groups = emptyList(), loadedAtMillis = null)
            } finally {
                uiState = uiState.copy(loading = false)
            }
        }
    }

    // ===== r644：重复组的内容校验（首尾各 256 KB 抽样） =====

    /**
     * 校验重复组的内容：每份文件拉头 256 KB + 尾 256 KB 算 SHA-256，同组摘要全等才算
     * 「首尾抽样一致」。
     *
     * 为什么由用户触发而不是进页就自动跑：一组 N 份就是 2N 次 Range 请求，真机 NAS 上
     * 上百个副本一次就是几百个请求、几十 MB 流量。页面把按钮和代价一起写出来，用户决定。
     *
     * [groupsToCheck] 为空 = 校验当前清单全部组（单组「校验内容」传一条进来）。
     */
    fun verifyDuplicateGroups(groupsToCheck: List<NasDuplicatePolicy.Group>? = null) {
        if (uiState.verify.running) return
        if (!isEnabled() || !isConfigured()) {
            uiState = uiState.copy(verify = uiState.verify.copy(note = ui(R.string.nasx_err_verify_not_configured)))
            return
        }
        val targets = (groupsToCheck ?: uiState.groups)
            .filter { it.members.size >= 2 }
            .distinctBy { it.sizeBytes }
        if (targets.isEmpty()) {
            uiState = uiState.copy(verify = DupVerifyState(note = ui(R.string.nasx_verify_nothing)))
            return
        }
        uiState = uiState.copy(verify = DupVerifyState(running = true, total = targets.size))
        scope.launch {
            val verdictsById = uiState.groupVerdicts.toMutableMap()
            val sizes = uiState.imageSizes.toMutableMap()
            var done = 0
            var same = 0
            var differs = 0
            var unknown = 0
            try {
                for (group in targets) {
                    val samples = com.liangqing.photos.nas.mapLimited(group.members, limit = 3) { member ->
                        member.path to com.liangqing.photos.nas.NasContentProbe.sample(
                            url = urlFor(member.path),
                            authHeader = authHeader(),
                            sizeBytes = if (member.sizeBytes > 0L) member.sizeBytes else group.sizeBytes
                        )
                    }
                    samples.forEach { (path, sample) ->
                        if (sample != null && sample.width > 0 && sample.height > 0) {
                            sizes[path] = sample.width to sample.height
                        }
                    }
                    val verdict = NasContentCheck.verdict(
                        samples.map { it.second?.digest }
                    )
                    verdictsById[group.sizeBytes] = verdict
                    verdicts.put(DupVerdictSignature.of(group), verdict)
                    when (verdict) {
                        NasContentCheck.Verdict.SAME -> same += 1
                        NasContentCheck.Verdict.DIFFERS -> differs += 1
                        NasContentCheck.Verdict.UNKNOWN -> unknown += 1
                    }
                    done += 1
                    uiState = uiState.copy(
                        verify = DupVerifyState(
                            running = true, done = done, total = targets.size,
                            same = same, differs = differs, unknown = unknown
                        )
                    )
                }
            } finally {
                uiState = uiState.copy(
                    groupVerdicts = verdictsById,
                    imageSizes = sizes,
                    verify = DupVerifyState(
                        running = false, done = done, total = targets.size,
                        same = same, differs = differs, unknown = unknown,
                        note = ui(R.string.nasx_verify_done_head, done, same) +
                            (if (differs > 0) ui(R.string.nasx_verify_differs, differs) else "") +
                            (if (unknown > 0) ui(R.string.nasx_verify_unknown, unknown) else "") +
                            ui(R.string.nasx_note_end)
                    )
                )
            }
        }
    }

    // ===== r663：进页自动校验（只跑还没有结论的组） =====

    /**
     * 重复页进入时自动调：只校验**没有结论**的组（内存里没有、持久化缓存里也没有）。
     * 结论按签名持久化，文件没变时这里直接空转；页面离开不影响，重进会续跑剩下的。
     */
    fun autoVerifyUnchecked(allGroups: List<NasDuplicatePolicy.Group>) {
        if (uiState.verify.running) return
        val todo = allGroups.filter {
            it.members.size >= 2 && uiState.groupVerdicts[it.sizeBytes] == null
        }
        if (todo.isEmpty()) return
        verifyDuplicateGroups(todo)
    }
}
