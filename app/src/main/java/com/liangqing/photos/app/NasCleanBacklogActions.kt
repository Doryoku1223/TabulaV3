package com.liangqing.photos.app

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.sync.ExecutionReport
import com.liangqing.photos.sync.NasIsolationFeedback
import com.liangqing.photos.sync.NasStaleEntries
import com.liangqing.photos.sync.hidingQuarantinedNas
import com.tabula.v3.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// task: clean-backlog —— 批量隔离（cleanBacklog 全家）从 NasSyncViewModel 原位搬出。
//
// 边界为什么是这几个函数：它们共同回答同一个问题 —— **清单里勾中的一批 NAS 独有条目，
// 怎么一次性搬进隔离区，以及中途被取消时怎么收尾**。cleanBacklog 是入口，
// cancelClean / retryClean 是它的两个按钮，applyPartialClean 是取消路径的清单收敛口。
//
// 留在宿主的三样（刻意不搬）：
// ① pruneNasCarriers —— 它是**整个 VM** 的清单写口，单份直搬（quarantineNasDirect）也在用；
// ② cancelledCleanTerminalState —— 纯函数，留在 NasSyncModels 供行为单测直接钉；
// ③ state / proposed / stickyBacklog 三个载体本身 —— 扫描、执行、清单收敛都在读写它们。
// 上面这些都通过 [CleanBacklogHost] / [CleanBacklogBookkeeping] 两个窄口注入，不持有 ViewModel。

/**
 * task: clean-backlog —— 批量隔离要读写的宿主面（状态机 + 清单三载体 + 收尾）。
 *
 * 为**这一个动作**单独定义，而不是把 ViewModel 整个递进来：取消路径必须能读回
 * 「取消前那一页」（[state]）并写回终态（[setState]），这两件事以前是 private 字段的
 * 直接赋值，搬走后要能被单测用假实现替换。
 */
internal interface CleanBacklogHost {
    /** 当前状态机；入口闸门与「取消前那一页」都读它。 */
    val state: SyncUiState

    /** 本轮扫描结论；批量隔离只搬它列出的 NAS 独有条目。 */
    val proposal: ProposedSync?

    /** 宿主的 `activeRoot`。★ 刻意不退回偏好里的根：与搬出前逐字一致（null 就回 NO_ROOT）。 */
    val root: NasPath?

    /** 等价于宿主的 `updateState(next)`。 */
    fun setState(next: SyncUiState)

    /**
     * 等价于宿主的 `proposed = next`。
     *
     * 成功路径只摘 proposed：state 已是本轮的结果页（BacklogCleaned），stickyBacklog 在
     * 收尾的 markSynced 里一并同步 —— 换成三写口会把结果页顶回预览，语义就变了。
     */
    fun setProposal(next: ProposedSync?)

    /** 等价于宿主的 `pruneNasCarriers(keys)`：proposed / state / sticky 一次摘掉。 */
    fun pruneCarriers(keys: Set<String>)

    /** 等价于宿主的 `failedState(message)`：错误页仍保住上一份预览。 */
    fun failed(message: String): SyncUiState

    /** 等价于宿主的 `markSynced()`：记账 + 把动作后的清单同步给 stickyBacklog。 */
    fun markSynced()
}

/**
 * task: clean-backlog —— 隔离真正落地后的本地记账。
 *
 * 这几件事都只动**本地**（撤销留底 / 撤销窗口 / 目录快照 / 积压缓存 / 累计整理账本），
 * 共同点是「文件已经搬走了，本地要跟着认账」；收在一起是为了不让构造函数再散成十几个回调。
 */
internal interface CleanBacklogBookkeeping {
    /** 摘除前留底（撤销时并回清单）。 */
    fun rememberForUndo(keys: Set<String>)

    /** 落撤销窗口：回执上的「撤销」据此反向搬回。 */
    fun recordMoves(moves: List<LastNasQuarantine>)

    /** 作废目录快照（带祖先链），否则下一轮扫描按旧 mtime 剪枝、幽灵条目复现。 */
    suspend fun invalidateSnapshots(paths: Set<String>)

    /** 从 Room 积压缓存里摘掉这些身份。 */
    suspend fun removeNasOnlyFromCache(keys: Set<String>)

    /** 累计整理账本（张数 / 字节）。宿主内部自己兜异常，这里只负责按口径算数。 */
    fun addCleaned(count: Int, bytes: Long)
}

/**
 * task: clean-backlog —— 「批量隔离」的完整状态与动作。
 *
 * 从 [NasSyncViewModel] 原位搬出（r310 / r487 / r524 / r525 / r527 / r594 / r760 那几段）。
 * **不是 ViewModel**：进度与批次状态归它自己所有，宿主状态通过窄口读写，
 * 因此单测里能用假实现直接构造（见 `NasCleanCancelStateTest`）。
 *
 * 行为与搬出前逐行一致：只 MOVE 不删除；有失败就不摘清单；取消后只摘已兑现的部分。
 */
