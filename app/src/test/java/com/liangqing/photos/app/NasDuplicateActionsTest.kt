package com.liangqing.photos.app

import com.liangqing.photos.nas.DirSnapshot
import com.liangqing.photos.nas.DirSnapshots
import com.liangqing.photos.nas.NasItem
import com.liangqing.photos.nas.NasPath
import com.tabula.v3.R
import com.tabula.v3.data.repository.DupVerdictSignature
import com.tabula.v3.data.repository.NasContentCheck
import com.tabula.v3.data.repository.NasDuplicatePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: step1-dup —— [NasDuplicateActions] 的直接构造单测。
 *
 * 抽类的意义就在这里：这一整块以前只能跟着 `AndroidViewModel` 一起起（要 Context、要 Room、
 * 要 NAS 连接），现在它只依赖构造参数里的回调，纯 JVM 就能构造。这里钉的是「搬出来以后
 * 语义一点没变」：盘点、整组保留/撤销、隔离的前置判据与回执文案、校验的前置判据。
 *
 * 不测真发请求的路径（隔离的 MOVE、首尾抽样）：那要一个真客户端，属于 SyncExecutor /
 * NasContentProbe 自己的测试面，这里只钉「该不该发、发之前先说什么」。
 */
class NasDuplicateActionsTest {

    /** 内存版结论仓储，替代 SharedPreferences 版 [com.tabula.v3.data.repository.DupVerdictStore]。 */
    private class FakeVerdicts : DupVerdicts {
        val verdicts = mutableMapOf<String, NasContentCheck.Verdict>()
        val kept = mutableSetOf<String>()

        override fun load(): Map<String, NasContentCheck.Verdict> = verdicts.toMap()
        override fun put(signature: String, verdict: NasContentCheck.Verdict) {
            verdicts[signature] = verdict
        }

        override fun retainOnly(signatures: Set<String>) {
            verdicts.keys.retainAll(signatures)
        }

        override fun loadKeptGroups(): Set<String> = kept.toSet()
        override fun putKeptGroup(signature: String) {
            kept += signature
        }

        override fun clearKeptGroups() {
            kept.clear()
        }
    }

    private var clientCalls = 0

    /** task: dup-actions-fix —— 只实现隔离动作真正会碰的两条：建目录与 MOVE。 */
    private class RecordingClient : com.liangqing.photos.nas.NasClient {
        val movedFrom = mutableListOf<String>()

        override suspend fun listDirectory(path: NasPath) =
            com.liangqing.photos.nas.DirListing.NotFound

        override suspend fun move(source: NasPath, destination: NasPath) =
            com.liangqing.photos.nas.NasOutcome.Success.also { movedFrom += source.value }

        override suspend fun delete(path: NasPath) = com.liangqing.photos.nas.NasOutcome.Success

        override suspend fun createCollection(path: NasPath) =
            com.liangqing.photos.nas.NasOutcome.Success

        override suspend fun ensureCollection(path: NasPath) =
            com.liangqing.photos.nas.NasOutcome.Success

        override suspend fun capabilities(probePath: NasPath) =
            com.liangqing.photos.nas.NasCapabilities(true, true, null)

        override fun close() = Unit
    }

    private fun strings(id: Int, args: Array<out Any>): String =
        if (args.isEmpty()) "res:$id" else "res:$id(" + args.joinToString(",") + ")"

    private fun newActions(
        verdicts: FakeVerdicts = FakeVerdicts(),
        snapshots: () -> DirSnapshots = { emptyMap() },
        enabled: Boolean = true,
        configured: Boolean = true,
        root: NasPath? = NasPath.of("/photos"),
        // 外层必须是 suspend：主文件的 runWithClient 是 suspend 函数类型，
        // 少了它会「类型不匹配」，三处调用点全部报 "suspension functions can be called only within coroutine body"。
        runWithClient: suspend (suspend (com.liangqing.photos.nas.NasClient) -> Unit) -> Unit =
            { clientCalls += 1 },
        invalidateSnapshots: suspend (Set<String>) -> Unit = {}
    ): NasDuplicateActions = NasDuplicateActions(
        scope = CoroutineScope(Dispatchers.Unconfined),
        verdicts = verdicts,
        strings = ::strings,
        loadSnapshotDirs = { snapshots() },
        isEnabled = { enabled },
        isConfigured = { configured },
        photosRoot = { root },
        configuredQuarantineRoot = { null },
        runWithClient = runWithClient,
        currentState = { SyncUiState.Idle },
        onStateChanged = {},
        invalidateSnapshots = invalidateSnapshots,
        onQuarantineCountDelta = {},
        urlFor = { it },
        authHeader = { "" }
    )

