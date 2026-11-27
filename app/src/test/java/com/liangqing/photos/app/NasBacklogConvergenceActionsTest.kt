package com.liangqing.photos.app

import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.SyncPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: step2 —— [NasBacklogConvergenceActions] 的直接构造单测。
 *
 * 抽类的意义同 step1 的 [NasDuplicateActions]：这一整块以前只能跟着 `AndroidViewModel`
 * 一起起（要 Context、要 Room、要 NAS 连接），现在只依赖构造参数里的回调，纯 JVM 就能构造。
 * 这里钉的是「搬出来以后语义一点没变」：忽略在四种 state 落点下的过滤口径、
 * 失效核对的前置判据、缓存态隔离意图的排队与续做。
 *
 * 不测真发请求的路径（PRUNE 的 Depth:1 列举）：那要一个真客户端，属于 NasStaleEntries
 * 自己的测试面，这里只钉「该不该发、发之前先说什么」。
 */
class NasBacklogConvergenceActionsTest {

    private class FakeIgnored(initial: Set<String> = emptySet()) : IgnoredIdentityStore {
        var saved: Set<String> = initial
        override fun load(): Set<String> = saved
        override fun save(keys: Set<String>) {
            saved = keys
        }
    }

    /** 内存版三载体：`land` 按宿主 updateBacklog 的口径落地，便于断言最终形态。 */
    private class FakeCarriers(
        override var current: BacklogReport? = null,
        override var proposal: ProposedSync? = null,
        override var uiState: SyncUiState = SyncUiState.Idle,
        stickyInit: BacklogReport? = null
    ) : BacklogCarriers {
        var landCalls = 0

        // 不能直接用 `override var sticky`：它生成的 JVM setter 会和接口的 setSticky 撞签名。
        private var stickyValue: BacklogReport? = stickyInit
        override val sticky: BacklogReport? get() = stickyValue

        override fun land(next: BacklogReport?, planned: SyncUiState.Planned?, proposal: ProposedSync?) {
            landCalls += 1
            if (next == null) {
                this.proposal = null
                stickyValue = null
                uiState = SyncUiState.Idle
                return
            }
            this.proposal = proposal ?: this.proposal?.copy(backlog = next)
            val target = planned ?: (uiState as? SyncUiState.Planned)?.copy(backlog = next)
            if (target != null) uiState = target
            stickyValue = next
        }

        override fun setState(next: SyncUiState) {
            uiState = next
        }

        override fun setSticky(next: BacklogReport?) {
            stickyValue = next
        }
    }

    private val outcomes = mutableListOf<NasActionOutcome>()
    private val cleaned = mutableListOf<Set<String>>()

    private fun strings(id: Int, args: Array<out Any>): String =
        if (args.isEmpty()) "res:$id" else "res:$id(" + args.joinToString(",") + ")"

    private fun newActions(
        carriers: FakeCarriers,
        ignored: FakeIgnored = FakeIgnored()
    ): NasBacklogConvergenceActions = NasBacklogConvergenceActions(
        scope = CoroutineScope(Dispatchers.Unconfined),
        strings = ::strings,
        carriers = carriers,
        policy = { SyncPolicy.default() },
        plannedFor = { proposal ->
            SyncUiState.Planned(
                preview = preview(),
                nasFiles = proposal.nasMediaFiles,
                phoneFiles = proposal.phoneEntries,
                backlog = proposal.backlog
            )
        },
        configuredRoot = { null },
        runWithClient = { _ -> },
        invalidateSnapshots = {},
        removeNasOnlyFromCache = {},
        onOutcome = { outcomes += it },
        onCleanBacklog = { cleaned += it },
        log = { _, _ -> },
        ignored = ignored
    )

