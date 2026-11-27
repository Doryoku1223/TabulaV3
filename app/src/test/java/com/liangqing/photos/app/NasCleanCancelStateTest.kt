package com.liangqing.photos.app

import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasCapabilities
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.ExecutionReport
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.PlanCounts
import com.liangqing.photos.sync.ScanRun
import com.liangqing.photos.sync.SyncBaseline
import com.liangqing.photos.sync.SyncPlan
import com.tabula.v3.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * task: state-residue / clean-backlog —— 批量隔离「取消」的终态与收尾。
 *
 * 用户能感知的后果（这些测试钉的就是它）：取消后 `state` 只要还是 `Scanning`，
 * 1) 再点「批量隔离」会被入口的 `if (state is Scanning) reject(SCANNING)` 拒掉；
 * 2) `awaitScanSettled()` 永远等不到「非扫描」，挂到超时。
 *
 * 两层：
 * ① 纯函数层（[cancelledCleanTerminalState]）—— 每一种「取消前载体」都要落出非 Scanning；
 * ② 行为层 —— 直接把 [NasCleanBacklogActions] 构造起来、让它跑真实的取消分支。
 *
 * 为什么现在能行为化：`cleanBacklog` 以前绑在 `AndroidViewModel` 上，`withClient` 直接
 * new `WebDavNasClient`、没有可注入的 client 缝（Robolectric 下真 VM 的 Room 也打不开，
 * 收尾链走不完）。搬成 [NasCleanBacklogActions] 之后宿主状态走 [CleanBacklogHost]、
 * 记账走 [CleanBacklogBookkeeping]，取消路径（`NonCancellable` + `applyPartialClean` +
 * 终态落点）整条都能在纯 JVM 里跑完 —— 所以这里**不再用「读源码断字符串」**
 * （`funBodyOf` 那种护栏只能防「某行被删」，防不住「顺序写反」「漏调收尾」，
 * 而它曾经反过来卡住了这次合理重构）。
 */
class NasCleanCancelStateTest {

    // ===== 夹具：只造清单与状态，不碰 Android / Room / 网络 =====

    private fun item(name: String, size: Long): NasOnlyItem = NasOnlyItem(
        identity = Identities.of(name, size),
        paths = listOf("/photos/$name"),
        sizeBytes = size
    )

    private fun backlogOf(vararg items: NasOnlyItem): BacklogReport = BacklogReport(
        nasOnly = items.toList(),
        phoneOnlyCount = 0,
        phoneOnly = emptyList(),
        sizeMismatch = emptyList(),
        alignedCount = 0,
        phoneTotal = 0,
        nasTotal = items.size,
        block = null
    )

    private fun backlog(nasTotal: Int): BacklogReport = BacklogReport(
        nasOnly = emptyList(),
        phoneOnlyCount = 0,
        phoneOnly = emptyList(),
        sizeMismatch = emptyList(),
        alignedCount = 0,
        phoneTotal = 0,
        nasTotal = nasTotal,
        block = null
    )

    private fun preview(): SyncPreview = SyncPreview(
        phoneEntriesToTrash = 0,
        nasItemsToQuarantine = 0,
        nasPathsToMove = 0,
        heldForBulkGate = 0,
        unresolved = 0,
        videos = 0,
        movedOnly = 0,
        newlyIndexed = 0,
        tier = ConfirmationTier.NONE,
        abort = null,
        scanProblems = emptyList()
    )

    private fun executionReport(): ExecutionReport = ExecutionReport(
        identitiesQuarantinedOnNas = 0,
        nasPathsMoved = 0,
        nasFailures = emptyList(),
        phoneEntriesTrashed = 0,
        phoneAwaitingConsent = 0,
        phoneFailures = emptyList(),
        heldForBulkGate = 0,
        baselineCommitted = false
    )

    /** 只用到 backlog 字段；其余构造参数取最小合法值（同 NasQuarantineCarrierSyncTest）。 */
    private fun proposal(backlog: BacklogReport): ProposedSync = ProposedSync(
        scanId = 1L,
        baseline = SyncBaseline.EMPTY,
        observed = ObservedState(
            scanRun = ScanRun(id = 1L, complete = true),
            nasPathsByIdentity = emptyMap(),
            phoneByIdentity = emptyMap()
        ),
        plan = SyncPlan(
            actions = emptyList(),
            counts = PlanCounts(0, 0, 0, 0, 0, 0, 0, 0),
            tier = ConfirmationTier.NONE,
            abort = null
        ),
        backlog = backlog,
        nasMediaFiles = 0,
        phoneEntries = 0,
        scanProblems = emptyList()
    )