    private fun group(sizeBytes: Long, vararg paths: String) = NasDuplicatePolicy.Group(
        members = paths.map {
            NasDuplicatePolicy.Entry(
                path = it,
                displayName = it.substringAfterLast('/'),
                sizeBytes = sizeBytes,
                modifiedAtMillis = null
            )
        },
        sizeBytes = sizeBytes
    )

    private fun snapshotsOf(vararg entries: NasDuplicatePolicy.Entry): DirSnapshots = mapOf(
        NasPath.of("/photos") to DirSnapshot(
            mtimeMillis = 0L,
            entries = entries.map {
                NasItem(
                    path = NasPath.of(it.path),
                    displayName = it.displayName,
                    sizeBytes = it.sizeBytes,
                    isCollection = false,
                    lastModified = null
                )
            }
        )
    )

    private fun entry(path: String, sizeBytes: Long) =
        NasDuplicatePolicy.Entry(path, path.substringAfterLast('/'), sizeBytes, null)

    @Test
    fun `load groups duplicates from the scan snapshot and stamps the load time`() {
        val big = 2L * 1024 * 1024
        val actions = newActions(
            snapshots = {
                snapshotsOf(
                    entry("/photos/a.jpg", big),
                    entry("/photos/b.jpg", big),
                    entry("/photos/c.jpg", big),
                    // 大小不同的单份：不该成组（分组键是字节数）。
                    entry("/photos/only.jpg", big + 1)
                )
            }
        )

        actions.loadNasDuplicates()

        assertEquals(1, actions.uiState.groups.size)
        assertEquals(listOf("/photos/a.jpg", "/photos/b.jpg", "/photos/c.jpg"),
            actions.uiState.groups.single().members.map { it.path })
        assertNotNull("盘点完必须记下时点（界面显示「上次扫描时点」）", actions.uiState.loadedAtMillis)
        assertFalse(actions.uiState.loading)
    }

    @Test
    fun `load runs at most once per process unless forced`() {
        val big = 2L * 1024 * 1024
        var source = arrayOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
        val actions = newActions(snapshots = { snapshotsOf(*source) })

        actions.loadNasDuplicates()
        assertEquals(2, actions.uiState.groups.single().members.size)

        // 磁盘上又多了一份：不 force 就不该重盘（图库瓦片与设置页都会调它）。
        source = arrayOf(
            entry("/photos/a.jpg", big), entry("/photos/b.jpg", big), entry("/photos/c.jpg", big)
        )
        actions.loadNasDuplicates()
        assertEquals("每进程只盘一次（不 force 不再读快照）", 2, actions.uiState.groups.single().members.size)

        actions.loadNasDuplicates(force = true)
        assertEquals(3, actions.uiState.groups.single().members.size)
    }

    @Test
    fun `keep removes the group from the list and persists the signature`() {
        val big = 2L * 1024 * 1024
        val verdicts = FakeVerdicts()
        val actions = newActions(verdicts = verdicts, snapshots = {
            snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
        })
        actions.loadNasDuplicates()
        val target = actions.uiState.groups.single()

        actions.keepDuplicateGroups(listOf(target))

        assertEquals(1, actions.uiState.keptCount)
        assertTrue(actions.uiState.groups.isEmpty())
        assertEquals(setOf(DupVerdictSignature.of(target)), verdicts.kept)
        assertEquals(
            "res:${R.string.nasx_dup_kept_groups}(1)",
            actions.uiState.actionMessage
        )
    }

    @Test
    fun `kept groups stay out of the next rescan and come back after undo`() {
        val big = 2L * 1024 * 1024
        val verdicts = FakeVerdicts()
        val actions = newActions(verdicts = verdicts, snapshots = {
            snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
        })
        actions.loadNasDuplicates()
        actions.keepDuplicateGroups(actions.uiState.groups.toList())

        actions.loadNasDuplicates(force = true)
        assertTrue("保留下来的组重启/重盘都不该回来", actions.uiState.groups.isEmpty())
        assertEquals(1, actions.uiState.keptCount)

        actions.clearKeptDuplicateGroups()
        assertEquals(0, actions.uiState.keptCount)
        assertTrue(verdicts.kept.isEmpty())
        assertEquals("撤销后必须重盘，组要回来", 1, actions.uiState.groups.size)
        assertEquals("res:${R.string.nasx_dup_undo_all}", actions.uiState.actionMessage)
    }

