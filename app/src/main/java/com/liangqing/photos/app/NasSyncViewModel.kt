package com.liangqing.photos.app

import android.app.Application
import android.content.IntentSender
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.liangqing.photos.di.SyncGraph
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasConnectivityProbe
import com.liangqing.photos.nas.PathProbeReport
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.NasScanner
import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.WebDavConfig
import com.liangqing.photos.nas.WebDavNasClient
import com.liangqing.photos.phone.AndroidMediaRowSource
import com.liangqing.photos.phone.PhoneFolder
import com.liangqing.photos.phone.PhoneMediaSource
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.NasIsolationFeedback
import com.liangqing.photos.sync.NasStaleEntries
import com.liangqing.photos.sync.PhoneDeletion
import com.liangqing.photos.sync.SyncExecutor
import com.liangqing.photos.sync.SyncPolicy
import com.liangqing.photos.sync.hidingIgnored
import com.liangqing.photos.sync.hidingQuarantinedNas
import com.liangqing.photos.sync.restoringQuarantined
import com.liangqing.photos.sync.restoringQuarantinedNas
import com.tabula.v3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NasSyncViewModel(application: Application) : AndroidViewModel(application) {

    init {
        // r614（用户报障②）：缩略图磁盘二级缓存的目录在这里挂好（进程内一次）。
        com.liangqing.photos.cache.NasThumbDiskCache.install(application)
    }

    private val preferences = NasPreferences(application)
    private val index = SyncGraph.repository(application)
    private val cache = com.liangqing.photos.cache.NasBacklogCacheRepository(
        com.liangqing.photos.di.SyncGraph.backlogCache(application)
    )

    /** 目录级快照（B′ 增量扫描）：与积压缓存同库同生命周期。 */
    private val scanSnapshots = com.liangqing.photos.cache.NasScanSnapshotRepository(
        com.liangqing.photos.di.SyncGraph.backlogCache(application).snapshotDao()
    )
    /** r663：重复组内容校验结论的持久化（键 = 大小 + 路径 + 修改时间签名）。 */
    private val dupVerdictStore = com.tabula.v3.data.repository.DupVerdictStore(application)
    private val phoneDeleter = MediaStorePhoneDeleter(application.contentResolver)

    /**
     * task: nas-sync-i18n —— 取一条资源文案。
     *
     * 本类是 `AndroidViewModel`：走已有的 Application 拿资源，不新增构造参数
     * （新增 Context/Application 参数会牵动创建点，见 MainActivity 的 viewModel 工厂）。
     */
    private fun ui(@androidx.annotation.StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    // ===== r200 ④ 后台周期扫描 / ⑥ 执行断点 =====

    /** 必须是 Compose state：改了偏好却不重赋值，开关会「按下去弹回去」（nasEnabled 踩过同一个坑）。 */
    var schedule: com.liangqing.photos.nas.NasSchedule by mutableStateOf(preferences.schedule())
        private set

    fun updateSchedule(next: com.liangqing.photos.nas.NasSchedule) {
        preferences.updateSchedule(next)
        schedule = preferences.schedule()
        com.liangqing.photos.nas.NasScheduleManager.apply(getApplication<Application>(), schedule)
    }

    /** ⑥ 断点只用来展示；用户不点「继续上次」，[resumeKeys] 一直是空集，执行行为零变化。 */
    var checkpoint: com.liangqing.photos.sync.ExecutionCheckpoint by mutableStateOf(preferences.checkpoint())
        private set

    private var resumeKeys: Set<String> = emptySet()
    private var executionTotal: Int = 0

    fun offersResume(nowMillis: Long = System.currentTimeMillis()): Boolean =
        com.liangqing.photos.sync.ExecutionCheckpointPolicy.shouldOffer(checkpoint, nowMillis)

    /**
     * 点「继续上次」：记住已兑现的身份键，**重新扫描**生成新计划（不序列化旧计划，
     * NAS 状态可能已经变了），用户仍要看预览再确认执行 —— 符合「先看后动 / 默认不动」。
     */
    fun resumeLastExecution() {
        val cp = checkpoint
        if (!com.liangqing.photos.sync.ExecutionCheckpointPolicy.shouldOffer(cp, System.currentTimeMillis())) return
        resumeKeys = cp.completedKeys
        scanAndPlan()
    }

    private fun applyResumeKeys(proposal: ProposedSync): ProposedSync {
        if (resumeKeys.isEmpty()) return proposal
        val remaining = proposal.plan.actions.filterNot { actionIdentityKey(it) in resumeKeys }
        return proposal.copy(plan = proposal.plan.copy(actions = remaining))
    }

    private fun clearCheckpoint() {
        preferences.clearCheckpoint()
        checkpoint = preferences.checkpoint()
        resumeKeys = emptySet()
        executionTotal = 0
    }

    var state: SyncUiState by mutableStateOf(SyncUiState.Idle)
        private set

    /** 出错时用来保住上一份预览，四份清单不至于整个消失。 */
    private var lastPlanned: SyncUiState.Planned? = null

    private fun failedState(message: String): SyncUiState.Failed =
        SyncUiState.Failed(message, lastPlanned)

    /** 备份范围（手机文件夹）。空集合 = 全部，与 NasPreferences.syncFolders 同义。 */
    var syncFolders: Set<String> by mutableStateOf(preferences.syncFolders)
        private set

    /**
     * NAS 功能总开关。关掉后连接设置、扫描入口、「整理范围 → NAS」、图库里的 NAS 清单一律不出现。
     *
     * 必须是 Compose state：开关写进偏好后不重新赋值，界面就不会重组，
     * 表现是"按下去弹回去"（同步方向那三个开关踩过同一个坑）。
     */
    var nasEnabled: Boolean by mutableStateOf(preferences.nasSyncEnabled)
        private set

    fun updateNasEnabled(enabled: Boolean) {
        preferences.nasSyncEnabled = enabled
        nasEnabled = enabled
        if (!enabled) {
            // r267：先掐掉还在跑的扫描。否则它收尾时会把 state / 缓存 / 历史写回来，
            // 与刚关掉的开关打架。
            scanJob?.cancel()
            // 关掉时把扫描结论也放掉：留着它会让下次打开开关时看到一份不知何时扫出来的旧清单。
            // task: nas-step0 —— 三件套（proposed / stickyBacklog / state）整体清空，走同一写口。
            updateBacklog(null)
            activeRoot = null
            connectionStatus = ConnectionStatus.Unknown
            showingCachedBacklog = false
            cacheSavedAtMillis = null
        } else {
            ensureConnectionChecked()
            restoreCachedBacklog()
        }
    }

    /** 隔离区条数。打开图库就为一个计数跑 PROPFIND 不值得，先用上次读到的，进页面再刷新。 */
    var quarantineCount: Int by mutableStateOf(preferences.quarantineCount)
        private set

    /**
     * r760（用户报障「NAS 独有上滑隔离后点撤销，撤销失败」）：从「最近一次单张」改成「最近一次动作的全部去向」。
     *
     * 查看器上滑走的是批量路径 `cleanBacklog`，它以前一个路径都不记 —— 撤销拿到的永远是 null，
     * 直接回一句失败；若之前牌堆里隔离过一张，还会把那张错搬回来。现在两条路都往这里落真实 MOVE。
     */
    var lastNasQuarantineMoves by mutableStateOf<List<LastNasQuarantine>>(emptyList())
        private set

    /**
     * r774（用户报障「隔离区下滑还原后『手机上也要恢复吗』弹窗没了」）：隔离区牌堆下滑还原
     * 走的是本 VM（restoreFromDeckQuarantine），而弹窗状态在另一个 QuarantineViewModel，
     * 两 VM 不通信 ⇒ 这条路径永远不弹。这里把「刚放回的那条」交出去，由隔离区页的
     * QuarantineViewModel 用同一条 phoneCopyCount 逻辑去问（避免两处重复实现查询）。
     */
    var pendingDeckRestored: List<com.liangqing.photos.nas.QuarantinedItem> by
        mutableStateOf(emptyList())
        private set

    fun consumeDeckRestored(): List<com.liangqing.photos.nas.QuarantinedItem> {
        val v = pendingDeckRestored
        pendingDeckRestored = emptyList()
        return v
    }

    /**
     * 隔离区第一张的 NAS 绝对路径，给图库里「隔离区」行当封面。
     * refreshQuarantineCount 本来就拿到了完整清单，顺手记下第一条，不为封面多发一个请求。
     */
    var quarantineCoverPath: String? by mutableStateOf(null)
        private set

    /** 隔离区完整条目列表（含时间戳），供整理范围的时间/类型筛选使用。 */
    var quarantineItems: List<com.liangqing.photos.nas.QuarantinedItem> by mutableStateOf(emptyList())
        private set

    private var quarantineCountJob: Job? = null

    /**
     * 图库段头计数与牌堆条目共用一次隔离区全树扫描结果（30 秒内），不再各扫一遍。
     * 任何搬入/还原/删除后由 QuarantineViewModel 调 [QuarantineListCache.invalidate]。
     */
    private suspend fun quarantineListing(): com.liangqing.photos.nas.QuarantineListing? {
        val photosRoot = preferences.configuredPhotosRoot() ?: return null
        val quarantineRoot = preferences.configuredQuarantineRoot()
            ?: photosRoot.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
        QuarantineListCache.get(quarantineRoot.value)?.let { return it }
        val client = WebDavNasClient(
            WebDavConfig(preferences.endpoint, preferences.username, preferences.password)
        )
        return try {
            withContext(Dispatchers.IO) {
                com.liangqing.photos.nas.QuarantineRepository(client, photosRoot, quarantineRoot)
                    .list()
                    .also { QuarantineListCache.put(quarantineRoot.value, it) }
            }
        } finally {
            runCatching { client.close() }
        }
    }

    /**
     * 读一次隔离区（只数条数）。失败就保留旧值 —— 计数不准不该让图库里出现错误提示。
     * 之前失败后只能等用户重新进页面才再试，网络抖一次隔离区就一直显示空/旧值，
     * 用户看到的就是「经常刷不出、数量不显示」。现在失败后自动重试，最多再试 2 次。
     */
    fun refreshQuarantineCount() {
        if (!nasEnabled || !isConnectionConfigured) return
        if (quarantineCountJob?.isActive == true) return
        val photosRoot = preferences.configuredPhotosRoot() ?: return
        quarantineCountJob = viewModelScope.launch {
            // 5s / 15s 两次退避重试：进页面时 NAS 可能还在唤醒或网络刚恢复
            val delaysMs = longArrayOf(0L, 5_000L, 15_000L)
            for (attempt in delaysMs.indices) {
                if (attempt > 0) delay(delaysMs[attempt])
                val listing = try {
                    quarantineListing()
                } catch (_: Exception) {
                    // 读不到就沿用旧计数；这里没有用户动作，不该弹错误。重试由循环兜底。
                    null
                }
                if (listing != null) {
                    // task: nas-step0 —— 按清单绝对赋值 = 相对当前条数的增量。
                    updateQuarantineCount(listing.items.size - quarantineCount)
                    // r485：封面取**最新搬进隔离区**的那条，与清单页默认「按时间最新」同口径。
                    // 原来取 listing 的第一条（目录序，稳定不变）⇒ 瓦片封面常年同一张，
                    // 且用户新隔离的文件永远上不了封面（r457「灰封面」留尾同源）。
                    quarantineCoverPath = (
                        listing.items.maxByOrNull { it.lastModifiedMillis ?: Long.MIN_VALUE }
                            ?: listing.items.firstOrNull()
                        )?.path?.value
                    quarantineItems = listing.items
                    // r481：瓦片封面排查日志（用户报「封面还是删掉的照片」）——
                    // 数据层每次刷新都留痕，与 NasRowRemoteThumb 的加载日志对读。
                    android.util.Log.i(
                        "LqCover",
                        "refreshed count=$quarantineCount cover=$quarantineCoverPath tick=${com.liangqing.photos.app.QuarantineListCache.invalidateTick}"
                    )
                    return@launch
                }
            }
        }
    }

    /** 手机上的文件夹清单，进"备份范围"页时加载一次。 */
    var phoneFolders: List<PhoneFolder> by mutableStateOf(emptyList())
        private set

    var foldersLoading: Boolean by mutableStateOf(false)
        private set

    fun loadPhoneFolders() {
        if (foldersLoading) return
        foldersLoading = true
        viewModelScope.launch(Dispatchers.IO) {
            val folders = PhoneMediaSource(AndroidMediaRowSource(getApplication<Application>().contentResolver)).folders()
            withContext(Dispatchers.Main) {
                phoneFolders = folders
                foldersLoading = false
            }
        }
    }

    fun updateSyncFolders(folders: Set<String>) {
        syncFolders = folders
        preferences.syncFolders = folders
    }

    /**
     * 必须是 Compose state。之前是普通 var：updatePolicy() 写了偏好、也重新赋值了，
     * 但 Compose 不会因此重组，于是开关的 checked 仍是旧值 —— 用户看到的就是
     * "按下去弹回去、要反复按"，开和关都难。
     */
    var policy: SyncPolicy by mutableStateOf(preferences.policy())
        private set

    private var connectionJob: Job? = null

    /** 连接自检结果。保存设置后自动跑一次，也可以手动「重新检测」。 */
    var connectionStatus: ConnectionStatus by mutableStateOf(ConnectionStatus.Unknown)
        private set

    val endpoint: String get() = preferences.endpoint
    val username: String get() = preferences.username
    val shareName: String get() = preferences.shareName
    val photosBackupPath: String get() = preferences.photosBackupRelativePath
    val quarantinePath: String get() = preferences.quarantineRelativePath
    val password: String get() = preferences.password

    // r765（用户反复报「清单不跟着回来」）：这个字段以前是**普通 var** —— 撤销 / 还原把它
    // 改回去时，组合层完全不知道（`currentBacklog` 优先读它），只能靠 `stickyBacklog`
    // 或 `state` 的副作用顺便重画。改成 Compose 状态：任何对它的更新都能让清单立即重画。
    private var proposed: ProposedSync? by androidx.compose.runtime.mutableStateOf(null)
    private var activeRoot: NasPath? = null
    private var lastProbe: PathProbeReport? = null

    /** 缓存的归属键：换了 NAS 或照片根，旧缓存必须作废，否则会把别的库的清单当成自己的。 */
    private fun cacheScopeKey(): String =
        "${preferences.endpoint}|${preferences.shareName}|${preferences.photosBackupRelativePath}"

    /** 上一次扫描的时间；界面用它显示"结论是什么时候的"。 */
    var cacheSavedAtMillis: Long? by mutableStateOf(null)
        private set

    /** 上一次真正执行过同步动作的时刻（与「上次扫描」分开记，0 = 从没执行过）。 */
    var lastSyncAtMillis: Long by mutableStateOf(preferences.lastSyncAtMillis)
        private set
    // r252：NAS 内重复文件（只读报告）。数据源=上次扫描的全树快照（B′ 副产物，零额外请求）。
    // 快照是时点数据：本轮新上传的要等下一轮才进报告——如实展示「上次扫描时点」。
    var nasDuplicateGroups by mutableStateOf<List<com.tabula.v3.data.repository.NasDuplicatePolicy.Group>>(emptyList())
        private set
    var nasDupLoading by mutableStateOf(false)
        private set
    var nasDupLoadedAt by mutableStateOf<Long?>(null)
        private set

    /** r668：已「整组保留」的组数（清单里不再出现；可在页面撤销）。 */
    var dupKeptCount by mutableIntStateOf(0)
        private set
    private var dupKeptSignatures: Set<String> = emptySet()

    /**
     * r668（用户报障：选中同组所有照片后「整组保留」不起作用）：
     * 保留 = 一个决定，组要从清单里消失，并持久化（重启/重盘都不回来）；可整体撤销。
     * 非破坏性动作，不需要二次确认。
     */
    fun keepDuplicateGroups(groups: List<com.tabula.v3.data.repository.NasDuplicatePolicy.Group>) {
        if (groups.isEmpty()) return
        groups.forEach {
            dupVerdictStore.putKeptGroup(com.tabula.v3.data.repository.DupVerdictSignature.of(it))
        }
        dupKeptSignatures = dupVerdictStore.loadKeptGroups()
        dupKeptCount = dupKeptSignatures.size
        val removedSizes = groups.map { it.sizeBytes }.toSet()
        nasDuplicateGroups = nasDuplicateGroups.filterNot { it.sizeBytes in removedSizes }
        dupActionMessage = ui(R.string.nasx_dup_kept_groups, groups.size)
    }

    /** 撤销全部「整组保留」：重新按快照分组。 */
    fun clearKeptDuplicateGroups() {
        dupVerdictStore.clearKeptGroups()
        dupKeptSignatures = emptySet()
        dupKeptCount = 0
        loadNasDuplicates(force = true)
        // task: nas-sync-i18n —— 这一句只是页面内回执（NasDuplicateGroupsScreen 的提示条），
        // 不走 NasReceiptPolicy.fromLegacyText，改英文不会让回执类型退化。
        dupActionMessage = ui(R.string.nasx_dup_undo_all)
    }

    /** r642：本进程内是否已经盘点过（默认只盘一次，避免每次进图库都读全树快照）。 */
    private var nasDupLoadedOnce = false

    /**
     * r272：报告行的展开状态提到 ViewModel。C3 验收实测旧版把 `expanded` 放在 Composable 的
     * 局部 `remember` 里，首次点击触发异步盘点后状态丢失，导致「点了没反应、要点两次」；
     * 放在这里就不会被重组丢掉，配合 [NasDuplicateUiPolicy] 决定何时盘点与显示什么。
     */
    var nasDupExpanded by mutableStateOf(false)
        private set

    fun toggleNasDupExpanded() {
        val wasExpanded = nasDupExpanded
        nasDupExpanded = !nasDupExpanded
        if (NasDuplicateUiPolicy.shouldLoadAfterToggle(
                wasExpanded = wasExpanded,
                groupsEmpty = nasDuplicateGroups.isEmpty(),
                loading = nasDupLoading
            )
        ) {
            loadNasDuplicates()
        }
    }

    // ===== r638（用户拍板）：NAS 重复文件处置动作 —— 冗余副本一键移入隔离区 =====

    /** 组级隔离进度（正在搬第 x / y 个副本）；null = 没在跑。 */
    var dupQuarantineProgress: Pair<Int, Int>? by mutableStateOf(null)
        private set

    /** 组级隔离回执（写进报告展开区，离开页面不清）；null = 无。 */
    var dupActionMessage by mutableStateOf<String?>(null)
        private set

    private var dupQuarantineRunning = false

    /**
     * 把一组重复的**冗余副本**移入 NAS 隔离区。留哪份：按路径排序后的第一份（字节完全相同，
     * 留哪份无内容差异；路径序稳定可预期，UI 写明）。其余副本逐个 MOVE 到
     * `隔离区根/动作年月/原相对路径`（与 [SyncExecutor] 隔离路径规则同源——保留原相对路径
     * 以便在隔离区放回原位）。
     *
     * 红线保持：只 MOVE 不删除（彻底删除要你自己在 NAS 厂商的 App / 网页里做）；失败不摘项（r486 口径），
     * 逐项成功才从快照摘行；报告是快照时点数据，文件已被人为移走时该副本记失败留在原地。
     */
    fun quarantineDuplicateGroup(group: com.tabula.v3.data.repository.NasDuplicatePolicy.Group) {
        val sorted = group.members.map { it.path }.filter { it.isNotBlank() }.distinct().sorted()
        if (sorted.size < 2) {
            dupActionMessage = ui(R.string.nasx_dup_single_member)
            return
        }
        quarantineDuplicateVictims(sorted.drop(1), keepHint = sorted.first())
    }

    /**
     * r642：「图库 → NAS 清单 → NAS 重复」页的批量隔离。
     *
     * 清单里每一条都是**冗余副本**（每组被保留的那份不在列表里），所以按路径隔离
     * 也不会把一组的最后一份搬走 —— 与 [quarantineDuplicateGroup] 同一条红线。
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
    fun quarantineDuplicateWholeGroup(group: com.tabula.v3.data.repository.NasDuplicatePolicy.Group) {
        val paths = group.members.map { it.path }.filter { it.isNotBlank() }.distinct()
        if (paths.isEmpty()) {
            dupActionMessage = ui(R.string.nasx_dup_group_no_victim)
            return
        }
        quarantineDuplicateVictims(paths, keepHint = null, receiptNote = ui(R.string.nasx_dup_note_none_kept))
    }

    /** r651：批量「整组都不要」——多选若干组，全部副本一起进隔离区。 */
    fun quarantineDuplicateWholeGroups(groups: List<com.tabula.v3.data.repository.NasDuplicatePolicy.Group>) {
        val paths = com.liangqing.photos.deck.NasDuplicateBatchPlan.allOf(groups)
        if (paths.isEmpty()) return
        quarantineDuplicateVictims(paths, keepHint = null, receiptNote = ui(R.string.nasx_dup_note_none_kept))
    }

    private fun quarantineDuplicateVictims(
        victims: List<String>,
        keepHint: String?,
        receiptNote: String? = null
    ) {
        if (dupQuarantineRunning) return
        if (!nasEnabled || !isConnectionConfigured) {
            dupActionMessage = ui(R.string.nasx_err_not_configured_isolate)
            return
        }
        val root = activeRoot ?: preferences.configuredPhotosRoot() ?: run {
            dupActionMessage = ui(R.string.nasx_err_root_missing)
            return
        }
        val quarantineRoot = preferences.configuredQuarantineRoot()
            ?: root.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
        dupQuarantineRunning = true
        val stateBefore = state
        viewModelScope.launch {
            val month = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")
                .format(java.time.LocalDate.now())
            val moved = mutableListOf<String>()
            val failures = mutableListOf<String>()
            try {
                withClient { client ->
                    withContext(Dispatchers.IO) {
                        victims.forEachIndexed { idx, path ->
                            dupQuarantineProgress = Pair(idx + 1, victims.size)
                            val destination = com.tabula.v3.data.repository
                                .NasDuplicatePolicy.quarantinePathFor(quarantineRoot, month, root, path)
                            val ensure = client.ensureCollection(destination.parent())
                            if (ensure is com.liangqing.photos.nas.NasOutcome.Failed) {
                                failures += ui(R.string.nasx_dup_fail_mkdir, path, ensure.lastError)
                                return@forEachIndexed
                            }
                            when (val outcome = client.move(NasPath.of(path), destination)) {
                                is com.liangqing.photos.nas.NasOutcome.Success -> moved += path
                                is com.liangqing.photos.nas.NasOutcome.Failed ->
                                    failures += ui(R.string.nasx_dup_fail_reason, path, outcome.lastError)
                            }
                        }
                    }
                }
            } finally {
                // withClient 会把异常吞成 Failed state；报告页不该被换成错误页。
                if (state is SyncUiState.Failed && stateBefore !is SyncUiState.Failed) {
                    updateState(stateBefore)
                }
                dupQuarantineRunning = false
                dupQuarantineProgress = null
            }
            if (moved.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    invalidateSnapshots(moved.toSet())
                }
                // 隔离区多了 N 个文件：缓存计数与图库四瓦片立刻跟上（markSynced 同源）。
                QuarantineListCache.invalidate()
                updateQuarantineCount(moved.size)
                // 搬走的那批要从重复清单里消失 —— 这里必须重盘，不能走「每进程一次」的防抖。
                loadNasDuplicates(force = true)
            }
            dupActionMessage = when {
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
        }
    }

    /**
     * r642：盘点重复副本。数据源是本地全树快照，不打网络；
     * 默认**每个进程只做一次**（图库瓦片与设置页行都会调）—— 用户拉刷新或点「重新盘点」
     * 传 `force = true`，隔离完也会走一次（那里需要新结果）。
     */
    fun loadNasDuplicates(force: Boolean = false) {
        if (nasDupLoading) return
        if (!force && nasDupLoadedOnce) return
        if (!nasEnabled || !isConnectionConfigured) return
        nasDupLoadedOnce = true
        viewModelScope.launch {
            nasDupLoading = true
            try {
                val snapshots = scanSnapshots.load(cacheScopeKey())
                val items = snapshots.values.flatMap { snapshot ->
                    snapshot.entries.map {
                        com.tabula.v3.data.repository.NasDuplicatePolicy.Entry(
                            path = it.path.value,
                            displayName = it.displayName,
                            sizeBytes = it.sizeBytes ?: 0L,
                            modifiedAtMillis = it.lastModified?.let(com.liangqing.photos.nas.NasDates::parseMillis)
                        )
                    }
                }
                // r668（用户报障：整组保留「不起作用」）：保留过的组永久移出清单（可撤销）。
                dupKeptSignatures = dupVerdictStore.loadKeptGroups()
                dupKeptCount = dupKeptSignatures.size
                nasDuplicateGroups = com.tabula.v3.data.repository.NasDuplicatePolicy.groupBySize(items)
                    .filterNot {
                        com.tabula.v3.data.repository.DupVerdictSignature.of(it) in dupKeptSignatures
                    }
                // r663：校验结论持久化 —— 按「大小 + 路径 + 修改时间」签名命中，文件没变不重跑。
                val signatures = nasDuplicateGroups.map { group ->
                    group.sizeBytes to com.tabula.v3.data.repository.DupVerdictSignature.of(group)
                }
                val cached = dupVerdictStore.load()
                dupGroupVerdicts = signatures.mapNotNull { (size, sig) ->
                    cached[sig]?.let { size to it }
                }.toMap()
                dupVerdictStore.retainOnly(signatures.map { it.second }.toSet())
                nasDupLoadedAt = System.currentTimeMillis()
            } catch (_: Exception) {
                nasDuplicateGroups = emptyList()
            } finally {
                nasDupLoading = false
            }
        }
    }

    // ===== r644：重复组的内容校验（首尾各 256 KB 抽样） =====

    var dupVerify by mutableStateOf(DupVerifyState())
        private set

    /** 组（按 sizeBytes 键）→ 首尾抽样结论。没校验过的组不在表里（= 只保证大小相同）。 */
    var dupGroupVerdicts by mutableStateOf<Map<Long, com.tabula.v3.data.repository.NasContentCheck.Verdict>>(
        emptyMap()
    )
        private set

    /** 文件路径 → 解码出的像素尺寸（只对校验过的组有值；非图片/拿不到就没有这一项）。 */
    var dupImageSizes by mutableStateOf<Map<String, Pair<Int, Int>>>(emptyMap())
        private set

    /**
     * 校验重复组的内容：每份文件拉头 256 KB + 尾 256 KB 算 SHA-256，同组摘要全等才算
     * 「首尾抽样一致」。
     *
     * 为什么由用户触发而不是进页就自动跑：一组 N 份就是 2N 次 Range 请求，真机 NAS 上
     * 上百个副本一次就是几百个请求、几十 MB 流量。页面把按钮和代价一起写出来，用户决定。
     *
     * [groupsToCheck] 为空 = 校验当前清单全部组（单组「校验内容」传一条进来）。
     */
    fun verifyDuplicateGroups(groupsToCheck: List<com.tabula.v3.data.repository.NasDuplicatePolicy.Group>? = null) {
        if (dupVerify.running) return
        if (!nasEnabled || !isConnectionConfigured) {
            dupVerify = dupVerify.copy(note = ui(R.string.nasx_err_verify_not_configured))
            return
        }
        val targets = (groupsToCheck ?: nasDuplicateGroups)
            .filter { it.members.size >= 2 }
            .distinctBy { it.sizeBytes }
        if (targets.isEmpty()) {
            dupVerify = DupVerifyState(note = ui(R.string.nasx_verify_nothing))
            return
        }
        dupVerify = DupVerifyState(running = true, total = targets.size)
        viewModelScope.launch {
            val verdicts = dupGroupVerdicts.toMutableMap()
            val sizes = dupImageSizes.toMutableMap()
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
                    val verdict = com.tabula.v3.data.repository.NasContentCheck.verdict(
                        samples.map { it.second?.digest }
                    )
                    verdicts[group.sizeBytes] = verdict
                    dupVerdictStore.put(
                        com.tabula.v3.data.repository.DupVerdictSignature.of(group),
                        verdict
                    )
                    when (verdict) {
                        com.tabula.v3.data.repository.NasContentCheck.Verdict.SAME -> same += 1
                        com.tabula.v3.data.repository.NasContentCheck.Verdict.DIFFERS -> differs += 1
                        com.tabula.v3.data.repository.NasContentCheck.Verdict.UNKNOWN -> unknown += 1
                    }
                    done += 1
                    dupVerify = DupVerifyState(
                        running = true, done = done, total = targets.size,
                        same = same, differs = differs, unknown = unknown
                    )
                }
            } finally {
                dupGroupVerdicts = verdicts
                dupImageSizes = sizes
                dupVerify = DupVerifyState(
                    running = false, done = done, total = targets.size,
                    same = same, differs = differs, unknown = unknown,
                    note = ui(R.string.nasx_verify_done_head, done, same) +
                        (if (differs > 0) ui(R.string.nasx_verify_differs, differs) else "") +
                        (if (unknown > 0) ui(R.string.nasx_verify_unknown, unknown) else "") +
                        ui(R.string.nasx_note_end)
                )
            }
        }
    }

    // ===== r663：进页自动校验（只跑还没有结论的组） =====

    /**
     * 重复页进入时自动调：只校验**没有结论**的组（内存里没有、持久化缓存里也没有）。
     * 结论按签名持久化，文件没变时这里直接空转；页面离开不影响，重进会续跑剩下的。
     */
    fun autoVerifyUnchecked(allGroups: List<com.tabula.v3.data.repository.NasDuplicatePolicy.Group>) {
        if (dupVerify.running) return
        val todo = allGroups.filter {
            it.members.size >= 2 && dupGroupVerdicts[it.sizeBytes] == null
        }
        if (todo.isEmpty()) return
        verifyDuplicateGroups(todo)
    }

    // ===== r647（用户拍板）：对齐内容抽查（首尾各 256 KB）—— 只提示，不动作 =====

    var alignmentAudit by mutableStateOf(AlignmentAuditUi())
        private set

    /**
     * 抽查「两侧同名同大小」的身份，看首尾抽样是否真的一致。
     *
     * 为什么要用户手动触发：每个身份每侧最多两份样本，一份 512 KB；抽查 10 组就是几十 MB
     * 流量。页面把代价写在按钮旁边，用户决定抽不抽。
     *
     * 红线：[com.liangqing.photos.sync.AlignmentAudit] 产出的只有一张提示清单 ——
     * 不参与计划器、不写基线、不产生任何删除或隔离。抽不到的份数计「未知」，不冒充一致。
     * 只能在「扫描并预览」之后查看：缓存态没有本届观测，拿着旧快照去对手机当前内容会误报。
     */
    fun auditAlignedContent(max: Int = 10) {
        if (alignmentAudit.running) return
        if (!nasEnabled || !isConnectionConfigured) {
            alignmentAudit = AlignmentAuditUi(note = ui(R.string.nasx_err_audit_not_configured))
            return
        }
        val observed = proposed?.observed ?: run {
            alignmentAudit = AlignmentAuditUi(
                note = ui(R.string.nasx_audit_need_proposal)
            )
            return
        }
        val targets = com.liangqing.photos.sync.AlignmentAudit.targets(observed, max)
        if (targets.isEmpty()) {
            alignmentAudit = AlignmentAuditUi(note = ui(R.string.nasx_audit_nothing))
            return
        }
        alignmentAudit = AlignmentAuditUi(running = true, total = targets.size)
        viewModelScope.launch {
            val resolver = getApplication<Application>().contentResolver
            val suspects = mutableListOf<com.liangqing.photos.sync.AlignmentAudit.Suspect>()
            var done = 0
            var same = 0
            var differs = 0
            var unknown = 0
            try {
                for (identity in targets) {
                    val nasPaths = observed.nasPathsByIdentity[identity].orEmpty().sorted()
                    val phoneUris = observed.phoneByIdentity[identity].orEmpty()
                        .filter { it.isLocalEntity && !it.isTrashed }
                        .map { it.uri }
                    val sizeBytes = com.liangqing.photos.sync.Identities.sizeBytesOf(identity) ?: 0L
                    // 每侧最多两份：一份就足以证明「不一样」，再多也不会更确定。
                    val nasDigests = com.liangqing.photos.nas.mapLimited(nasPaths.take(2), limit = 2) { path ->
                        com.liangqing.photos.nas.NasContentProbe.sample(
                            url = urlFor(path),
                            authHeader = authHeader(),
                            sizeBytes = sizeBytes
                        )?.digest
                    }
                    val phoneDigests = com.liangqing.photos.nas.mapLimited(phoneUris.take(2), limit = 2) { uri ->
                        com.liangqing.photos.phone.PhoneContentProbe.digest(resolver, uri, sizeBytes)
                    }
                    val digests = nasDigests + phoneDigests
                    // r648 临时诊断（拿到「手机侧取样恒失败」的根因后删除）：
                    android.util.Log.d(
                        "LqAudit",
                        "${identity.key} nasPaths=$nasPaths nasOk=${nasDigests.map { it != null }} " +
                            "phoneUris=$phoneUris phoneOk=${phoneDigests.map { it != null }}"
                    )
                    com.liangqing.photos.sync.AlignmentAudit.suspectOf(
                        identity = identity,
                        nasPaths = nasPaths,
                        phoneUris = phoneUris,
                        digests = digests
                    )?.let { suspects += it }
                    when (com.tabula.v3.data.repository.NasContentCheck.verdict(digests)) {
                        com.tabula.v3.data.repository.NasContentCheck.Verdict.SAME -> same += 1
                        com.tabula.v3.data.repository.NasContentCheck.Verdict.DIFFERS -> differs += 1
                        com.tabula.v3.data.repository.NasContentCheck.Verdict.UNKNOWN -> unknown += 1
                    }
                    done += 1
                    alignmentAudit = AlignmentAuditUi(
                        running = true, done = done, total = targets.size,
                        same = same, differs = differs, unknown = unknown,
                        suspects = suspects.toList()
                    )
                }
            } finally {
                alignmentAudit = AlignmentAuditUi(
                    running = false, done = done, total = targets.size,
                    same = same, differs = differs, unknown = unknown,
                    suspects = suspects.toList(),
                    note = ui(R.string.nasx_audit_done_head, done, same) +
                        (if (differs > 0) ui(R.string.nasx_audit_differs, differs) else "") +
                        (if (unknown > 0) ui(R.string.nasx_verify_unknown, unknown) else "") +
                        ui(R.string.nasx_note_end)
                )
            }
        }
    }

    private fun markSynced() {
        lastSyncAtMillis = System.currentTimeMillis()
        preferences.lastSyncAtMillis = lastSyncAtMillis
        // 这一轮可能往隔离区搬了文件，共享缓存不能继续数旧条目。
        QuarantineListCache.invalidate()
        // r481（用户复验「封面还是删掉的照片，刷新都不行」）：四瓦片里 NAS 独有/手机独有/
        // 大小不同三行读的是 stickyBacklog，它只在**扫描收尾**更新——隔离/清理动作的本地
        // 摘除（cleanBacklog 的 hidingQuarantinedNas）只改了 proposed/state，瓦片三行停在
        // 动作前，autoScanIfNeeded 又会被用户设置的间隔节流挡掉 ⇒ 回图库看到的一直是
        // 删掉前那张封面。本地摘除后的 backlog 已对齐动作后状态，直接同步给 stickyBacklog
        // ⇒ 三行零网络立刻跟着变。隔离区行的刷新走 invalidateTick → DeckScreen snapshotFlow。
        // task: nas-step0 C 类（有意保留）：这里只补 stickyBacklog 一份载体 —— proposed 已是动作后
        // 的清单、state 是动作的结果页，都不该被这一行改动。
        proposed?.let { stickyBacklog = it.backlog }
    }

    /**
     * 缓存态（`restoreCachedBacklog` 造的 Planned，`proposed` 为 null）里点执行/重建/清理，
     * 以前全是静默 return —— 按钮可点、点了没反应。现在明确告诉用户先扫一次。
     */
    private fun requireProposal(): ProposedSync? = proposed ?: run {
        updateState(failedState(ui(R.string.nasx_err_need_scan_first)))
        null
    }

    /**
     * 最近一轮扫描的「实际列出的目录数 / 因 mtime 未变被跳过的目录数」。
     * 增量扫描不显示出来的话，用户没法判断这次到底是真扫了还是抄了上次。
     */
    var lastScanDirs: Pair<Int, Int>? by mutableStateOf(null)
    /** r675：最近一次成功扫描时刻。UI 显示「盘点于…」；NAS 独有页的 15 分钟节流也读它。 */
    var lastScanAtMillis: Long by mutableStateOf(preferences.lastScanAtMillis)
        private set

    /** 本轮被 mtime 剪掉的目录名单，与 [lastScanDirs] 的计数成对。 */
    var lastPrunedDirectories: List<String> by mutableStateOf(emptyList())
        private set

    /** 清单当前是否来自缓存（还没对齐）。界面据此提示"正在后台对齐"。 */
    var showingCachedBacklog: Boolean by mutableStateOf(false)
        private set

    /**
     * 图库四行用的积压结论。扫描进行中 state 会先变成 Scanning，四行若直接读 state
     * 计数就会闪成 0 —— 这份粘性结论只在拿到新报告/关掉开关时变，扫描全程保持旧值。
     */
    var stickyBacklog: com.liangqing.photos.sync.BacklogReport? by mutableStateOf(null)

    /**
     * 打开 App / 进同步页时调用：先把上次的结论摆出来，再在后台对齐。
     *
     * 冷启动重扫全库要几十秒，只给空白清单等于"没有这个功能"；而直接信任旧数据又会让人
     * 对着已经删掉的东西做处置，所以两者都要：先显示、再刷新。
     */
    fun restoreCachedBacklog() {
        if (!nasEnabled) return
        if (state is SyncUiState.Scanning) return
        val scope = cacheScopeKey()
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { cache.load(scope) }
            val savedAt = withContext(Dispatchers.IO) { cache.savedAt(scope) }
            if (cached != null && state is SyncUiState.Idle) {
                cacheSavedAtMillis = savedAt
                showingCachedBacklog = true
                // task: nas-step0 C 类（有意保留）：先只摆 stickyBacklog。state 的落点在下面
                // r614 核对之后（核对要读 currentBacklog，且顺序不能动），proposed 保持 null。
                stickyBacklog = cached
                // r614（用户报障③）：缓存恢复后自动核对一次失效条目——用户报「不清理就有
                // 空白缩略图，每次都要手动清」。核对按父目录 PROPFIND 且只读（NAS 文件零改动），
                // 目录读不到一律跳过（NasStaleEntries 安全红线），网络不通时无感返回。
                // 闸门保证本进程只试一次；手动入口（NAS 独有页「清理失效条目」）保持不变。
                // r775（用户拍板）：不再按计费网络跳过 —— 核对是 metadata-only（列文件名，
                // 不下载照片本体）、连的是自己的 NAS，流量可忽略。见 autoPruneAfterScan。
                if (!autoPruneAttempted && cached.nasOnly.isNotEmpty()) {
                    autoPruneAttempted = true
                    pruneMissingNasEntries(silent = true)
                }
                // 缓存只用于四个清单的展示；同步预览还没跑，给一个空预览。
                val cachedPlanned = SyncUiState.Planned(
                    preview = SyncPreview(
                        phoneEntriesToTrash = 0,
                        nasItemsToQuarantine = 0,
                        nasPathsToMove = 0,
                        heldForBulkGate = 0,
                        unresolved = 0,
                        videos = 0,
                        movedOnly = 0,
                        newlyIndexed = 0,
                        tier = com.liangqing.photos.sync.ConfirmationTier.NONE,
                        abort = null,
                        scanProblems = emptyList()
                    ),
                    nasFiles = cached.nasTotal,
                    phoneFiles = cached.phoneTotal,
                    backlog = cached
                ).also { lastPlanned = it }
                updateState(cachedPlanned)
            }
        }
    }

    /** 缓存是否过期；界面"刷新对齐"按钮与自动刷新都用它。 */
    suspend fun isCacheStale(): Boolean = cache.isStale(cacheScopeKey())

    /**
     * 当前可用的清单：优先用本轮扫描结论，没有就用缓存。出错时也别把上一份抹掉。
     *
     * r765（用户反复报「撤销成功、清单却不回来」）：用 `derivedStateOf` 把它变成**可观察**的读口。
     * 以前它是一个纯 getter，组合层读它等于没订阅任何东西 —— 列表能不能重画全看别的状态
     * 有没有顺便变化，而 `stickyBacklog` 赋值同内容时连通知都不会发。
     * 现在 `proposed` / `state` / `stickyBacklog` 任一变化都会让读它的页面重组。
     */
    val currentBacklog: BacklogReport? by androidx.compose.runtime.derivedStateOf {
        proposed?.backlog
            ?: (state as? SyncUiState.Planned)?.backlog
            ?: (state as? SyncUiState.Failed)?.previous?.backlog
            ?: stickyBacklog
    }

    // ==================== task: nas-step0 —— 三写不变式的唯一写口 ====================
    //
    // proposed / state / stickyBacklog 是同一份清单的三个载体（currentBacklog 依次读它们）。
    // 历史上反复修的「清单不更新」（r310 / r481 / r486 / r765）都是只改了其中一两个。
    // 下面三个函数是这四个字段（含 quarantineCount）的**唯一**合法写口；
    // 文件里仍存在的直接赋值，都在注释里标明是「有意保留的单载体中间态」。

    /** A 类：只换状态（状态机流转 / 结果页 / 错误页），清单载体一个字不动。 */
    private fun updateState(next: SyncUiState) {
        state = next
    }

    /**
     * B 类：新清单落地，三个载体一次对齐。
     *
     * - [next] 为 null：整份清空（关掉 NAS 总开关），proposed / stickyBacklog 置空、state 回 Idle。
     * - proposed：传 [proposal] 时整份替换（扫描首次落地）；否则保留原提案，只换 backlog。
     * - state：传 [planned] 时强制落到它（重算计划 = 新预览必须重画）；不传则只在当前是
     *   Planned 时随行 —— 后台合并清单不能把「执行结果页 / 错误页」顶回预览。
     * - stickyBacklog：一定换（图库四瓦片读它，r481）。
     *
     * cache 不在这里写：它是挂起的 Room 调用，且 applyIgnored / applyPruned 这条路径
     * **有意不写缓存**（忽略名单在偏好里、失效核对只改内存，都不该改写扫描口径的缓存），
     * 写不写在调用点，见 restoreCachedBacklog / restoreUndoneEntries 等。
     */
    private fun updateBacklog(
        next: BacklogReport?,
        planned: SyncUiState.Planned? = null,
        proposal: ProposedSync? = null
    ) {
        if (next == null) {
            proposed = null
            stickyBacklog = null
            state = SyncUiState.Idle
            return
        }
        proposed = proposal ?: proposed?.copy(backlog = next)
        val target = planned ?: (state as? SyncUiState.Planned)?.copy(backlog = next)
        if (target != null) state = target
        stickyBacklog = next
    }

    /**
     * 隔离区计数的唯一写口：内存 + preferences 成对（漏写偏好 → 冷启动数目回退）。
     *
     * [delta] 是增量：搬入 +N，撤销 / 还原 / 彻底删除 -1；下限 0 兜住重复减。
     * 需要「按清单绝对赋值」时传 `新条数 - 当前条数`，与原来的直接赋值等价。
     */
    private fun updateQuarantineCount(delta: Int) {
        val next = (quarantineCount + delta).coerceAtLeast(0)
        quarantineCount = next
        preferences.quarantineCount = next
    }

    /**
     * 把四个清单摊成牌堆条目。
     *
     * **先手机后 NAS** 的顺序由牌堆自己保证（本机照片照常立即可用）；
     * 这里只负责把 NAS 那一侧的条目按来源归好，处置语义在 DeckDisposal 里定。
     *
     * 隔离区不受"本轮扫描结论"限制：它是 NAS 上真实存在的一批文件，没有积压报告也照样能放回。
     */
    suspend fun deckItemsFromBacklog(
        includeQuarantine: Boolean = false
    ): List<com.liangqing.photos.deck.DeckMedia> =
        withContext(Dispatchers.Default) {
            val backlog = currentBacklog ?: com.liangqing.photos.sync.BacklogReport(
                nasOnly = emptyList(),
                phoneOnlyCount = 0,
                phoneOnly = emptyList(),
                sizeMismatch = emptyList(),
                alignedCount = 0,
                phoneTotal = 0,
                nasTotal = 0,
                block = null
            )
            // 隔离区要现读 NAS 才准；没勾这一类就不打这一串请求。
            val quarantine = if (includeQuarantine) quarantineRefs() else emptyList()
            com.liangqing.photos.deck.DeckMediaSource.fromBacklog(backlog, quarantine)
        }

    /** 隔离区当前内容，映射成牌堆能用的最小信息。读不到就是空清单，不让整理入口凭空报错。 */
    private suspend fun quarantineRefs(): List<com.liangqing.photos.deck.QuarantinedRef> {
        if (!nasEnabled) return emptyList()
        if (preferences.configuredPhotosRoot() == null) return emptyList()
        return try {
            val listing = quarantineListing() ?: return emptyList()
            listing.items.map { item ->
                com.liangqing.photos.deck.QuarantinedRef(
                    key = item.path.value,
                    displayName = item.displayName,
                    isVideo = com.liangqing.photos.deck.DeckMediaSource.isVideoKey(item.displayName),
                    path = item.path.value,
                    restorePath = item.originalPath.value,
                    sizeBytes = item.sizeBytes,
                    lastModifiedMillis = item.lastModifiedMillis
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 执行后待用户确认的系统"移入回收站"请求；界面取出后仍需调用 [notifyConsentHandled] 回到预览态。 */
    fun pendingConsentRequest(): IntentSender? = phoneDeleter.consumeIntentSender()

    /** 手机独有清单手删后待系统确认的项数。>0 时界面必须给出"去确认"的入口，否则用户会以为已经删了。 */
    var phoneOnlyAwaitingConsent: Int by mutableIntStateOf(0)
        private set

    /**
     * 手机独有项的手动删除：只把勾选的那几项送进手机系统回收站。
     *
     * 刻意不经过 SyncPlanner/SyncExecutor，也不写删除台账 —— 台账的意义是"下轮 NAS 上该看到它消失"，
     * 而这些条目 NAS 上本来就没有，记一笔反而会让引擎去等一个永不会发生的消失。
     */
    fun deletePhoneOnly(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            // r267：MediaStore.createTrashRequest 是同步跨进程调用，别压在 Main 上。
            val outcome = withContext(Dispatchers.IO) { phoneDeleter.moveToTrash(uris) }
            when (outcome) {
                is PhoneDeletion.NeedsUserConsent -> phoneOnlyAwaitingConsent = uris.size
                is PhoneDeletion.Failed ->
                    updateState(failedState(ui(R.string.nasx_err_trash_failed, outcome.reason)))
                is PhoneDeletion.Done -> phoneOnlyAwaitingConsent = 0
            }
        }
    }

    fun notifyPhoneOnlyConsentHandled() {
        phoneOnlyAwaitingConsent = 0
        proposed?.let { updateState(it.planned()) }
    }

    fun notifyConsentHandled() {
        val proposal = proposed ?: return
        updateState(proposal.planned())
    }

    private fun ProposedSync.planned() = SyncUiState.Planned(
        preview = buildPreview(plan, observed, scanProblems),
        nasFiles = nasMediaFiles,
        phoneFiles = phoneEntries,
        backlog = backlog,
        probe = lastProbe
    )

    private var scanJob: Job? = null

    /**
     * 冷启动的自动扫描入口（DeckScreen 的 LaunchedEffect 调用）。按用户设置的间隔节流：
     * 0 = 每次都扫；15/30 = 距上次成功扫描不足间隔就跳过（只摆缓存清单）；-1 = 只手动扫。
     * r201 起**自动扫描只在 WiFi（非计费网络）下跑**：移动数据 / 计费热点 / 无网络都跳过，
     * 但「从未扫过」的下次冷启动仍会重试（跳过不写 lastScanAtMillis）。
     * 手动刷新（NAS 同步页按钮 / 图库刷新 / 清单页重新扫描）走 [scanAndPlan]，永远不受限。
     * r377（P2 方案 A，用户拍板 q1）：手动刷新**默认差量**（mtime 未变目录跳过并回放子树，
     * 与冷启动同一信任级别）；需要"确定的新答案"时长按「扫描并预览」触发 [scanAndPlanDeep]
     * （全量 PROPFIND，Toast 提示）。两道闸：快照只在整轮完整时落库 + 深度刷新兜底。
     */
    fun autoScanIfNeeded() {
        val network = NasAutoScanNetwork.current(getApplication())
        val interval = preferences.autoScanIntervalMinutes
        val last = preferences.lastScanAtMillis
        val now = System.currentTimeMillis()
        android.util.Log.i(
            "NasAutoScan",
            "cold-start wifi=${network.hasWifiTransport} metered=${network.isMetered} " +
                "vpn=${network.hasVpnTransport} " +
                "interval=$interval last=$last throttle=${shouldAutoScan(interval, last, now)}"
        )
        if (NasAutoScanPolicy.shouldAutoScan(
                interval, last, now,
                network.hasWifiTransport, network.isMetered, network.hasVpnTransport
            )
        ) {
            scanAndPlan(prune = true)
        }
    }

    /** 冷启动自动扫描间隔（分钟）：0=每次都扫，15/30=节流，-1=仅手动。设置页读写。 */
    var autoScanIntervalMinutes: Int by mutableStateOf(preferences.autoScanIntervalMinutes)
        private set

    /**
     * r675（用户拍板 15 分钟 + 仅 Wi-Fi）：NAS 独有页进页时的自动扫描。
     * 与冷启动入口的全局间隔设置解耦 —— 这页的「重新扫描并预览」按钮已删除，
     * 由这里静默补扫；失败不抛，下一次进页或下拉刷新会重试。
     */
    fun autoScanForBacklogIfNeeded(): Boolean {
        val network = NasAutoScanNetwork.current(getApplication())
        // r775：非计费 Wi-Fi 或有 VPN 传输（Tailscale 回内网）才自动扫。
        if (!NasAutoScanPolicy.wifiAllows(
                network.hasWifiTransport, network.isMetered, network.hasVpnTransport
            )
        ) return false
        if (state is SyncUiState.Scanning) return false
        if (!shouldAutoScan(15, lastScanAtMillis, System.currentTimeMillis())) return false
        scanAndPlan(prune = true)
        return true
    }

    fun updateAutoScanInterval(minutes: Int) {
        preferences.autoScanIntervalMinutes = minutes
        autoScanIntervalMinutes = minutes
    }

    companion object {
        /** r765：按原路径留底的隔离条目上限 —— 够覆盖一次牌堆/查看器操作，不让它无限长。 */
        private const val MAX_UNDO_ORIGIN_PATHS = 500

        /** 自动扫描间隔的语义值：0 = 每次都扫，-1 = 只手动扫，正数 = 间隔分钟。 */
        const val AUTO_SCAN_EVERY_TIME = 0
        const val AUTO_SCAN_MANUAL_ONLY = -1

        /** 节流判定（纯函数便于单测）：仅手动不扫；间隔内不扫；从未扫过(0)或间隔已过要扫。 */
        fun shouldAutoScan(intervalMinutes: Int, lastScanAtMillis: Long, nowMillis: Long): Boolean {
            if (intervalMinutes == AUTO_SCAN_MANUAL_ONLY) return false
            if (intervalMinutes > 0) {
                if (lastScanAtMillis > 0 && nowMillis - lastScanAtMillis < intervalMinutes * 60_000L) return false
            }
            return true
        }
    }

    /**
     * 等这轮扫描真的收尾（状态离开 `Scanning`）。
     *
     * 下拉刷新的圈要转到这里为止：[scanAndPlan] 本身不是挂起的（它内部 `launch`），
     * 调用方直接返回会让圈在扫描还在跑的时候就收掉 —— 用户看到"刷完了"，清单却还没变。
     * 没在扫（未启用 / 缺配置 / 已经扫完）时立刻返回，不会把界面卡住。
     * 扫描异常路径一律落 `Failed`（见 `withClient`），所以这里不会永久等下去。
     */
    suspend fun awaitScanSettled() {
        androidx.compose.runtime.snapshotFlow { state }
            .first { it !is SyncUiState.Scanning }
    }

    fun scanAndPlan(prune: Boolean = true) {
        scanAndPlanInternal(prune)
    }

    /** r377（P2 方案 A）：长按「扫描并预览」= 深度刷新（全量 PROPFIND，忽略目录快照）。 */
    fun scanAndPlanDeep() {
        scanAndPlanInternal(prune = false)
    }

    private fun scanAndPlanInternal(prune: Boolean) {
        if (!nasEnabled) return
        // 手动刷新与开机自动扫描共用这一个入口；扫描中再点直接忽略。
        if (scanJob?.isActive == true) return
        val root = preferences.configuredPhotosRoot()
        if (root == null || username.isBlank() || password.isBlank()) {
            updateState(SyncUiState.MissingConfiguration)
            return
        }

        activeRoot = root
        updateState(SyncUiState.Scanning(SyncPhase.SCAN))
        // r275：扫描本身就有连通性证据，扫完顺手刷新横幅（零额外请求）。
        // 在 launch 前捕获配置键：扫描期间 saveConnection() 可能已用新配置探过一轮
        //（它不 cancel scanJob），只有配置没换过才允许这轮扫描写横幅。
        val scopeKey = cacheScopeKey()
        scanJob = viewModelScope.launch {
            withClient { client ->
                val proposal = coordinator(client, root).scanAndPlan(listOf(root), preferences.syncFolders, prune)
                // task: nas-step0 C 类（有意保留）：扫描结果先落 proposed。state / stickyBacklog
                // 要等收尾才动 —— 扫描全程 state 是 Scanning、四瓦片仍读旧值（r481 的粘性语义）。
                proposed = proposal
                lastScanDirs = proposal.nasDirectoriesVisited to proposal.nasDirectoriesPruned
                lastPrunedDirectories = proposal.prunedDirectories
                // 只在扫描失败时逐级定位，成功时不多打这几个请求。
                // r267：probe 一路走到 WebDavNasClient 的同步 execute()，而这里还在
                // viewModelScope 的 Main.immediate 上。不切 IO 会抛 NetworkOnMainThreadException，
                // 被 withClient 吞成 Failed，把真实失败原因覆盖掉。与 testConnection() 的写法一致。
                val probe = if (proposal.scanProblems.isEmpty()) {
                    null
                } else {
                    withContext(Dispatchers.IO) { NasConnectivityProbe(client).probe(root) }
                }
                lastProbe = probe
                // r275（R274-V）：成功扫描必须清掉旧的「连接失败」横幅；失败扫描把
                // 已经跑过的探针结果喂给横幅。见 NasConnectionBannerPolicy。
                if (cacheScopeKey() == scopeKey) {
                    connectionStatus = NasConnectionBannerPolicy.afterScan(root, probe)
                }
                // task: nas-step0 —— 扫描收尾：新预览与粘性清单一次对齐（proposed 先前已落）。
                updateBacklog(
                    proposal.backlog,
                    planned = proposal.planned().also { lastPlanned = it },
                    proposal = proposal
                )
                showingCachedBacklog = false
                // r780（真机排查「还原了 6 张，扫描回来还是 1569」）：每次扫描收尾把四类计数打出来，
                // 与 merge by path 的 +N 对读，就能分清「文件没回去」还是「扫描不认」。
                android.util.Log.i(
                    "LqQuarantine",
                    "scan done nas=${proposal.backlog.nasOnly.size} phone=${proposal.backlog.phoneOnly.size} " +
                        "mismatch=${proposal.backlog.sizeMismatch.size} aligned=${proposal.backlog.alignedCount} " +
                        "visited=${proposal.nasDirectoriesVisited} pruned=${proposal.nasDirectoriesPruned}"
                )
                // r481：扫描结论排查日志（用户报「删了照片四瓦片不更新」）——
                // 三行清单的首条封面 + 计数，与瓦片加载日志对读。
                android.util.Log.i(
                    "LqCover",
                    "scan done nasOnly=${proposal.backlog.nasOnly.size} " +
                        "nasOnlyCover=${proposal.backlog.nasOnly.firstOrNull()?.paths?.firstOrNull()} " +
                        "phoneOnly=${proposal.backlog.phoneOnly.size} " +
                        "phoneOnlyCover=${proposal.backlog.phoneOnly.firstOrNull { it.mediaType == com.liangqing.photos.sync.MediaType.IMAGE }?.uris?.firstOrNull()}"
                )
                // 扫描正常收尾（拿到完整清单）才记时刻 —— 节流只认成功的扫描，
                // 失败的（熔断/断连）下一次冷启动还要重试。
                preferences.lastScanAtMillis = System.currentTimeMillis()
                lastScanAtMillis = preferences.lastScanAtMillis
                // 写缓存失败不该影响本次扫描结果，吞掉即可。
                runCatching {
                    cache.save(cacheScopeKey(), proposal.backlog)
                    cacheSavedAtMillis = cache.savedAt(cacheScopeKey())
                }
            }
            // r775（用户报障「NAS 独有『失效条目核对』没有随扫描自动核对」）：以前核对只挂在
            // 「缓存恢复一次性(r614)」和「进页自动补扫成功(CollectionPages effect)」两条脆弱路径，
            // 普通下拉 / 冷启动扫描收尾都不触发 ⇒ 用户感觉「核对不起作用」。这里在扫描收尾统一补一次。
            autoPruneAfterScan()
            // 记历史必须放在 withClient **之后**：withClient 把异常吞成了 Failed 状态，
            // 只有回到这里才知道这一轮到底是拿到了结论，还是什么都没拿到。
            recordScanReport()
            // r459（用户报障「四瓦片缩略图不会自动更新」）：扫描/整理收尾后顺手刷新
            // 隔离区清单——封面与计数随最新的 firstOrNull 走，图库四瓦片不再停留在
            // 上次进卡片模式时的旧值。此前唯一刷新点是进卡片模式/整理范围页，
            // 图库 tab 长驻时同步完封面永不更新。扫描本身就是网络操作，多一个
            // 隔离区 PROPFIND 可接受；失败静默（refreshQuarantineCount 自带重试）。
            refreshQuarantineCount()
            // r491（P1-2 用户拍板 A）：缓存态被拒的隔离意图——本轮扫描成功收尾
            //（state=Planned、stickyBacklog 已更新）才核对续做；失败轮保留意图等下次。
            // 身份仍在 NAS 独有清单里才自动执行，不在的丢弃并留日志（多半已被别的入口处理过）。
            val pending = pendingAutoIsolate
            if (pending != null && state is SyncUiState.Planned) {
                pendingAutoIsolate = null
                autoIsolateQueued = 0
                val present = stickyBacklog?.nasOnly?.mapTo(HashSet()) { it.identity.key }
                    ?: emptySet()
                val plan = com.liangqing.photos.sync.AutoIsolateResume.plan(pending, present)
                // r594：跳过的项必须说出来。以前只写 logcat（dropped=N），界面看着就是
                // 「点了隔离，结果数字没变」——用户没法判断是失败还是本来就没了。
                resumeSkippedNote = if (plan.skipped.isEmpty()) null
                else ui(R.string.nasx_resume_skipped, plan.skipped.size)
                android.util.Log.i(
                    "LqAutoResume",
                    "resumed=${plan.run.size} skipped=${plan.skipped.size}"
                )
                if (plan.hasWork) {
                    cleanBacklog(plan.run)
                } else {
                    lastActionOutcome = NasActionOutcome.Rejected(
                        resumeSkippedNote ?: ui(R.string.nasx_resume_nothing_left)
                    )
                }
            }
        }
    }

    /** 最近几轮扫描的历史报告（spec 198）。空 = 还没扫过，或读缓存失败。 */
    var scanHistory by mutableStateOf<List<com.liangqing.photos.cache.NasScanReportRow>>(emptyList())
        private set

    fun refreshScanHistory() {
        viewModelScope.launch {
            scanHistory = runCatching { cache.reports() }.getOrDefault(emptyList())
        }
    }

    /**
     * 一轮扫描收尾后留一行历史。
     *
     * 熔断与失败那轮**更要留**：清单缓存是整表替换的，最新一份结论会把上一轮的原因覆盖掉，
     * 「昨天为什么整批被熔断」事后只能从历史里查。
     */
    private suspend fun recordScanReport() {
        val scope = cacheScopeKey()
        val now = System.currentTimeMillis()
        val failure = state as? SyncUiState.Failed
        val row = if (failure != null) {
            // 失败时 proposed 还是上一轮的，一个数字都不能采信，只留原因。
            com.liangqing.photos.cache.NasScanReportRow(
                scopeKey = scope, atMillis = now,
                outcome = com.liangqing.photos.nas.NasScanReport.OUTCOME_FAILED,
                quarantined = quarantineCount, note = failure.message
            )
        } else {
            val proposal = proposed ?: return
            val backlog = proposal.backlog
            com.liangqing.photos.cache.NasScanReportRow(
                scopeKey = scope, atMillis = now,
                outcome = com.liangqing.photos.nas.NasScanReport.outcomeOf(
                    proposal.plan.abort, backlog.block, proposal.scanProblems.size
                ),
                nasTotal = backlog.nasTotal, phoneTotal = backlog.phoneTotal,
                alignedCount = backlog.alignedCount, nasOnly = backlog.nasOnly.size,
                phoneOnly = backlog.phoneOnlyCount, sizeMismatch = backlog.sizeMismatch.size,
                quarantined = quarantineCount,
                dirsVisited = proposal.nasDirectoriesVisited,
                dirsPruned = proposal.nasDirectoriesPruned,
                problems = proposal.scanProblems.size,
                note = proposal.scanProblems.firstOrNull().orEmpty(),
                // r199 ⑧：目录名单按轮次落库，历史明细里才能逐条展开核对（只存内存只能看最新一轮）。
                prunedDirs = com.liangqing.photos.nas.NasScanReport.encodeList(proposal.prunedDirectories),
                problemItems = com.liangqing.photos.nas.NasScanReport.encodeList(proposal.scanProblems)
            )
        }
        runCatching { cache.recordReport(row) }
        scanHistory = runCatching { cache.reports() }.getOrDefault(scanHistory)
    }

    /** 唯一允许执行删除的入口：未预览、被熔断、或无可执行项时一律拒绝。 */
    fun confirmAndExecute() {
        val proposal = requireProposal() ?: return
        val root = activeRoot ?: return
        // r200 ⑥：点了「继续上次」就把已兑现的身份从本轮动作里摘掉，预览也按摘完的算。
        val effective = applyResumeKeys(proposal)
        val preview = buildPreview(effective.plan, effective.observed, effective.scanProblems)
        if (!preview.canExecute) {
            updateState(proposal.planned())
            return
        }

        executionTotal = effective.plan.actions.size
        updateState(SyncUiState.Scanning(SyncPhase.EXECUTE))
        viewModelScope.launch {
            withClient { client ->
                val report = coordinator(client, root).apply(effective)
                markSynced()
                clearCheckpoint()
                updateState(SyncUiState.Executed(report, preview))
            }
        }
    }

    /**
     * §4.5.1：规模熔断后的唯一出口。零删除 —— 只把"NAS 上已消失"承认进基线，
     * 否则下一轮会对着同一份旧基线重算出同一批消失并再次熔断，工具永久不可用。
     */
    fun rebaseAndCommit() {
        val proposal = requireProposal() ?: return
        val root = activeRoot ?: return
        if (proposal.plan.abort != AbortReason.SCALE_CIRCUIT_BREAKER) return

        updateState(SyncUiState.Scanning(SyncPhase.REBASE))
        viewModelScope.launch {
            withClient { client ->
                updateState(SyncUiState.RebaseReported(coordinator(client, root).rebase(proposal)))
                markSynced()
            }
        }
    }

    /**
     * §4.5 承诺的「逐项过目并显式授权」：把本轮疑似消失的身份列给界面，
     * 用户勾中哪些就只放行哪些，不勾就什么都不会动。空名单不能执行。
     */
    fun releaseCandidates(): List<com.liangqing.photos.sync.ReleaseCandidate> {
        val proposal = proposed ?: return emptyList()
        return com.liangqing.photos.sync.SyncPlanner.releaseCandidates(
            proposal.baseline, proposal.observed, preferences.policy()
        )
    }

    fun confirmRelease(approvedKeys: Set<String>) {
        val proposal = requireProposal() ?: return
        val root = activeRoot ?: return
        if (approvedKeys.isEmpty()) return

        updateState(SyncUiState.Scanning(SyncPhase.RELEASE))
        viewModelScope.launch {
            withClient { client ->
                val report = coordinator(client, root).releaseSelected(proposal, approvedKeys)
                markSynced()
                val preview = buildPreview(proposal.plan, proposal.observed, proposal.scanProblems)
                updateState(SyncUiState.Executed(report, preview))
            }
        }
    }

    /** §4.8.3 第 ③ 步：清单已由界面勾选并二次确认后才会走到这里。闸门拦下时**必须说原因**。 */
    fun cleanBacklog(selectedNasIdentities: Set<String> = emptySet()) {
        // 已经在跑就不要再排一次队：搬家是不可逆的，连点两下不该搬两遍。
        if (state is SyncUiState.Scanning) {
            reject(ui(NasIsolationFeedback.SCANNING)); return
        }
        val proposal = proposed
        if (proposal == null) {
            // r491（P1-2 用户拍板 A）：缓存态点了隔离——**记下意图**，扫描完成后自动续做，
            // 不让用户再点一次。勾中的身份 key（displayName@size）跨扫描稳定，可直接比对。
            // requireProposal() 会把状态切成 Failed（保留上一份预览），这里补一句用户能看见的原因。
            //
            // r594（r486 遗留账收口）：光记意图还不够 —— 用户点完隔离仍要自己找到「重新扫描」
            // 再点一下，三次交互才做完一件他想一次做完的事。现在**记下意图就立刻补扫**，
            // 扫完自动续做，一拍到底。
            // 顺序要紧：先落 Failed 回执，再起扫描（scanAndPlanInternal 会把 state 置 Scanning，
            // 反过来会把扫描进度盖掉）。
            if (selectedNasIdentities.isNotEmpty()) {
                pendingAutoIsolate = selectedNasIdentities
                autoIsolateQueued = selectedNasIdentities.size
                updateState(failedState(ui(NasIsolationFeedback.NO_PROPOSAL)))
                reject(ui(NasIsolationFeedback.NO_PROPOSAL_QUEUED))
                scanAndPlanInternal(prune = true)
                return
            }
            updateState(failedState(ui(NasIsolationFeedback.NO_PROPOSAL)))
            reject(ui(NasIsolationFeedback.NO_PROPOSAL))
            return
        }
        val root = activeRoot ?: run { reject(ui(NasIsolationFeedback.NO_ROOT)); return }
        if (!proposal.backlog.canCleanUp) {
            reject(
                // task: feedback-blocked-i18n —— 文案进资源，这里只落地成当前语言。
                NasIsolationFeedback.blockedByScan(proposal.backlog.block, proposal.backlog)
                    ?.format(getApplication<Application>().resources)
                    ?: ui(NasIsolationFeedback.EMPTY_BACKLOG)
            )
            return
        }
        // 界面勾了具体项时，只搬勾中的那些；空集合沿用旧行为（搬全部 NAS 独有）。
        if (selectedNasIdentities.isNotEmpty() &&
            selectedNasIdentities.none { key -> proposal.backlog.nasOnly.any { it.identity.key == key } }
        ) {
            reject(ui(NasIsolationFeedback.NOT_IN_BACKLOG)); return
        }

        // r310：emptySet 沿用旧行为（搬全部 NAS 独有）；先把这批身份记下来供展示态摘除。
        val processedKeys = selectedNasIdentities.ifEmpty {
            proposal.backlog.nasOnly.map { it.identity.key }.toSet()
        }
        lastCleanSelection = selectedNasIdentities
        // task: state-residue —— 取消后要落回「取消前那一页」（保留 Planned/Executed 语义），
        // 先把这一页记下来；下面 updateState 会把 state 换成 Scanning(CLEANUP)。
        val stateBeforeClean = state
        updateState(SyncUiState.Scanning(SyncPhase.CLEANUP))
        // r524（⑦批量进度+取消）：批量隔离上千项耗时以分钟计——存 Job 供「取消」按钮，
        // 进度逐条上报（已处理/总数），已兑现身份的 key 由 executor 构造注入的
        // onActionDone 断点链回收（见 cleanCompletedKeys），取消后只摘已搬走的那部分。
        cleanCompletedKeys = mutableSetOf()
        cleanProgress = CleanProgress(0, processedKeys.size)
        cleanPhase = true
        cleanJob = viewModelScope.launch {
            var done = false
            withClient { client ->
                val report = try {
                    coordinator(client, root).cleanBacklog(
                        proposal, selectedNasIdentities,
                        onProgress = { d, t -> cleanProgress = CleanProgress(d, t) }
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // 用户点了「取消」：已完成的动作已由断点链逐条兑现，剩余保持原位。
                    // r527（ocr 规则审查发现 #3）：协程已取消，suspend 调用必须包
                    // NonCancellable 才能真正执行（否则摘除静默失败 → 幽灵条目）。
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        lastActionOutcome = NasActionOutcome.Done(
                            message = ui(R.string.nasx_clean_cancelled_done, cleanCompletedKeys.size),
                            keys = cleanCompletedKeys.toSet()
                        )
                        cleanProgress = null
                        cleanJob = null
                        cleanPhase = false
                        if (cleanCompletedKeys.isNotEmpty()) {
                            applyPartialClean(proposal, cleanCompletedKeys.toSet())
                            // task: state-residue —— 以前只清进度三件套、state 仍停在
                            // Scanning(CLEANUP)：再点「批量隔离」会被「正在扫描」拒掉，
                            // awaitScanSettled() 也会一直等。这里落回取消前那一页，
                            // 清单已由 applyPartialClean 收敛到真实剩量。
                            val moved = cleanCompletedKeys.toSet()
                            updateState(
                                cancelledCleanTerminalState(
                                    previous = stateBeforeClean,
                                    remaining = proposed?.backlog
                                        ?: proposal.backlog.hidingQuarantinedNas(moved),
                                    cancelMessage = ui(
                                        R.string.nasx_clean_cancelled_done,
                                        moved.size
                                    )
                                )
                            )
                        } else {
                            updateState(failedState(ui(R.string.nasx_clean_cancelled_none)))
                        }
                    }
                    throw e
                }
                updateState(SyncUiState.BacklogCleaned(report))
                // r760（用户报障「上滑隔离后撤销失败」）：把这一轮真实搬走的去向落下来，
                // 回执上的「撤销」才能反向搬回。以前只有「单份直搬」那条路记，查看器走的批量路一个都没记。
                if (report.nasMoves.isNotEmpty()) {
                    lastNasQuarantineMoves = report.nasMoves.map {
                        LastNasQuarantine(originPath = it.originPath, quarantinePath = it.quarantinePath)
                    }
                    // r763：隔离成功后共享的隔离区清单缓存（图库四瓦片 / 牌堆）还停在旧的，
                    // 30 秒内进隔离区看到的还是上一份——直接作废，跟单份直搬路径同一口径。
                    QuarantineListCache.invalidate()
                }
                // r310（与 r304 applyIgnored 同源）：currentBacklog 首读 proposed?.backlog，
                // 以前只改 state ⇒ 隔离完清单纹丝不动，必须重扫才更新。
                // 只在 NAS 侧零失败时摘除；有失败就无法知道哪些真搬走了，宁可留着让用户重扫确认。
                if (report.nasFailures.isEmpty()) {
                    // r762：摘之前先留一份，撤销时把它并回清单。
                    rememberForUndo(processedKeys)
                    // task: nas-step0 C 类（有意保留）：这里只摘 proposed。state 已是本轮
                    // BacklogCleaned（结果页），stickyBacklog 在收尾的 markSynced 里一并同步 ——
                    // 换成 updateBacklog 会把结果页顶回预览，语义就变了。
                    val current = proposed
                    if (current != null) {
                        proposed = current.copy(
                            backlog = current.backlog.hidingQuarantinedNas(processedKeys)
                        )
                    }
                    // r487：搬走的文件必须从目录快照摘掉 + 目录 mtime 置 0，否则下轮扫描
                    // 按 mtime 剪枝继续用旧文件列表 ⇒ 清单里永远留着「缩略图 404、隔离也 404」的幽灵条目。
                    // 同时删缓存行，避免重启 App 又把它们摆出来；NAS 上一个文件都不动。
                    val movedPaths = NasStaleEntries.pathsOf(proposal.backlog.nasOnly, processedKeys)
                    invalidateSnapshots(movedPaths)
                    cache.removeNasOnly(processedKeys)
                }
                // r486：只有零失败才把 keys 交给界面摘除 —— 以前查看器无条件乐观摘除，
                // 搬失败时照片会从清单里消失（文件其实还在 NAS 上），用户下次扫描又看到它。
                // 失败原因写进 logcat：真机上「某些项搬不走」是常态（文件已在 NAS 上被移走/改名），
                // 只给用户一句结论、把细节留给排查，两边都不丢。
                if (report.nasFailures.isNotEmpty()) {
                    android.util.Log.i(
                        "LqQuarantine",
                        "cleanBacklog failures=${report.nasFailures.size} " +
                            report.nasFailures.take(3).joinToString(" | ")
                    )
                    // r525（⑧失败重试）：失败项数亮在页顶（pinnedNotice），点「重试」原样重跑。
                    lastCleanFailures = report.nasFailures.size
                } else {
                    lastCleanFailures = null
                }
                lastActionOutcome = NasActionOutcome.Done(
                    // task: feedback-blocked-i18n —— 同理，结论句按当前语言落地后再拼续做说明。
                    message = NasIsolationFeedback.result(
                        quarantined = report.identitiesQuarantinedOnNas,
                        movedPaths = report.nasPathsMoved,
                        failures = report.nasFailures.size
                    ).format(getApplication<Application>().resources) +
                        (resumeSkippedNote?.let { " $it" } ?: ""),
                    keys = if (report.nasFailures.isEmpty()) processedKeys else emptySet()
                )
                // r594：跳过说明只属于这一次续做，回执发出去就该清掉，别串到下一次隔离。
                resumeSkippedNote = null
                // r594（用户拍板 B）：NAS 隔离也进「累计整理」账本 —— 此前只有手机侧软删计入，
                // 隔离了上千项统计页却一字不提。张数取真正搬成功的身份数；
                // 字节只在**零失败**时记（有失败就不知道哪几项搬走了，宁可少记也不虚报）。
                runCatching {
                    val bytes = if (report.nasFailures.isEmpty()) {
                        val keys = processedKeys
                        proposal.backlog.nasOnly
                            .filter { it.identity.key in keys }
                            .sumOf { it.sizeBytes ?: 0L }
                    } else {
                        0L
                    }
                    com.tabula.v3.data.repository.CleanupStatsStore(getApplication())
                        .addCleaned(count = report.identitiesQuarantinedOnNas, bytes = bytes)
                }.onFailure {
                    android.util.Log.w("LqLedger", "记账失败：${it.message}")
                }
                done = true
                markSynced()
            }
            cleanPhase = false
            cleanProgress = null
            cleanJob = null
            // withClient 会吞异常并把原因写进 state；这里补一条回执，别让界面空等。
            if (!done) {
                val reason = (state as? SyncUiState.Failed)?.message
                lastActionOutcome = NasActionOutcome.Rejected(
                    reason?.takeIf { it.isNotBlank() }?.let { ui(R.string.nasx_clean_failed_with_reason, it) }
                        ?: ui(NasIsolationFeedback.FAILED_GENERIC)
                )
            }
        }
    }

    // ==================== r524（⑦批量进度+取消） ====================

    /** 批量隔离进行中的进度（已处理/总数）；null = 没在跑。界面据此显示进度条+取消按钮。 */
    var cleanProgress: CleanProgress? by mutableStateOf(null)
        private set

    /** 批量隔离的协程句柄；null = 没在跑。取消走 [cancelClean]。 */
    private var cleanJob: kotlinx.coroutines.Job? = null

    /** CLEANUP 期间为 true：executor 的 onActionDone 断点回调同时回填 [cleanCompletedKeys]。 */
    private var cleanPhase = false

    /** 本轮批量隔离已真正搬走的身份 key（逐条由断点回调回填）。
     *  r527（ocr 规则审查发现 #2）：断点回调在 Default 线程、UI 读主线程——并发集合。 */
    private var cleanCompletedKeys: MutableSet<String> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()

    /** r525（⑧失败重试）：上一轮隔离失败的项数；null=没有待重试的失败。 */
    var lastCleanFailures: Int? by mutableStateOf(null)
        private set

    /** 上一轮隔离的勾选集合（重试时原样重传；空集合=当时的「全部 NAS 独有」）。 */
    private var lastCleanSelection: Set<String> = emptySet()

    /** 取消正在跑的批量隔离：已完成项保留在隔离区，剩余仍留在清单里。 */
    fun cancelClean() {
        cleanJob?.cancel()
    }

    /** r525（⑧）：原样重跑上一轮失败的批量隔离（同一批勾选）。 */
    fun retryClean() {
        cleanBacklog(lastCleanSelection)
    }

    /**
     * 取消后的部分摘除：只摘已兑现（真搬进隔离区）的身份——清单缩到真实剩量、
     * 目录快照摘掉已搬走路径（防幽灵 404），NAS 零改动。与正常完成路径的
     * 「零失败摘全部」同源，只是 key 集换成 cleanCompletedKeys。
     */
    private suspend fun applyPartialClean(proposal: ProposedSync, keys: Set<String>) {
        rememberForUndo(keys)
        // task: nas-step0 C 类（有意保留）：取消路径只摘 proposed / stickyBacklog 两份载体，
        // state 仍是本轮结果页，不套 updateBacklog。
        val current = proposed
        if (current != null) {
            proposed = current.copy(backlog = current.backlog.hidingQuarantinedNas(keys))
        }
        // task: sync-bugfix —— 取消路径不会走到 cleanBacklog 收尾的 markSynced()（异常直接 rethrow），
        // 所以 stickyBacklog 必须在这里一起摘：否则清单页（读 proposed）对了，图库四瓦片
        // （读 stickyBacklog）的计数还停在取消前。
        stickyBacklog = stickyBacklog?.hidingQuarantinedNas(keys)
        val movedPaths = NasStaleEntries.pathsOf(proposal.backlog.nasOnly, keys)
        invalidateSnapshots(movedPaths)
        cache.removeNasOnly(keys)
    }

    /** 最近一次隔离的回执。界面消费后必须调 [consumeActionOutcome] 清空，避免重复弹提示。 */
    var lastActionOutcome: NasActionOutcome? by mutableStateOf(null)
        private set

    fun consumeActionOutcome() {
        lastActionOutcome = null
    }

    private fun reject(message: String) {
        lastActionOutcome = NasActionOutcome.Rejected(message)
    }

    /**
     * r664（用户实锤：「越整理越多，没有进入到隔离区」）：**缓存态直搬**。
     *
     * 进 NAS 牌堆时如果本轮没有「扫描并预览」的结论（`proposed == null`，清单来自上次扫描缓存），
     * 旧逻辑一律拒绝处置 —— 于是每一下上滑都白滑（还被乐观移除逻辑放回），用户看到的就是
     * 「没进隔离区 / 越整理越多」。这里补一条只动**这一份**的直搬：存在性由 MOVE 本身保证
     * （源已不存在 → 服务端报错 → 回滚放回牌堆），成功后再按与批量隔离同源的口径收尾
     * （快照失效、缓存摘除、隔离计数、清单摘除）。
     *
     * 返回 null = 成功；非空 = 失败原因。
     */
    private suspend fun quarantineNasDirect(item: com.liangqing.photos.deck.DeckMedia): String? {
        if (!nasEnabled || !isConnectionConfigured) return ui(R.string.nasx_err_not_configured_isolate)
        val root = activeRoot ?: preferences.configuredPhotosRoot()
            ?: return ui(R.string.nasx_err_root_missing)
        val quarantineRoot = preferences.configuredQuarantineRoot()
            ?: root.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
        val path = item.nasPaths.firstOrNull() ?: return ui(R.string.nasx_err_no_nas_path)
        val stateBefore = state
        var failure: String? = null
        try {
            withClient { client ->
                withContext(Dispatchers.IO) {
                    val month = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")
                        .format(java.time.LocalDate.now())
                    val destination = com.tabula.v3.data.repository
                        .NasDuplicatePolicy.quarantinePathFor(quarantineRoot, month, root, path)
                    val ensure = client.ensureCollection(destination.parent())
                    if (ensure is com.liangqing.photos.nas.NasOutcome.Failed) {
                        failure = ui(R.string.nasx_err_mkdir_failed, ensure.lastError)
                        return@withContext
                    }
                    when (val outcome = client.move(com.liangqing.photos.nas.NasPath.of(path), destination)) {
                        is com.liangqing.photos.nas.NasOutcome.Failed -> failure = outcome.lastError
                        is com.liangqing.photos.nas.NasOutcome.Success -> {
                            val keys = setOf(item.key)
                            invalidateSnapshots(setOf(path))
                            cache.removeNasOnly(keys)
                            com.liangqing.photos.app.QuarantineListCache.invalidate()
                            updateQuarantineCount(1)
                            // r690（用户拍板）：记录撤销窗口——牌堆回执出现「撤销」按钮，
                            // 点击反向 MOVE 回原位。下一次隔离覆盖上一个窗口（只撤最近一次）。
                            // r762：撤销要把条目放回清单，所以先把摘掉的那一条留一份。
                            rememberForUndo(keys)
                            lastNasQuarantineMoves = listOf(
                                LastNasQuarantine(
                                    originPath = path,
                                    quarantinePath = destination.value
                                )
                            )
                            // 与批量隔离同源的「累计整理」账本（批量路径在 cleanBacklog 收尾记账）。
                            runCatching {
                                com.tabula.v3.data.repository.CleanupStatsStore(getApplication())
                                    .addCleaned(count = 1, bytes = item.sizeBytes ?: 0L)
                            }
                            // task: nas-step0 C 类（有意保留）：缓存态直搬时 proposed 可能为 null，
                            // 或仍是「不可清理」的旧提案 —— 不套 updateBacklog（state / proposed
                            // 的落点各不相同）。但**三份载体都要摘这一项**：
                            // task: sync-bugfix —— proposed 以前漏了。currentBacklog 首读
                            // proposed?.backlog，漏掉这份就会出现「已搬进隔离区、NAS 独有里还在」
                            // 的幽灵条目（点进去必然找不到，重启后又消失）。
                            val proposalNow = proposed
                            if (proposalNow != null) {
                                proposed = proposalNow.copy(
                                    backlog = proposalNow.backlog.hidingQuarantinedNas(keys)
                                )
                            }
                            stickyBacklog = stickyBacklog?.hidingQuarantinedNas(keys)
                            (state as? SyncUiState.Planned)?.let { planned ->
                                updateState(planned.copy(backlog = planned.backlog.hidingQuarantinedNas(keys)))
                            }
                        }
                    }
                }
            }
        } finally {
            // withClient 会把异常吞成 Failed state；牌堆不该被换成错误页。
            if (state is SyncUiState.Failed && stateBefore !is SyncUiState.Failed) {
                updateState(stateBefore)
            }
        }
        return failure
    }

    /**
     * r690：撤销最近一次牌堆上滑隔离——反向 MOVE（隔离区 → 原位）。
     * 只动文件位置与计数/缓存，不触发重扫（当前牌堆不受干扰，清单下次扫描自然恢复）；
     * 累计整理账本回冲一笔（count=-1，Store 内 coerceAtLeast(0) 防负）。
     * @return true = 已放回原位；false = 失败（回执提示去隔离区手动放回）。
     */
    /**
     * r762（用户报障「撤销后在 NAS 独有里面也没有」）：撤销窗口里「被摘掉的清单条目」。
     *
     * 隔离成功会把条目从 proposed / state / stickyBacklog 和 Room 缓存里都摘掉，
     * 而撤销以前只做反向 MOVE —— 文件回到 NAS，清单却还停在「已经搬走」的样子，
     * 用户看到的就是「隔离区里没了，NAS 独有里也没有」。这里把摘的那几条留一份，
     * 撤销成功时原样并回去。
     */
    private var quarantinedForUndo: com.liangqing.photos.sync.BacklogReport? = null

    /**
     * r765（用户报障②：「隔离区松手下滑还原，NAS 独有里面找不到」）：按**原路径**留底的最近一批隔离条目。
     *
     * 隔离区还原以前只能靠「文件名@字节数」拼回身份键，拿不到字节数就整条丢弃（清单里永远少这一项）。
     * 而这一项原本就在清单里 —— 隔离时把它的原条目留一份，还原时按原路径直接取回，字节数拿不拿到都不影响。
     */
    private val removedByOriginPath = java.util.Collections.synchronizedMap(
        java.util.LinkedHashMap<String, com.liangqing.photos.sync.NasOnlyItem>()
    )

    /** 摘除前留底：只留这一批 key 对应的条目，其它一概不动。 */
    private fun rememberForUndo(keys: Set<String>) {
        if (keys.isEmpty()) return
        val source = currentBacklog ?: run {
            android.util.Log.i("LqQuarantine", "undo buffer skipped: backlog=null keys=${keys.size}")
            return
        }
        val nas = source.nasOnly.filter { it.identity.key in keys }
        val mismatch = source.sizeMismatch.filter { it.nasIdentity.key in keys }
        android.util.Log.i(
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
            android.util.Log.i(
                "LqQuarantine",
                "undo restore: buffer empty vm=${System.identityHashCode(this)}"
            )
            return
        }
        val base = currentBacklog
        val restored = if (base == null) removed else base.restoringQuarantined(removed)
        android.util.Log.i(
            "LqQuarantine",
            "undo restore add nas=${removed.nasOnly.size} mismatch=${removed.sizeMismatch.size} " +
                "baseNas=${base?.nasOnly?.size ?: -1} baseMismatch=${base?.sizeMismatch?.size ?: -1} " +
                "-> nas=${restored.nasOnly.size}"
        )
        // task: nas-step0 —— 三个载体 + 缓存同口径（updateBacklog 负责前三者）。
        updateBacklog(restored)
        runCatching { cache.save(cacheScopeKey(), restored) }
    }

    /**
     * r763（用户报障「隔离区下滑恢复后，NAS 独有里面恢复的比较慢」）：隔离区还原成功后
     * 立刻把这几条并回 NAS 独有清单，不再等自动扫描（15 分钟节流）。
     *
     * 隔离区页（[com.liangqing.photos.app.QuarantineViewModel]）与 NAS 清单各持一个 VM，
     * 这里只收「已经搬回 NAS 的条目」，用原路径 + 文件名 + 大小拼回身份键；拿不到大小的
     * 条目跳过（身份键离不开字节数，宁可不虚构一条）。下一轮真扫描会以磁盘为准再校一次。
     */
    suspend fun restoreQuarantinedEntries(items: List<com.liangqing.photos.nas.QuarantinedItem>) {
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
            withClient { client -> pathMerged = mergeRestoredPaths(client, restoredPaths) }
            android.util.Log.i(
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
            com.liangqing.photos.sync.NasOnlyItem(
                identity = com.liangqing.photos.sync.Identities.of(item.displayName, size),
                paths = listOf(item.originalPath.value),
                sizeBytes = size,
                lastModifiedMillis = item.lastModifiedMillis
            )
        }
        android.util.Log.i(
            "LqQuarantine",
            "quarantine restore: items=${items.size} sized=${restored.size} " +
                "baseNas=${currentBacklog?.nasOnly?.size ?: -1}"
        )
        if (restored.isEmpty()) {
            // r778：以前这里直接 return —— 拼不出条目（字节数缺失 / 清单里没留底）时，
            // 文件已经搬回 NAS，清单却一条都不加，用户看到的就是「两边都不见了」。
            // 现在无论如何都以磁盘为准校一次。
            repairBacklogFromDisk()
            return
        }
        val base = currentBacklog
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
        android.util.Log.i("LqQuarantine", "quarantine restore merged nas=${merged.nasOnly.size}")
        // task: nas-step0 —— 三个载体同口径（缓存另走 IO 回写）。
        updateBacklog(merged)
        // 界面先更新，Room 回写放 IO（调用点来自隔离区页的 LaunchedEffect，跑在主线程）。
        withContext(Dispatchers.IO) {
            runCatching { cache.save(cacheScopeKey(), merged) }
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
    private suspend fun invalidateSnapshots(paths: Set<String>) {
        if (paths.isEmpty()) return
        val roots = listOfNotNull(
            (activeRoot ?: preferences.configuredPhotosRoot())?.value,
            preferences.configuredQuarantineRoot()?.value
        )
        scanSnapshots.invalidatePaths(cacheScopeKey(), paths, roots)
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
    private fun repairBacklogFromDisk() {
        if (!nasEnabled) return
        if (scanJob?.isActive == true) return
        android.util.Log.i(
            "LqQuarantine",
            "repair rescan: nasOnly=${currentBacklog?.nasOnly?.size ?: -1} cached=${showingCachedBacklog}"
        )
        scanAndPlanInternal(prune = false)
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
    private suspend fun mergeRestoredPaths(
        client: com.liangqing.photos.nas.NasClient,
        paths: Collection<String>
    ): Int {
        val wanted = paths.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return 0
        val entries = ArrayList<com.liangqing.photos.sync.NasOnlyItem>()
        // r779：逐个文件 PROPFIND Depth:0（几百字节），**不是**列父目录 ——
        // Camera/ 这种目录 Depth:1 单响应 13.9MB，拿它确认一张照片回没回来等于又扫一遍。
        for (path in wanted) {
            val item = runCatching { client.stat(com.liangqing.photos.nas.NasPath.of(path)) }
                .getOrNull() ?: continue
            if (item.isCollection) continue
            // 尺寸拿不到就不编条目：身份键离不开字节数（与扫描口径一致）。
            val size = item.sizeBytes ?: continue
            android.util.Log.i(
                "LqQuarantine",
                "stat ok path=$path name=${item.displayName} size=$size"
            )
            entries += com.liangqing.photos.sync.NasOnlyItem(
                identity = com.liangqing.photos.sync.Identities.of(item.displayName, size),
                paths = listOf(item.path.value),
                sizeBytes = size,
                lastModifiedMillis = com.liangqing.photos.nas.NasDates.parseMillis(item.lastModified)
            )
        }
        if (entries.isEmpty()) return 0
        val base = currentBacklog ?: return 0
        val merged = base.restoringQuarantinedNas(entries)
        if (merged === base) return 0
        // task: nas-step0 —— 三个载体 + 缓存同口径。
        updateBacklog(merged)
        runCatching { cache.save(cacheScopeKey(), merged) }
        android.util.Log.i(
            "LqQuarantine",
            "merge by path: found=${entries.size} nasOnly ${base.nasOnly.size}->${merged.nasOnly.size}"
        )
        return merged.nasOnly.size - base.nasOnly.size
    }

    suspend fun undoNasQuarantine(): Boolean = withContext(Dispatchers.IO) {
        val moves = lastNasQuarantineMoves
        android.util.Log.i(
            "LqQuarantine",
            "undo start vm=${System.identityHashCode(this)} moves=${moves.size}"
        )
        if (moves.isEmpty()) return@withContext false
        var failures = 0
        // r779：这一轮真正搬回原位的路径 —— 撤完立刻按路径问一次磁盘，让界面**当场**更新。
        val restoredPaths = ArrayList<String>()
        var pathAdded = 0
        try {
            withClient { client ->
                // 按相反顺序搬回：同一身份的多份副本搬进隔离区时可能同名，逆序还原更贴近磁盘原状。
                for (move in moves.asReversed()) {
                    val outcome = client.move(
                        com.liangqing.photos.nas.NasPath.of(move.quarantinePath),
                        com.liangqing.photos.nas.NasPath.of(move.originPath)
                    )
                    when (outcome) {
                        is com.liangqing.photos.nas.NasOutcome.Success -> {
                            restoredPaths += move.originPath
                            // r773（用户报障「撤销后列表出现、刷新就没了」）：撤销把文件搬回 originPath，
                            // 以前只失效 quarantinePath 的目录快照 —— 原目录 mtime 仍「未变」，下次扫描
                            // 按旧快照（文件已不在）跳过该目录 ⇒ 刷新后条目又消失。两个方向都必须失效。
                            invalidateSnapshots(setOf(move.quarantinePath, move.originPath))
                            updateQuarantineCount(-1)
                            runCatching {
                                com.tabula.v3.data.repository.CleanupStatsStore(getApplication())
                                    .addCleaned(count = -1, bytes = 0L)
                            }
                        }
                        is com.liangqing.photos.nas.NasOutcome.Failed -> {
                            failures++
                            android.util.Log.i(
                                "LqQuarantine",
                                "undo ${move.quarantinePath} -> ${move.originPath} : ${outcome.lastError}"
                            )
                        }
                    }
                }
                // r779：搬完立刻按路径问磁盘（一个目录一次 Depth:1），把条目当场并回清单。
                if (restoredPaths.isNotEmpty()) {
                    pathAdded = mergeRestoredPaths(client, restoredPaths)
                    android.util.Log.i("LqQuarantine", "undo merge by path: +$pathAdded")
                }
            }
            com.liangqing.photos.app.QuarantineListCache.invalidate()
        } catch (e: Exception) {
            android.util.Log.i("LqQuarantine", "undo threw: ${e.message ?: e.javaClass.simpleName}")
            failures++
        }
        // 全部搬回才算成功；部分失败保留现场（用户可以去隔离区逐张放回）。
        if (failures == 0) {
            // r762（用户报障「撤销后在 NAS 独有里面也没有」）：文件搬回去了，清单也得同步跟着回去。
            restoreUndoneEntries()
            lastNasQuarantineMoves = emptyList()
            // r779：按路径合并已经当场生效时**不再**整轮重扫 —— 重扫要几秒到几十秒，
            // 用户看到的正是「过一会儿才出现」。只有路径合并取不到料时才退回重扫兜底。
            if (pathAdded == 0) repairBacklogFromDisk()
            true
        } else {
            false
        }
    }

    /**
     * r665（用户拍板）：隔离区条目上滑 = **从 NAS 彻底删除**。
     * 二次确认在界面层完成（LqConfirmDialog）；这里只负责真正 DELETE，成功后同步隔离计数与列表缓存。
     * 返回 null = 成功；非空 = 失败原因。
     */
    private suspend fun deleteQuarantinedNas(item: com.liangqing.photos.deck.DeckMedia): String? {
        if (!nasEnabled || !isConnectionConfigured) return ui(R.string.nasx_err_not_configured_delete)
        val path = item.primaryNasPath ?: return ui(R.string.nasx_err_no_quarantine_path)
        val stateBefore = state
        var failure: String? = null
        try {
            withClient { client ->
                withContext(Dispatchers.IO) {
                    when (val outcome = client.delete(com.liangqing.photos.nas.NasPath.of(path))) {
                        is com.liangqing.photos.nas.NasOutcome.Failed -> failure = outcome.lastError
                        is com.liangqing.photos.nas.NasOutcome.Success -> {
                            com.liangqing.photos.app.QuarantineListCache.invalidate()
                            updateQuarantineCount(-1)
                        }
                    }
                }
            }
        } finally {
            if (state is SyncUiState.Failed && stateBefore !is SyncUiState.Failed) {
                updateState(stateBefore)
            }
        }
        return failure
    }

    /** r666（用户拍板）：隔离区条目**下滑 = 放回原位**（上滑才是彻底删除）。 */
    suspend fun restoreFromDeckQuarantine(item: com.liangqing.photos.deck.DeckMedia): DeckDisposeOutcome =
        withContext(Dispatchers.IO) {
            val restorePath = item.restorePath
                ?: return@withContext DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_err_no_origin_path))
            val photosRoot = preferences.configuredPhotosRoot()
                ?: return@withContext DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_err_not_configured_restore))
            val client = WebDavNasClient(
                WebDavConfig(preferences.endpoint, preferences.username, preferences.password)
            )
            try {
                val quarantineRoot = preferences.configuredQuarantineRoot()
                    ?: photosRoot.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
                val repository = com.liangqing.photos.nas.QuarantineRepository(client, photosRoot, quarantineRoot)
                val quarantined = com.liangqing.photos.nas.QuarantinedItem(
                    path = NasPath.of(item.primaryNasPath ?: return@withContext DeckDisposeOutcome(false, ui(R.string.nasx_err_no_quarantine_path))),
                    originalPath = NasPath.of(restorePath),
                    month = "",
                    displayName = item.displayName,
                    sizeBytes = item.sizeBytes,
                    lastModifiedMillis = item.timeMillis
                )
                when (val outcome = repository.restore(quarantined)) {
                    com.liangqing.photos.nas.NasOutcome.Success -> {
                        QuarantineListCache.invalidate()
                        // r773（用户报障「隔离区下滑还原后 NAS 独有出现、刷新就没了」）：放回把文件
                        // 搬回 restorePath（原路径）—— 以前一条快照都没失效，下次扫描按旧 mtime 跳过
                        // 原目录、条目又被刷掉。原目录 + 隔离目录都要失效。
                        invalidateSnapshots(setOf(item.primaryNasPath ?: "", restorePath))
                        updateQuarantineCount(-1)
                        // r774：把刚放回的这条交出去，让隔离区页去问「手机上也要恢复吗」。
                        pendingDeckRestored = listOf(quarantined)
                        // r779（用户实测「撤销/还原后不立即呈现、过一会儿才出现」）：先按路径问磁盘
                        // （一个 Depth:1，几百毫秒），拿不到料才退回整轮重扫兜底。
                        val added = mergeRestoredPaths(client, listOf(restorePath))
                        android.util.Log.i("LqQuarantine", "deck restore merge by path: +$added")
                        if (added == 0) repairBacklogFromDisk()
                        DeckDisposeOutcome(ok = true, message = ui(R.string.nasx_restore_ok))
                    }
                    is com.liangqing.photos.nas.NasOutcome.Failed ->
                        DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_restore_failed, outcome.lastError))
                }
            } catch (e: Exception) {
                DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_restore_failed_plain, e.message ?: e.javaClass.simpleName))
            } finally {
                runCatching { client.close() }
            }
        }

    // task: nas-sync-i18n —— 本函数里三处「已把 NAS 那份移入隔离区，可在隔离区里还原。」**有意不迁**：
    // 这句含「移入隔离区」，NasDeckScreen 会把它交给 NasReceiptPolicy.fromLegacyText 判成
    // QUARANTINED（6s + 撤销按钮）；改英文会退化成 OTHER，撤销入口消失。
    // 要迁必须先让 DeckDisposeOutcome 显式带 kind（NasDeckScreen/回执策略，不在本 lane 白名单）。
    suspend fun disposeFromDeck(item: com.liangqing.photos.deck.DeckMedia): DeckDisposeOutcome =
        withContext(Dispatchers.IO) {
            when (com.liangqing.photos.deck.DeckDisposal.actionFor(item.source)) {
                com.liangqing.photos.deck.DisposalAction.QUARANTINE_NAS -> {
                    val current = proposed
                    val hasConclusion = current != null && current.backlog.canCleanUp
                    if (!hasConclusion) {
                        // r664：缓存态（本轮没跑「扫描并预览」）→ 直接搬这一份，见 quarantineNasDirect。
                        // r676（用户报障「上滑了照片还在」）：大小不同组也必须认 —— 它们只在
                        // sizeMismatch 里（r725 的清单互斥），以前一律被拒并插回牌堆。
                        val backlogNow = currentBacklog
                        val inList = backlogNow?.nasOnly?.any { it.identity.key == item.key } == true ||
                            backlogNow?.sizeMismatch?.any { it.nasIdentity.key == item.key } == true
                        if (!inList) {
                            return@withContext DeckDisposeOutcome(
                                ok = false,
                                message = ui(R.string.nasx_err_not_in_backlog_cached)
                            )
                        }
                        val failure = quarantineNasDirect(item)
                        return@withContext if (failure == null) {
                            DeckDisposeOutcome(
                                ok = true,
                                message = "已把 NAS 那份移入隔离区，可在隔离区里还原。"
                            )
                        } else {
                            DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_dispose_isolate_failed, failure))
                        }
                    }
                    val inConclusion = current.backlog.nasOnly.any { it.identity.key == item.key } ||
                        current.backlog.sizeMismatch.any { it.nasIdentity.key == item.key }
                    if (!inConclusion) {
                        return@withContext DeckDisposeOutcome(
                            ok = false,
                            message = ui(R.string.nasx_err_not_in_backlog_round)
                        )
                    }
                    // 大小不同组不在 cleanBacklog 的 nasOnly 口径里 —— 走单份直搬。
                    if (current.backlog.nasOnly.none { it.identity.key == item.key }) {
                        val failure = quarantineNasDirect(item)
                        return@withContext if (failure == null) {
                            DeckDisposeOutcome(
                                ok = true,
                                message = "已把 NAS 那份移入隔离区，可在隔离区里还原。"
                            )
                        } else {
                            DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_dispose_isolate_failed, failure))
                        }
                    }
                    cleanBacklog(setOf(item.key))
                    DeckDisposeOutcome(
                        ok = true,
                        message = "已把 NAS 那份移入隔离区，可在隔离区里还原。"
                    )
                }
                com.liangqing.photos.deck.DisposalAction.TRASH_PHONE -> {
                    deletePhoneOnly(item.phoneUris)
                    DeckDisposeOutcome(ok = true, message = ui(R.string.nasx_trash_submitted))
                }
                com.liangqing.photos.deck.DisposalAction.DELETE_QUARANTINE -> {
                    // r665：彻底删除（界面已二次确认）；失败放回牌堆可重试。
                    val failure = deleteQuarantinedNas(item)
                    if (failure == null) {
                        DeckDisposeOutcome(ok = true, message = ui(R.string.nasx_delete_permanent_ok))
                    } else {
                        DeckDisposeOutcome(ok = false, message = ui(R.string.nasx_delete_failed, failure.orEmpty()))
                    }
                }
            }
        }

    /**
     * 把一批身份标为"忽略"：不再出现在任何清单里，也不再被算作差异。
     *
     * 只是记账，不动任何文件 —— 这是历史累积里唯一"零风险"的处置方式，
     * 所以放在最前面：用户常常先要的是"别再来烦我"，而不是删除。
     */
    fun ignoreIdentities(identityKeys: Set<String>) {
        if (identityKeys.isEmpty()) return
        val merged = preferences.ignoredIdentities + identityKeys
        preferences.ignoredIdentities = merged
        applyIgnored(merged)
    }

    /** 清空忽略名单：让所有差异重新出现。 */
    fun clearIgnoredIdentities() {
        preferences.ignoredIdentities = emptySet()
        applyIgnored(emptySet())
    }

    /**
     * r304：把忽略名单落到**两处**，不只是 `state`。
     *
     * `currentBacklog` 的第一优先级是 `proposed?.backlog`，以前这里只更新 `state`
     * ⇒ 界面「已忽略 N 项」的计数涨了、清单数量却纹丝不动（设备实测 228 项不变）。
     *
     * - 有 `proposed`（本次会话刚扫过）：重新 analyze，proposed 与 state 一起换。
     * - 只有缓存态（`restoreCachedBacklog` 造的 Planned，`proposed == null`）：没有 `observed`
     *   可以重算，按同一口径过滤现有报告（[com.liangqing.photos.sync.hidingIgnored]）。
     */
    private fun applyIgnored(ignored: Set<String>) {
        ignoredCount = ignored.size
        val proposal = proposed
        if (proposal != null) {
            val refreshed = proposal.copy(
                backlog = com.liangqing.photos.sync.BacklogPlanner.analyze(
                    proposal.observed, policy, ignored
                )
            )
            // task: nas-step0 —— 重算出的新清单落地：proposed 整份换、state 强制换新预览、
            // stickyBacklog 跟着换（r481：忽略也是瓦片可见的变化）。
            updateBacklog(
                refreshed.backlog,
                planned = refreshed.planned(),
                proposal = refreshed
            )
            return
        }
        val current = state
        when (current) {
            is SyncUiState.Planned -> {
                val filtered = current.backlog.hidingIgnored(ignored)
                // task: nas-step0 —— 缓存态：state 与 stickyBacklog 一起换（proposed 本来为 null）。
                // r486：以前这里写的是 `current.backlog`（**没过滤**的那份）——
                // 图库四瓦片读 stickyBacklog，于是「忽略了 1 项」瓦片计数还是旧的。
                updateBacklog(filtered, planned = current.copy(backlog = filtered))
            }
            // r486：点过隔离失败后 state 会是 Failed(previous=上一份 Planned)，而
            // currentBacklog 优先读 previous —— 只改 stickyBacklog 不生效（模拟器实测：
            // 忽略后本页 228 项纹丝不动，退回重进才变 227）。
            is SyncUiState.Failed -> {
                val prev = current.previous
                if (prev != null) {
                    val filtered = prev.backlog.hidingIgnored(ignored)
                    updateState(current.copy(previous = prev.copy(backlog = filtered)))
                    // 此时 state 是 Failed ⇒ updateBacklog 只补 stickyBacklog。
                    updateBacklog(filtered)
                } else {
                    // task: nas-step0 C 类（有意保留）：只有 stickyBacklog 这一份载体（中间态）。
                    stickyBacklog = stickyBacklog?.hidingIgnored(ignored)
                }
            }
            // 缓存态但 state 已不是 Planned（Idle / BacklogCleaned）：清单由 stickyBacklog 支撑。
            // task: nas-step0 C 类（有意保留）：同上，只补 stickyBacklog 这一份。
            else -> stickyBacklog = stickyBacklog?.hidingIgnored(ignored)
        }
    }

    /** r486：必须是 Compose state —— 以前是普通 getter，忽略后「已忽略 N 项」那行不会出现。 */
    var ignoredCount: Int by mutableStateOf(preferences.ignoredIdentities.size)
        private set

    var pruneProgress: PruneProgress by mutableStateOf(PruneProgress())
        private set

    /**
     * r491（P1-2 用户拍板 A）：缓存态点了隔离但被拒时记下的身份意图。
     * 扫描成功收尾后核对——身份仍在 NAS 独有清单里就自动续做（[cleanBacklog]），
     * 已经不在（被别的入口处理过）就丢弃并留日志。空 = 没有待续做的意图。
     */
    private var pendingAutoIsolate: Set<String>? = null

    /**
     * r614（用户报障③）：启动自动清理失效条目的进程级闸门。
     * restoreCachedBacklog 在牌堆/同步页/图库多处都会被调，没有这个闸每翻一页就核对一遍 NAS。
     * true = 本进程已试过一次（用户原话「每次启动APP自动清理」⇒ 每进程一次即可）。
     */
    private var autoPruneAttempted = false

    /**
     * r594：缓存态已排队、正在补扫的隔离项数（0 = 没有排队）。
     *
     * 界面用它把「点了没反应」变成「点了已经在办」：清单页顶部提示改口为
     * 「已记下 N 项，补扫完成后自动隔离」。扫描收尾（成功续做 / 全部丢弃）即清零。
     */
    var autoIsolateQueued: Int by mutableIntStateOf(0)
        private set

    /**
     * r594：自动续做时被跳过的项数说明，拼进这次隔离的 Done 回执里后即清空。
     * 只有「缓存态点了隔离 → 补扫 → 部分项已不在」这条路径会写它。
     */
    private var resumeSkippedNote: String? = null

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
    private fun autoPruneAfterScan() {
        if (state !is SyncUiState.Planned) return
        val backlog = stickyBacklog ?: return
        if (backlog.nasOnly.isEmpty() || pruneProgress.running) return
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
     */
    /**
     * @param silent r780（真机实测）：自动跑（扫描收尾、进页）时**不许发回执** ——
     *   原来它会把「已把 N 项移入隔离区…撤销」那条回执顶掉，用户点到的「撤销」对应的其实是
     *   别的动作（甚至只是本地清单更新），于是「点了撤销没反应 / 两边都不见了」。
     *   手动点「核对」时才发回执。
     */
    fun pruneMissingNasEntries(silent: Boolean = false) {
        if (pruneProgress.running) return
        val report = currentBacklog ?: run {
            lastActionOutcome = NasActionOutcome.Rejected(ui(R.string.nasx_prune_need_backlog))
            return
        }
        val items = report.nasOnly
        if (items.isEmpty()) {
            lastActionOutcome = NasActionOutcome.Rejected(ui(R.string.nasx_prune_nothing))
            return
        }
        // r487：核对只需要「配置的备份根」，不需要本轮扫描结论。
        // 冷启动缓存态下 activeRoot 仍是 null（只有 scanAndPlan 会赋值），
        // 直接拿它会让按钮一按就回「连接没配好」——真机实测踩到。
        val root = activeRoot ?: preferences.configuredPhotosRoot() ?: run {
            lastActionOutcome = NasActionOutcome.Rejected(
                ui(R.string.nasx_prune_not_configured)
            )
            return
        }
        val dirs = NasStaleEntries.directoriesOf(items)
        if (dirs.isEmpty()) {
            lastActionOutcome = NasActionOutcome.Rejected(ui(R.string.nasx_prune_no_paths))
            return
        }
        val stateBefore = state
        android.util.Log.i("LqPrune", "start items=${items.size} dirs=${dirs.size}")
        pruneProgress = PruneProgress(running = true, done = 0, total = dirs.size)
        viewModelScope.launch {
            val listed = HashMap<String, Set<String>>()
            val unknown = HashSet<String>()
            var done = 0
            withClient { client ->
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
                            pruneProgress = PruneProgress(running = true, done = done, total = dirs.size)
                        }
                    }
                }
            }
            // withClient 会把异常吞成 Failed；核对失败不该把当前清单换成错误页。
            if (state is SyncUiState.Failed && stateBefore !is SyncUiState.Failed) {
                updateState(stateBefore)
            }
            val keys = NasStaleEntries.keysToPrune(items, listed, unknown)
            android.util.Log.i(
                "LqPrune",
                "done listed=${listed.size} unknown=${unknown.size} keys=${keys.size}"
            )
            if (keys.isNotEmpty()) {
                applyPruned(keys)
                withContext(Dispatchers.IO) {
                    invalidateSnapshots(NasStaleEntries.pathsOf(items, keys))
                    cache.removeNasOnly(keys)
                }
            }
            pruneProgress = PruneProgress(running = false, done = dirs.size, total = dirs.size)
            // r780：自动核对一律不发回执 —— 否则会顶掉「已把 N 项移入隔离区…撤销」，
            // 用户点到的撤销对应的就是别的动作（真机实测踩到：回执变成「已清理 1 项失效条目」）。
            if (!silent) {
                lastActionOutcome = NasActionOutcome.Done(
                    message = NasStaleEntries.result(keys.size, unknown.size),
                    keys = keys
                )
            }
        }
    }

    /** r487：清理结果落到 proposed / state / stickyBacklog 三处，口径与 applyIgnored 同源。 */
    private fun applyPruned(keys: Set<String>) {
        val proposal = proposed
        if (proposal != null) {
            val filtered = proposal.backlog.hidingQuarantinedNas(keys)
            val refreshed = proposal.copy(backlog = filtered)
            // task: nas-step0 —— 三处一次对齐（proposed 整份换、state 换新预览、粘性跟着换）。
            updateBacklog(filtered, planned = refreshed.planned(), proposal = refreshed)
            return
        }
        when (val current = state) {
            is SyncUiState.Planned -> {
                val filtered = current.backlog.hidingQuarantinedNas(keys)
                // task: nas-step0 —— 缓存态：state 与 stickyBacklog 一起换。
                updateBacklog(filtered, planned = current.copy(backlog = filtered))
            }
            is SyncUiState.Failed -> {
                val prev = current.previous
                if (prev != null) {
                    val filtered = prev.backlog.hidingQuarantinedNas(keys)
                    updateState(current.copy(previous = prev.copy(backlog = filtered)))
                    // 此时 state 是 Failed ⇒ updateBacklog 只补 stickyBacklog。
                    updateBacklog(filtered)
                } else {
                    // task: nas-step0 C 类（有意保留）：只有 stickyBacklog 这一份载体（中间态）。
                    stickyBacklog = stickyBacklog?.hidingQuarantinedNas(keys)
                }
            }
            // task: nas-step0 C 类（有意保留）：同上，只补 stickyBacklog 这一份。
            else -> stickyBacklog = stickyBacklog?.hidingQuarantinedNas(keys)
        }
    }

    fun updatePolicy(mirrorOnPhoneDelete: Boolean, mirrorOnNasDelete: Boolean, allowBulk: Boolean) {
        preferences.setMirrorOnPhoneDelete(mirrorOnPhoneDelete)
        preferences.setMirrorOnNasDelete(mirrorOnNasDelete)
        preferences.setAllowBulkMirror(allowBulk)
        policy = preferences.policy()
    }

    /**
     * 拼出 NAS 上某个绝对路径的完整 URL，供清单里的缩略图直接用。
     *
     * r485：改用 [NasEncoding.encode] 逐段**严格**编码。`Uri.encode` 不会编码 `( ) ! * '`
     * 这些子分隔符，而极空间对未编码的括号实测取不到（`QuarkScan/…_001(1).jpg` 取图失败
     * ⇒ 缩略图空白格，日志里随后落到 `loadVideoFrame` 的 MediaMetadataRetriever）。
     * WebDAV 的扫描/搬运一直走 `NasEncoding`，所以「文件操作正常、只有缩略图空白」。
     */
    fun urlFor(nasPath: String): String =
        preferences.endpoint.trimEnd('/') +
            nasPath.split('/').joinToString("/") { com.liangqing.photos.nas.NasEncoding.encode(it) }

    var tailProbe by mutableStateOf(TailProbeState())
        private set

    /**
     * 抽样内容探针：从「NAS 独有」里挑命名判不出、体积够大的 jpg/jpeg，随机取 [sampleSize] 项，
     * 每项只拉尾部 64 KB 找内嵌 MP4/QuickTime 头，结论写进缓存（含"测过但不是"，下次不再重复下载）。
     */
    fun runTailProbe(sampleSize: Int = 200) {
        if (tailProbe.running) return
        val repo = com.tabula.v3.data.media.MediaFeatureRepository.get(getApplication())
        val resolver = com.liangqing.photos.nas.NasLiveResolver(repo.nasVerdicts)
        val candidates = currentBacklog?.nasOnly.orEmpty().filter { item ->
            val name = item.identity.key.substringBeforeLast('@')
            val path = item.paths.firstOrNull().orEmpty()
            resolver.needsContentProbe(urlFor(path), path, name, item.sizeBytes)
        }.shuffled().take(sampleSize)
        if (candidates.isEmpty()) {
            tailProbe = TailProbeState(
                note = ui(R.string.nasx_probe_nothing)
            )
            return
        }
        tailProbe = TailProbeState(running = true, total = candidates.size)
        viewModelScope.launch {
            var done = 0
            var hits = 0
            var failed = 0
            val results = mutableMapOf<String, Boolean>()
            // 计数在这里直接累加是安全的：mapLimited 的 async 跑在调用方上下文（Main.immediate），
            // 四个任务只是交错、并不并行，下载本身在 NasTailProbe 内部切到 IO。
            com.liangqing.photos.nas.mapLimited(candidates, limit = 4) { item ->
                val path = item.paths.firstOrNull().orEmpty()
                val url = urlFor(path)
                val verdict = com.liangqing.photos.nas.NasTailProbe.verdict(url, authHeader(), item.sizeBytes)
                done += 1
                // 键必须走 nasFeatureKey：读侧（NasLiveResolver）查的是 "nasurl|<url>"，
                // 这里以前直接写裸 URL，实测库里 147 条全对不上，等于每开一次 App 就重测一遍。
                val cacheKey = com.liangqing.photos.nas.nasFeatureKey(url)
                when (verdict) {
                    true -> { hits += 1; results[cacheKey] = true }
                    false -> results[cacheKey] = false
                    // 拉不到 = 不知道，不写"不是"，下次还能重测
                    null -> failed += 1
                }
                tailProbe = tailProbe.copy(done = done, hits = hits, failed = failed)
                Unit
            }
            val stored = repo.recordNasVerdicts(results)
            // 回执要读回库里的条数，不能只报"测到多少"：r196 在模拟器上实测「命中 63 项」
            // 而 `nas_content_feature` 始终 0 行 —— 结论没落库，下次开机就白测一遍。
            android.util.Log.i(
                "NasProbe",
                "wrote=${results.size} stored=$stored db=" +
                    getApplication<android.app.Application>()
                        .getDatabasePath(com.liangqing.photos.index.MediaFeatureDatabase.FILE_NAME)
                        .absolutePath
            )
            tailProbe = tailProbe.copy(
                running = false,
                note = ui(R.string.nasx_probe_head, done, hits) +
                    (if (failed > 0) ui(R.string.nasx_probe_failed, failed) else "") +
                    ui(R.string.nasx_probe_stored, stored) +
                    if (stored < results.size) ui(R.string.nasx_probe_partial, results.size)
                    else ui(R.string.nasx_note_end)
            )
        }
    }

    /** Basic 头只在内存里拼，绝不写日志。 */
    fun authHeader(): String =
        "Basic " + android.util.Base64.encodeToString(
            "${preferences.username}:${preferences.password}".toByteArray(),
            android.util.Base64.NO_WRAP
        )

    fun saveConnection(
        endpoint: String,
        username: String,
        password: String,
        shareName: String,
        photosBackupPath: String,
        quarantinePath: String
    ) {
        preferences.endpoint = endpoint
        preferences.username = username
        preferences.password = password
        preferences.shareName = shareName
        preferences.photosBackupRelativePath = photosBackupPath
        preferences.quarantineRelativePath = quarantinePath
        policy = preferences.policy()
        // task: nas-step0 C 类（有意保留）：换连接只作废「本轮提案」（下一次扫描重算），
        // 不碰 state / stickyBacklog —— 缓存清单照常可看，testConnection 也会保住它。
        proposed = null
        activeRoot = preferences.configuredPhotosRoot()
        // 保存完立刻验证一次：不然用户只能"猜"自己填对没有。
        testConnection()
    }

    /** 进页面时补跑一次（只在还没测过、且配置齐全时），避免每次返回都白打几个请求。 */
    fun ensureConnectionChecked() {
        if (!nasEnabled) return
        if (connectionStatus is ConnectionStatus.Unknown && isConnectionConfigured) testConnection()
    }

    val isConnectionConfigured: Boolean
        get() = endpoint.isNotBlank() && username.isNotBlank() &&
            password.isNotBlank() && shareName.isNotBlank()

    /**
     * 连接自检。刻意不复用 [withClient]：那条路径会把异常写成 `state = Failed`，
     * 而"测一下连接"不该把页面上已有的扫描结果清掉。
     */
    fun testConnection() {
        val root = preferences.configuredPhotosRoot()
        if (root == null || !isConnectionConfigured) {
            // 全新安装时一个字段都没填，标成红色的"连接失败"是在吓人；
            // 只有"填了一部分"才值得报错。
            val touched = endpoint.isNotBlank() || username.isNotBlank() ||
                password.isNotBlank() || shareName.isNotBlank()
            connectionStatus = if (touched) {
                ConnectionStatus.Failed(ui(R.string.nasx_err_conn_missing_fields), null)
            } else {
                ConnectionStatus.Unknown
            }
            return
        }
        // 连点「重新检测」时只保留最后一次：上一次探测晚回来会把新结果覆盖成旧的。
        connectionJob?.cancel()
        connectionStatus = ConnectionStatus.Checking
        connectionJob = viewModelScope.launch {
            val client = WebDavNasClient(WebDavConfig(preferences.endpoint, preferences.username, preferences.password))
            try {
                val report = withContext(Dispatchers.IO) { NasConnectivityProbe(client).probe(root) }
                // r275：映射提为 NasConnectionBannerPolicy.fromProbe（与扫描后刷新共用一份），文案零变化。
                connectionStatus = NasConnectionBannerPolicy.fromProbe(report, root)
            } catch (e: Exception) {
                connectionStatus = ConnectionStatus.Failed(
                    reason = e.message ?: e.javaClass.simpleName,
                    hint = ui(R.string.nasx_err_conn_unreachable)
                )
            } finally {
                runCatching { client.close() }
            }
        }
    }

    private suspend fun withClient(block: suspend (NasClient) -> Unit) {
        val client = WebDavNasClient(WebDavConfig(preferences.endpoint, preferences.username, preferences.password))
        try {
            block(client)
        } catch (e: kotlinx.coroutines.CancellationException) {
            // r527（ocr 规则审查发现 #1）：取消必须放行——吞掉它会让外层的取消回执
            // （已取消 N 项 + applyPartialClean）永远走不到，state 卡 Failed 且清单不摘。
            throw e
        } catch (e: Exception) {
            updateState(failedState(e.message ?: e.javaClass.simpleName))
        } finally {
            client.close()
        }
    }

    private fun coordinator(client: NasClient, root: NasPath): SyncCoordinator {
        // 隔离区现在默认在备份根之外（放里面会被极空间相册重新索引）。
        // 仍把它加进排除前缀，是为了兼容用户自己把它配回备份根下面的情况。
        val quarantineRoot = preferences.configuredQuarantineRoot() ?: root.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
        return SyncCoordinator(
            index = index,
            nasScanner = NasScanner(client, excludedPrefixes = setOf(quarantineRoot)),
            phoneSource = PhoneMediaSource(AndroidMediaRowSource(getApplication<Application>().contentResolver)),
            executor = SyncExecutor(
                nas = client,
                phone = phoneDeleter,
                ledger = index,
                photosRoot = root,
                quarantineRoot = quarantineRoot,
                onActionDone = { key ->
                    // r524（⑦）：隔离批次进行中逐条回填已兑现身份——取消后只摘这一部分。
                    if (cleanPhase) cleanCompletedKeys.add(key)
                    // 只有 confirmAndExecute 这条批量执行路径记账；其它执行入口不产生断点。
                    if (executionTotal > 0) {
                        preferences.markExecutionDone(executionTotal, key)
                        checkpoint = preferences.checkpoint()
                    }
                }
            ),
            policy = { policy },
            ignoredIdentities = { preferences.ignoredIdentities },
            // r482：手机侧软删（App 回收站记账，文件不动）的 URI 集合——扫描的手机快照
            // 必须摘掉这些行，否则软删的照片在扫描眼里「手机上还有」，手机独有清单不减、
            // NAS 独有不增，四瓦片永远停在删除前（用户复验「刷新都不行」的真正根因）。
            excludedPhoneUris = {
                com.tabula.v3.data.repository.RecycleBinManager
                    .getInstance(getApplication<Application>())
                    .loadRecycleBin()
                    .mapTo(HashSet()) { it.uri.toString() }
            },
            loadSnapshots = { scanSnapshots.load(cacheScopeKey()) },
            saveSnapshots = { scanSnapshots.save(cacheScopeKey(), it) }
        )
    }
}