    private fun strings(id: Int, args: Array<out Any>): String =
        if (args.isEmpty()) "res:$id" else "res:$id(" + args.joinToString(",") + ")"

    /** 内存版宿主：`pruneCarriers` 与 VM 走同一个纯函数核，摘除口径不会两边分叉。 */
    private class FakeHost(
        initialState: SyncUiState,
        initialProposal: ProposedSync?,
        override val root: NasPath? = NasPath.of("/photos")
    ) : CleanBacklogHost {
        var sticky: BacklogReport? = null
        var markSyncedCalls = 0

        // 必须用「私有后备字段 + 只读 getter」，不能写成 `override var state`：
        // `var` 会自动生成 JVM 方法 `setState(SyncUiState)`，与下面显式的 `fun setState` 签名冲突
        // （Platform declaration clash）。接口里 state 本来就是 val + 独立 setState 方法。
        private var stateValue: SyncUiState = initialState
        private var proposalValue: ProposedSync? = initialProposal

        override val state: SyncUiState get() = stateValue
        override val proposal: ProposedSync? get() = proposalValue

        override fun setState(next: SyncUiState) {
            stateValue = next
        }

        override fun setProposal(next: ProposedSync?) {
            proposalValue = next
        }

        override fun pruneCarriers(keys: Set<String>) {
            val pruned = NasCarrierTriple(proposal, state, sticky).withoutNasKeys(keys)
            proposalValue = pruned.proposal
            stateValue = pruned.state
            sticky = pruned.sticky
        }

        /** 宿主的 `failedState`：错误页仍保住上一份预览（测试里 lastPlanned 就取当前预览页）。 */
        override fun failed(message: String): SyncUiState =
            SyncUiState.Failed(message, state as? SyncUiState.Planned)

        override fun markSynced() {
            markSyncedCalls += 1
        }
    }

    private class FakeBookkeeping : CleanBacklogBookkeeping {
        val undoSets = mutableListOf<Set<String>>()
        val moves = mutableListOf<List<LastNasQuarantine>>()
        val invalidated = mutableListOf<Set<String>>()
        val cacheRemoved = mutableListOf<Set<String>>()
        val cleaned = mutableListOf<Pair<Int, Long>>()

        override fun rememberForUndo(keys: Set<String>) {
            undoSets += keys
        }

        override fun recordMoves(moves: List<LastNasQuarantine>) {
            this.moves += moves
        }

        override suspend fun invalidateSnapshots(paths: Set<String>) {
            invalidated += paths
        }

        override suspend fun removeNasOnlyFromCache(keys: Set<String>) {
            cacheRemoved += keys
        }

        override fun addCleaned(count: Int, bytes: Long) {
            cleaned += count to bytes
        }
    }

    /** 取消路径一个请求都不该发：真发出去就说明收尾链写错了。 */
    private object NeverClient : NasClient {
        override suspend fun listDirectory(path: NasPath): DirListing = error("取消路径不该列目录")

        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome =
            error("取消路径不该 MOVE")

        override suspend fun delete(path: NasPath): NasOutcome = error("取消路径不该 DELETE")

        override suspend fun createCollection(path: NasPath): NasOutcome = error("取消路径不该建目录")

        override suspend fun ensureCollection(path: NasPath): NasOutcome = error("取消路径不该建目录")

        override suspend fun capabilities(probePath: NasPath): NasCapabilities =
            error("取消路径不该探测能力")

        override fun close() = Unit
    }

    private class Scenario(
        val host: FakeHost,
        val bookkeeping: FakeBookkeeping,
        val outcomes: List<NasActionOutcome>
    )

    /**
     * 跑一遍真实的「批量隔离 → 断点回调兑现 [completed] → 用户点取消 → 收尾跑完」。
     *
     * 兑现走 [NasCleanBacklogActions.recordCompleted] —— 生产里这条是 executor 的
     * `onActionDone` 断点回调（宿主 coordinator 直接转给它），所以这里不是"模拟内部实现"，
     * 而是走与真机同一条回填路径。
     */
    private fun cancelMidway(
        stateBefore: SyncUiState,
        report: BacklogReport,
        selected: Set<String>,
        completed: Set<String> = emptySet()
    ): Scenario {
        val host = FakeHost(stateBefore, proposal(report))
        val bookkeeping = FakeBookkeeping()
        val outcomes = mutableListOf<NasActionOutcome>()
        val started = CompletableDeferred<Unit>()
        var actions: NasCleanBacklogActions? = null

        runBlocking {
            val parent = Job()
            actions = NasCleanBacklogActions(
                scope = CoroutineScope(Dispatchers.Default + parent),
                host = host,
                bookkeeping = bookkeeping,
                strings = ::strings,
                formatFeedback = { text -> "fb:${text.resId}" },
                onOutcome = { outcomes += it },
                runWithClient = { block -> block(NeverClient) },
                runClean = { _, _, _, _, _ ->
                    // 断点链逐条兑现后卡在 MOVE 上，等「取消」把它打断。
                    completed.forEach { actions!!.recordCompleted(it) }
                    started.complete(Unit)
                    awaitCancellation()
                },
                queueAutoIsolate = {},
                takeResumeSkippedNote = { null },
                rescan = {}
            )
            actions!!.cleanBacklog(selected)
            started.await()
            val job = parent.children.single()
            actions!!.cancelClean()
            job.join()
        }
        return Scenario(host, bookkeeping, outcomes)
    }