    @Test
    fun `expanding the report loads once when the list is still empty`() {
        val big = 2L * 1024 * 1024
        val actions = newActions(snapshots = {
            snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
        })

        assertFalse(actions.uiState.expanded)
        actions.toggleNasDupExpanded()

        assertTrue(actions.uiState.expanded)
        assertEquals(1, actions.uiState.groups.size)
    }

    @Test
    fun `quarantining a single member group only reports and never connects`() {
        val actions = newActions()
        val single = group(2L * 1024 * 1024, "/photos/a.jpg")

        actions.quarantineDuplicateGroup(single)

        assertEquals("res:${R.string.nasx_dup_single_member}", actions.uiState.actionMessage)
        assertEquals("一条副本不该发起任何 NAS 请求", 0, clientCalls)
    }

    @Test
    fun `quarantining empty paths is a no-op`() {
        val actions = newActions()
        actions.quarantineDuplicatePaths(listOf("  ", ""))

        assertNull(actions.uiState.actionMessage)
        assertEquals(0, clientCalls)
    }

    @Test
    fun `quarantine refuses before touching the client when not configured`() {
        val actions = newActions(configured = false)

        actions.quarantineDuplicatePaths(listOf("/photos/b.jpg"))

        assertEquals("res:${R.string.nasx_err_not_configured_isolate}", actions.uiState.actionMessage)
        assertEquals(0, clientCalls)
        assertNull("拒绝时不该留下进度条", actions.uiState.quarantineProgress)
    }

    @Test
    fun `quarantine refuses when the photos root is unknown`() {
        val actions = newActions(root = null)

        actions.quarantineDuplicateWholeGroup(group(2L * 1024 * 1024, "/photos/a.jpg", "/photos/b.jpg"))

        assertEquals("res:${R.string.nasx_err_root_missing}", actions.uiState.actionMessage)
        assertEquals(0, clientCalls)
    }

    @Test
    fun `whole-groups quarantine with nothing selected is a no-op`() {
        val actions = newActions()
        actions.quarantineDuplicateWholeGroups(emptyList())

        assertNull(actions.uiState.actionMessage)
        assertEquals(0, clientCalls)
    }

    @Test
    fun `verify refuses when not configured`() {
        val actions = newActions(configured = false)

        actions.verifyDuplicateGroups(listOf(group(2L * 1024 * 1024, "/a", "/b")))

        assertEquals(
            "res:${R.string.nasx_err_verify_not_configured}",
            actions.uiState.verify.note
        )
    }

    @Test
    fun `verify with nothing to check says so instead of running`() {
        val actions = newActions()

        actions.verifyDuplicateGroups()

        assertEquals("res:${R.string.nasx_verify_nothing}", actions.uiState.verify.note)
        assertFalse(actions.uiState.verify.running)
    }

    @Test
    fun `auto verify skips groups whose verdict is already persisted`() {
        val big = 2L * 1024 * 1024
        val known = group(big, "/photos/a.jpg", "/photos/b.jpg")
        val verdicts = FakeVerdicts().apply {
            verdicts[DupVerdictSignature.of(known)] = NasContentCheck.Verdict.SAME
        }
        val actions = newActions(verdicts = verdicts, snapshots = {
            snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
        })
        actions.loadNasDuplicates()

        assertEquals(
            "盘点时要把持久化结论按签名命中回来",
            NasContentCheck.Verdict.SAME,
            actions.uiState.groupVerdicts[big]
        )

        actions.autoVerifyUnchecked(actions.uiState.groups)

        assertFalse("已有结论的组不许重跑（省 2N 次 Range 请求）", actions.uiState.verify.running)
        assertNull(actions.uiState.verify.note)
    }

    @Test
    fun `stale verdicts are dropped on the next scan`() {
        val verdicts = FakeVerdicts().apply {
            verdicts["stale-signature"] = NasContentCheck.Verdict.SAME
        }
        val big = 2L * 1024 * 1024
        val actions = newActions(verdicts = verdicts, snapshots = {
            snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
        })

        actions.loadNasDuplicates()

        assertFalse("文件换了、组消失了，旧结论不许堆积", verdicts.verdicts.containsKey("stale-signature"))
    }

