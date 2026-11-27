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

    private fun strings(id: Int, args: Array<out Any>): String =
        if (args.isEmpty()) "res:$id" else "res:$id(" + args.joinToString(",") + ")"

    private fun newActions(
        verdicts: FakeVerdicts = FakeVerdicts(),
        snapshots: () -> DirSnapshots = { emptyMap() },
        enabled: Boolean = true,
        configured: Boolean = true,
        root: NasPath? = NasPath.of("/photos")
    ): NasDuplicateActions = NasDuplicateActions(
        scope = CoroutineScope(Dispatchers.Unconfined),
        verdicts = verdicts,
        strings = ::strings,
        loadSnapshotDirs = { snapshots() },
        isEnabled = { enabled },
        isConfigured = { configured },
        photosRoot = { root },
        configuredQuarantineRoot = { null },
        runWithClient = { _ -> clientCalls += 1 },
        currentState = { SyncUiState.Idle },
        onStateChanged = {},
        invalidateSnapshots = {},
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
}