    // ===== 行为断言：真的跑取消分支 =====

    /**
     * 已兑现 1 项、剩余仍留在清单里 —— 这是取消最常见的形态。
     *
     * 一条测试同时钉住四件事，任何一件漏了都会红：
     * ① 终态：必须是取消前那一页（Planned），不能停在 Scanning（漏了 `cancelledCleanTerminalState`）；
     * ② 载体：`stateBeforeClean` 必须在切 Scanning **之前**捕获，否则落点是 Failed 而不是预览页；
     * ③ 清单：已搬走的那一项必须从三份载体里摘掉（漏了 `applyPartialClean` / `pruneCarriers`）；
     * ④ 本地认账：撤销留底、目录快照失效、积压缓存摘除，三件都要做（否则幽灵条目 / 撤不回来）。
     */
    @Test
    fun `取消后落回取消前的预览页，且清单只摘已搬走的那一项`() {
        val a = item("a.jpg", 100L)
        val b = item("b.jpg", 200L)
        val c = item("c.jpg", 300L)
        val full = backlogOf(a, b, c)
        val before = SyncUiState.Planned(preview(), nasFiles = 10, phoneFiles = 20, backlog = full)

        val scenario = cancelMidway(
            stateBefore = before,
            report = full,
            selected = setOf(a.identity.key),
            completed = setOf(a.identity.key)
        )

        val settled = scenario.host.state as? SyncUiState.Planned
            ?: throw AssertionError(
                "取消后应落回取消前的预览页，实际=${scenario.host.state}。" +
                    "停在 Scanning = 漏了终态落点；落到错误页 = 取消前载体捕获反了"
            )
        assertEquals("清单要换成取消后的真实剩量", full.copy(nasOnly = listOf(b, c)), settled.backlog)
        assertEquals("NAS 文件数不能被顺手改掉", 10, settled.nasFiles)
        assertEquals("手机文件数不能被顺手改掉", 20, settled.phoneFiles)

        assertEquals("摘之前要先给撤销留底", listOf(setOf(a.identity.key)), scenario.bookkeeping.undoSets)
        assertEquals(
            "已搬走的路径要从目录快照摘掉（否则下轮扫描按旧 mtime 剪枝）",
            listOf(setOf("/photos/a.jpg")),
            scenario.bookkeeping.invalidated
        )
        assertEquals(
            "已搬走的身份要从积压缓存摘掉（否则重启又摆出来）",
            listOf(setOf(a.identity.key)),
            scenario.bookkeeping.cacheRemoved
        )

        assertEquals("取消也要给一条回执", 1, scenario.outcomes.size)
        assertEquals("已兑现的 key 要带回界面", setOf(a.identity.key), scenario.outcomes.single().keys)
        assertEquals(0, scenario.host.markSyncedCalls)
    }

    /**
     * 一件都没搬走就取消：清单一条都不能摘（否则文件还在 NAS 上、清单里却没了）。
     */
    @Test
    fun `一件都没搬走就取消时清单原样保留并落到带取消回执的错误页`() {
        val a = item("a.jpg", 100L)
        val full = backlogOf(a)
        val before = SyncUiState.Planned(preview(), nasFiles = 1, phoneFiles = 0, backlog = full)

        val scenario = cancelMidway(
            stateBefore = before,
            report = full,
            selected = setOf(a.identity.key),
            completed = emptySet()
        )

        assertEquals(
            "没有可恢复的载体时给一条明确的取消回执",
            "res:${R.string.nasx_clean_cancelled_none}",
            (scenario.host.state as? SyncUiState.Failed)?.message
        )
        assertEquals("一项都没搬走，清单不许动", full, scenario.host.proposal?.backlog)
        assertEquals("一项都没搬走，不用留底", emptyList<Set<String>>(), scenario.bookkeeping.undoSets)
        assertEquals("一项都没搬走，不摘缓存", emptyList<Set<String>>(), scenario.bookkeeping.cacheRemoved)
        assertEquals("回执里的 key 必须为空（界面据此不摘列表）", emptySet<String>(), scenario.outcomes.single().keys)
    }