    private fun preview() = SyncPreview(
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

    private fun item(name: String, size: Long = 10L) = NasOnlyItem(
        identity = Identities.of(name, size),
        paths = listOf("/photos/$name"),
        sizeBytes = size
    )

    private fun backlog(vararg items: NasOnlyItem) = BacklogReport(
        nasOnly = items.toList(),
        phoneOnlyCount = 0,
        phoneOnly = emptyList(),
        alignedCount = 0,
        phoneTotal = 0,
        nasTotal = 0,
        block = null
    )

    private fun planned(report: BacklogReport) = SyncUiState.Planned(
        preview = preview(),
        nasFiles = 0,
        phoneFiles = 0,
        backlog = report
    )

    @Test
    fun `ignore filters the planned backlog and persists the merged set`() {
        val a = item("a.jpg")
        val b = item("b.jpg")
        val report = backlog(a, b)
        val carriers = FakeCarriers(uiState = planned(report), stickyInit = report)
        val ignored = FakeIgnored()
        val actions = newActions(carriers, ignored)

        actions.ignoreIdentities(setOf(a.identity.key))

        assertEquals(setOf(a.identity.key), ignored.saved)
        assertEquals(1, actions.uiState.ignoredCount)
        assertEquals(listOf(b.identity.key), carriers.sticky!!.nasOnly.map { it.identity.key })
        assertTrue(carriers.uiState is SyncUiState.Planned)
    }

    @Test
    fun `clear brings every difference back`() {
        val a = item("a.jpg")
        val report = backlog(a)
        val carriers = FakeCarriers(uiState = planned(report), stickyInit = report)
        val ignored = FakeIgnored(setOf(a.identity.key))
        val actions = newActions(carriers, ignored)

        actions.clearIgnoredIdentities()

        assertEquals(emptySet<String>(), ignored.saved)
        assertEquals(0, actions.uiState.ignoredCount)
    }

    @Test
    fun `ignore on a failed state updates sticky without touching the result page`() {
        val a = item("a.jpg")
        val report = backlog(a)
        val failed = SyncUiState.Failed("boom", planned(report))
        val carriers = FakeCarriers(uiState = failed, stickyInit = report)
        val actions = newActions(carriers)

        actions.ignoreIdentities(setOf(a.identity.key))

        assertTrue(carriers.uiState is SyncUiState.Failed)
        assertEquals(
            "previous 里的清单也要跟着收敛（currentBacklog 优先读它）",
            0,
            (carriers.uiState as SyncUiState.Failed).previous!!.backlog.nasOnly.size
        )
        assertEquals(0, carriers.sticky!!.nasOnly.size)
    }

    @Test
    fun `ignore with no backlog at all only touches the sticky carrier`() {
        val carriers = FakeCarriers(uiState = SyncUiState.Idle)
        val actions = newActions(carriers)

        actions.ignoreIdentities(setOf("x.jpg@10"))

        assertEquals(SyncUiState.Idle, carriers.uiState)
        assertNull(carriers.sticky)
        assertEquals(1, actions.uiState.ignoredCount)
    }

    @Test
    fun `prune rejects when there is no backlog to verify`() {
        val actions = newActions(FakeCarriers(current = null))

        actions.pruneMissingNasEntries()

        assertEquals(1, outcomes.size)
        assertTrue(outcomes.single() is NasActionOutcome.Rejected)
    }

    @Test
    fun `prune rejects when the backlog has no nas-only entries`() {
        val actions = newActions(FakeCarriers(current = backlog()))

        actions.pruneMissingNasEntries(silent = true)

        assertEquals(1, outcomes.size)
        assertTrue(
            "自动核对的守卫也要给出原因",
            outcomes.single() is NasActionOutcome.Rejected
        )
    }

    @Test
    fun `auto prune after cache restore runs at most once per process`() {
        val actions = newActions(FakeCarriers(current = backlog()))

        actions.attemptAutoPruneOnce(hasCandidates = false)
        assertEquals("没有候选就不该试", 0, outcomes.size)

        actions.attemptAutoPruneOnce(hasCandidates = true)
        actions.attemptAutoPruneOnce(hasCandidates = true)

        assertEquals("进程级闸门只允许核对一次", 1, outcomes.size)
    }

    @Test
    fun `queued isolation resumes only the identities still in the backlog`() {
        val present = item("still-here.jpg")
        val gone = item("already-gone.jpg")
        val report = backlog(present)
        val carriers = FakeCarriers(uiState = planned(report), stickyInit = report)
        val actions = newActions(carriers)

        actions.queueAutoIsolate(setOf(present.identity.key, gone.identity.key))
        assertEquals(2, actions.uiState.autoIsolateQueued)

        actions.resumeAutoIsolateIfReady()

        assertEquals(0, actions.uiState.autoIsolateQueued)
        assertEquals(listOf(setOf(present.identity.key)), cleaned)
        assertTrue("跳过的项不写回执、只留在续做说明里", outcomes.isEmpty())
        assertEquals(
            "续做说明要能说清跳过了几项",
            "res:${com.tabula.v3.R.string.nasx_resume_skipped}(1)",
            actions.takeResumeSkippedNote()
        )
        assertNull("取走即清空", actions.takeResumeSkippedNote())
    }

    @Test
    fun `failed scan keeps the queued isolation intent for next time`() {
        val a = item("a.jpg")
        val carriers = FakeCarriers(uiState = SyncUiState.Failed("boom"))
        val actions = newActions(carriers)

        actions.queueAutoIsolate(setOf(a.identity.key))
        actions.resumeAutoIsolateIfReady()

        assertEquals("失败轮不清队列", 1, actions.uiState.autoIsolateQueued)
        assertTrue(cleaned.isEmpty())
    }
}