    // ===== task: dup-actions-fix =====

    /** 隔离的收尾里有一次 `withContext(IO)`，断言前必须等它落地（测试环境没有 coroutines-test）。 */
    private fun awaitUntil(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(5)
    }

    @Test
    fun `a failed scan is retried instead of being recorded as already loaded`() {
        val big = 2L * 1024 * 1024
        var fail = true
        val actions = newActions(snapshots = {
            if (fail) {
                error("snapshot read failed")
            } else {
                snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big))
            }
        })

        actions.loadNasDuplicates()

        assertTrue("读快照抛异常：清单应为空", actions.uiState.groups.isEmpty())
        assertNull(
            "没有清单就不许留时间戳（否则界面是「盘点于 X + 空清单」）",
            actions.uiState.loadedAtMillis
        )
        assertFalse(actions.uiState.loading)

        fail = false
        // 不 force —— 失败过就必须还能自动重试；以前 loadedOnce 在 launch 之前置 true，
        // 这一句会直接返回，本进程再也不自动盘点。
        actions.loadNasDuplicates()

        assertEquals("失败不该把「本进程已盘过」钉死", 1, actions.uiState.groups.size)
        assertNotNull(actions.uiState.loadedAtMillis)
    }

    @Test
    fun `a second quarantine arriving while the first one is finishing is rejected`() {
        val big = 2L * 1024 * 1024
        val client = RecordingClient()
        var actions: NasDuplicateActions? = null
        var nestedClientCalls = -1
        val interleaved = java.util.concurrent.atomic.AtomicBoolean(false)
        val a = newActions(
            snapshots = { snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big)) },
            runWithClient = { block ->
                clientCalls += 1
                block(client)
            },
            invalidateSnapshots = {
                // 收尾窗口：搬运已结束、快照已作废，但重盘与回执还没写。
                // 这里模拟用户/另一入口在这个窗口里又点了一次隔离。
                if (interleaved.compareAndSet(false, true)) {
                    actions!!.quarantineDuplicatePaths(listOf("/photos/b.jpg"))
                    nestedClientCalls = clientCalls
                }
            }
        )
        actions = a
        a.loadNasDuplicates()
        a.quarantineDuplicatePaths(listOf("/photos/b.jpg"))

        awaitUntil { nestedClientCalls >= 0 }

        assertEquals(
            "收尾期间第二次进来必须被挡住，否则两条动作的回执与重盘互相覆盖",
            1,
            nestedClientCalls
        )
    }

    /**
     * task: dup-actions-fix —— **现状定性用例，不是期望行为**。
     *
     * 组卡把保留集取消到空时（`NasDuplicateKeepPlan.victimsOf` 返回整组），UI 会把整组路径交给
     * `quarantineDuplicatePaths`，于是每一份都进隔离区。想在本层按清单自检摘掉一份很便宜
     * （读 `uiState.groups` 零 IO），但那会把「整组都不要」静默变成「留一份」、与界面文案冲突，
     * 所以本轮**不加**校验。收口应该在调用方：保留集为空 → 走整组入口（带二次确认）。
     * 这条用例存在，是为了让以后有人在本层加校验时先看到这个取舍。
     */
    @Test
    fun `quarantine by paths currently moves every copy when handed a whole group`() {
        val big = 2L * 1024 * 1024
        val client = RecordingClient()
        val actions = newActions(
            snapshots = { snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big)) },
            runWithClient = { block ->
                clientCalls += 1
                block(client)
            }
        )
        actions.loadNasDuplicates()

        actions.quarantineDuplicatePaths(listOf("/photos/a.jpg", "/photos/b.jpg"))

        awaitUntil { actions.uiState.actionMessage != null }
        assertEquals(listOf("/photos/a.jpg", "/photos/b.jpg"), client.movedFrom)
    }

    @Test
    fun `quarantine by paths moves a normal single victim`() {
        val big = 2L * 1024 * 1024
        val client = RecordingClient()
        val actions = newActions(
            snapshots = { snapshotsOf(entry("/photos/a.jpg", big), entry("/photos/b.jpg", big)) },
            runWithClient = { block ->
                clientCalls += 1
                block(client)
            }
        )
        actions.loadNasDuplicates()

        actions.quarantineDuplicatePaths(listOf("/photos/b.jpg"))

        awaitUntil { actions.uiState.actionMessage != null }
        assertEquals(listOf("/photos/b.jpg"), client.movedFrom)
    }
}