    // ===== 纯函数断言：终态落点（覆盖每一种取消前载体）=====

    /** 取消前可能停在的**每一种**载体都要落出非 Scanning —— 这是本 bug 的核心行为。 */
    @Test
    fun `取消后 state 在每一种取消前载体上都不再是 Scanning`() {
        val remaining = backlog(nasTotal = 7)
        val before = listOf(
            SyncUiState.Planned(preview(), 10, 20, backlog(nasTotal = 9)),
            SyncUiState.Executed(executionReport(), preview()),
            SyncUiState.BacklogCleaned(executionReport()),
            SyncUiState.RebaseReported(executionReport()),
            SyncUiState.Failed("上一轮的错误原因", SyncUiState.Planned(preview(), 1, 2, backlog(nasTotal = 3))),
            SyncUiState.Idle,
            SyncUiState.MissingConfiguration,
            // 连「本来就是 Scanning」这种边界也不许原地不动
            SyncUiState.Scanning(SyncPhase.CLEANUP)
        )
        before.forEach { previous ->
            val settled = cancelledCleanTerminalState(previous, remaining, "已取消：本次已隔离 3 项")
            assertFalse(
                "$previous 取消后仍落在 Scanning —— 再点隔离会被「正在扫描」拒掉",
                settled is SyncUiState.Scanning
            )
        }
    }

    /** Planned 是清理入口最常见的来源：留在预览页（能立刻重试），且清单换成真实剩量。 */
    @Test
    fun `Planned 取消后仍是预览页且清单缩到真实剩量`() {
        val planned = SyncUiState.Planned(preview(), 10, 20, backlog(nasTotal = 9))
        val settled = cancelledCleanTerminalState(planned, backlog(nasTotal = 7), "已取消")

        val asPlanned = settled as? SyncUiState.Planned
            ?: throw AssertionError("Planned 取消后应留在预览页，实际=$settled")
        assertEquals("清单要换成取消后的真实剩量", 7, asPlanned.backlog.nasTotal)
        assertEquals("NAS 文件数不能被顺手改掉", 10, asPlanned.nasFiles)
        assertEquals("手机文件数不能被顺手改掉", 20, asPlanned.phoneFiles)
    }

    /** Executed 没有 backlog 字段：原样保留（抹成 Idle 会把结果页整块吞掉）。 */
    @Test
    fun `Executed 取消后原样保留结果页而不是抹成 Idle`() {
        val report = executionReport()
        val executed = SyncUiState.Executed(report, preview())
        val settled = cancelledCleanTerminalState(executed, backlog(nasTotal = 7), "已取消")

        val asExecuted = settled as? SyncUiState.Executed
            ?: throw AssertionError("Executed 取消后应保留结果页，实际=$settled")
        assertSame("执行结果必须原样带回", report, asExecuted.report)
    }

    /** Failed：用户还要看原来那条原因，只把「上一份预览」换成真实剩量。 */
    @Test
    fun `Failed 取消后保留原因并刷新上一份预览`() {
        val failed = SyncUiState.Failed(
            "磁盘满了",
            SyncUiState.Planned(preview(), 4, 5, backlog(nasTotal = 3))
        )
        val settled = cancelledCleanTerminalState(failed, backlog(nasTotal = 7), "已取消")

        val asFailed = settled as? SyncUiState.Failed
            ?: throw AssertionError("Failed 取消后应仍是错误页，实际=$settled")
        assertEquals("磁盘满了", asFailed.message)
        assertEquals("上一份预览的清单要换成真实剩量", 7, asFailed.previous?.backlog?.nasTotal)
    }

    /** Idle / MissingConfiguration / Scanning 没有可恢复的载体：给一条明确的取消回执。 */
    @Test
    fun `没有可恢复载体时落到带取消回执的错误页`() {
        listOf(SyncUiState.Idle, SyncUiState.MissingConfiguration, SyncUiState.Scanning(SyncPhase.EXECUTE))
            .forEach { previous ->
                val settled = cancelledCleanTerminalState(previous, backlog(nasTotal = 7), "已取消：本次已隔离 3 项")
                assertEquals(
                    "$previous 应落到带取消回执的错误页",
                    "已取消：本次已隔离 3 项",
                    (settled as? SyncUiState.Failed)?.message
                )
            }
    }
}