internal class NasCleanBacklogActions(
    private val scope: CoroutineScope,
    private val host: CleanBacklogHost,
    private val bookkeeping: CleanBacklogBookkeeping,
    /** 取一条资源文案（宿主是 AndroidViewModel，资源通过回调注入，便于单测）。 */
    private val strings: (Int, Array<out Any>) -> String,
    /** 把 [NasIsolationFeedback.FeedbackText] 落地成当前语言（要 Resources，宿主提供）。 */
    private val formatFeedback: (NasIsolationFeedback.FeedbackText) -> String,
    /** 写回执（界面消费后清空）。 */
    private val onOutcome: (NasActionOutcome) -> Unit,
    /** 宿主的 withClient（建连、异常转 Failed state、收尾关闭；取消原样放行）。 */
    private val runWithClient: suspend (suspend (NasClient) -> Unit) -> Unit,
    /** 宿主的 `coordinator(client, root).cleanBacklog(...)`：真正的 MOVE 计划与逐条进度。 */
    private val runClean: suspend (
        NasClient,
        NasPath,
        ProposedSync,
        Set<String>,
        suspend (Int, Int) -> Unit
    ) -> ExecutionReport,
    /** 缓存态点了隔离被拒时记下意图（宿主 convergence.queueAutoIsolate）。 */
    private val queueAutoIsolate: (Set<String>) -> Unit,
    /** 取走「续做跳过」说明，拼进本次回执后即清空（宿主 convergence.takeResumeSkippedNote）。 */
    private val takeResumeSkippedNote: () -> String?,
    /** 补扫一轮再续做（宿主的 `scanAndPlanInternal(prune = true)`）。 */
    private val rescan: () -> Unit
) {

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

    private fun ui(@StringRes id: Int, vararg args: Any): String = strings(id, args)

    private fun updateState(next: SyncUiState) = host.setState(next)

    private fun reject(message: String) {
        onOutcome(NasActionOutcome.Rejected(message))
    }

    /**
     * r524（⑦）：executor 的 onActionDone 断点回调 —— 只在本批进行中回填，
     * 否则别的执行路径（confirmAndExecute）兑现的 key 会串进这一次取消的清单。
     */
    fun recordCompleted(key: String) {
        if (cleanPhase) cleanCompletedKeys.add(key)
    }

    /** §4.8.3 第 ③ 步：清单已由界面勾选并二次确认后才会走到这里。闸门拦下时**必须说原因**。 */
    fun cleanBacklog(selectedNasIdentities: Set<String> = emptySet()) {
        // 已经在跑就不要再排一次队：搬家是不可逆的，连点两下不该搬两遍。
        if (host.state is SyncUiState.Scanning) {
            reject(ui(NasIsolationFeedback.SCANNING)); return
        }
        // task: p1-stale-banner —— 新的一轮开始，上一轮的「N 项失败 + 重试」必须作废：
        // 否则用户按「重试」重跑的是**上一轮**的勾选，还会以为这次取消造成了 N 项失败。
        // 放在前置校验之后：被拒的点击（正在扫描）不该抹掉刚弹出来的旧回执。
        lastCleanFailures = null
        val proposal = host.proposal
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
                queueAutoIsolate(selectedNasIdentities)
                updateState(host.failed(ui(NasIsolationFeedback.NO_PROPOSAL)))
                reject(ui(NasIsolationFeedback.NO_PROPOSAL_QUEUED))
                rescan()
                return
            }
            updateState(host.failed(ui(NasIsolationFeedback.NO_PROPOSAL)))
            reject(ui(NasIsolationFeedback.NO_PROPOSAL))
            return
        }
        val root = host.root ?: run { reject(ui(NasIsolationFeedback.NO_ROOT)); return }
        if (!proposal.backlog.canCleanUp) {
            reject(
                // task: feedback-blocked-i18n —— 文案进资源，这里只落地成当前语言。
                NasIsolationFeedback.blockedByScan(proposal.backlog.block, proposal.backlog)
                    ?.let { formatFeedback(it) }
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
        val stateBeforeClean = host.state
        updateState(SyncUiState.Scanning(SyncPhase.CLEANUP))
        // r524（⑦批量进度+取消）：批量隔离上千项耗时以分钟计——存 Job 供「取消」按钮，
        // 进度逐条上报（已处理/总数），已兑现身份的 key 由 executor 构造注入的
        // onActionDone 断点链回收（见 cleanCompletedKeys），取消后只摘已搬走的那部分。
        cleanCompletedKeys = mutableSetOf()
        cleanProgress = CleanProgress(0, processedKeys.size)
        cleanPhase = true
        cleanJob = scope.launch {
            var done = false
            runWithClient { client ->
                val report = try {
                    runClean(client, root, proposal, selectedNasIdentities) { d, t ->
                        cleanProgress = CleanProgress(d, t)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // 用户点了「取消」：已完成的动作已由断点链逐条兑现，剩余保持原位。
                    // r527（ocr 规则审查发现 #3）：协程已取消，suspend 调用必须包
                    // NonCancellable 才能真正执行（否则摘除静默失败 → 幽灵条目）。
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        onOutcome(
                            NasActionOutcome.Done(
                                message = ui(R.string.nasx_clean_cancelled_done, cleanCompletedKeys.size),
                                keys = cleanCompletedKeys.toSet()
                            )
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
                                    remaining = host.proposal?.backlog
                                        ?: proposal.backlog.hidingQuarantinedNas(moved),
                                    cancelMessage = ui(
                                        R.string.nasx_clean_cancelled_done,
                                        moved.size
                                    )
                                )
                            )
                        } else {
                            updateState(host.failed(ui(R.string.nasx_clean_cancelled_none)))
                        }
                    }
                    throw e
                }
                updateState(SyncUiState.BacklogCleaned(report))
                // r760（用户报障「上滑隔离后撤销失败」）：把这一轮真实搬走的去向落下来，
                // 回执上的「撤销」才能反向搬回。以前只有「单份直搬」那条路记，查看器走的批量路一个都没记。
                if (report.nasMoves.isNotEmpty()) {
                    bookkeeping.recordMoves(report.nasMoves.map {
                        LastNasQuarantine(originPath = it.originPath, quarantinePath = it.quarantinePath)
                    })
                    // r763：隔离成功后共享的隔离区清单缓存（图库四瓦片 / 牌堆）还停在旧的，
                    // 30 秒内进隔离区看到的还是上一份——直接作废，跟单份直搬路径同一口径。
                    QuarantineListCache.invalidate()
                }
                // r310（与 r304 applyIgnored 同源）：currentBacklog 首读 proposed?.backlog，
                // 以前只改 state ⇒ 隔离完清单纹丝不动，必须重扫才更新。
                // 只在 NAS 侧零失败时摘除；有失败就无法知道哪些真搬走了，宁可留着让用户重扫确认。
                if (report.nasFailures.isEmpty()) {
                    // r762：摘之前先留一份，撤销时把它并回清单。
                    bookkeeping.rememberForUndo(processedKeys)
                    // task: nas-step0 C 类（有意保留）：这里只摘 proposed。state 已是本轮
                    // BacklogCleaned（结果页），stickyBacklog 在收尾的 markSynced 里一并同步 ——
                    // 换成 updateBacklog 会把结果页顶回预览，语义就变了。
                    val current = host.proposal
                    if (current != null) {
                        host.setProposal(
                            current.copy(
                                backlog = current.backlog.hidingQuarantinedNas(processedKeys)
                            )
                        )
                    }
                    // r487：搬走的文件必须从目录快照摘掉 + 目录 mtime 置 0，否则下轮扫描
                    // 按 mtime 剪枝继续用旧文件列表 ⇒ 清单里永远留着「缩略图 404、隔离也 404」的幽灵条目。
                    // 同时删缓存行，避免重启 App 又把它们摆出来；NAS 上一个文件都不动。
                    val movedPaths = NasStaleEntries.pathsOf(proposal.backlog.nasOnly, processedKeys)
                    bookkeeping.invalidateSnapshots(movedPaths)
                    bookkeeping.removeNasOnlyFromCache(processedKeys)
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
                onOutcome(
                    NasActionOutcome.Done(
                        // task: feedback-blocked-i18n —— 同理，结论句按当前语言落地后再拼续做说明。
                        message = formatFeedback(
                            NasIsolationFeedback.result(
                                quarantined = report.identitiesQuarantinedOnNas,
                                movedPaths = report.nasPathsMoved,
                                failures = report.nasFailures.size
                            )
                        ) +
                            // r594：跳过说明只属于这一次续做，取走即清掉，别串到下一次隔离。
                            (takeResumeSkippedNote()?.let { " $it" } ?: ""),
                        keys = if (report.nasFailures.isEmpty()) processedKeys else emptySet()
                    )
                )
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
                    bookkeeping.addCleaned(count = report.identitiesQuarantinedOnNas, bytes = bytes)
                }.onFailure {
                    android.util.Log.w("LqLedger", "记账失败：${it.message}")
                }
                done = true
                host.markSynced()
            }
            cleanPhase = false
            cleanProgress = null
            cleanJob = null
            // withClient 会吞异常并把原因写进 state；这里补一条回执，别让界面空等。
            if (!done) {
                val reason = (host.state as? SyncUiState.Failed)?.message
                reject(
                    reason?.takeIf { it.isNotBlank() }?.let { ui(R.string.nasx_clean_failed_with_reason, it) }
                        ?: ui(NasIsolationFeedback.FAILED_GENERIC)
                )
            }
        }
    }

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
        bookkeeping.rememberForUndo(keys)
        // task: tri-write —— 取消路径走不到 cleanBacklog 收尾的 markSynced()（异常直接 rethrow），
        // 三份载体必须在这里一起摘：
        // - 只摘 proposed ⇒ 图库四瓦片（读 stickyBacklog）的计数停在取消前（r524/r527 同源的漏网）；
        // - 漏掉 proposed ⇒ 清单页（currentBacklog 首读它）还留着已搬走的条目。
        host.pruneCarriers(keys)
        val movedPaths = NasStaleEntries.pathsOf(proposal.backlog.nasOnly, keys)
        bookkeeping.invalidateSnapshots(movedPaths)
        bookkeeping.removeNasOnlyFromCache(keys)
    }
}
