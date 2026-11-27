package com.liangqing.photos.app

import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasCapabilities
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasItem
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.NasOnlyItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: step3 —— [NasQuarantineRecoveryActions] 的直接构造单测。
 *
 * 抽类的意义：这一整块（撤销栈 / 还原合并 / 快照失效 / 兜底重扫）以前只能跟着
 * `AndroidViewModel` + Room + 真 NAS 一起起；现在只依赖构造参数里的回调，纯 JVM 就能构造。
 *
 * 这里钉的是「搬出来以后语义一点没变」：
 * ① 撤销 = 反向 MOVE + 计数/账本回冲 + 把留底条目并回清单，成功后清空撤销窗口；
 * ② 部分失败保留窗口（用户还能去隔离区逐张放回），绝不能清；
 * ③ 还原优先按路径 stat 当场合并，合并成功就不发起整轮重扫；
 * ④ 扫描在跑时兜底重扫不叠加。
 */
class NasQuarantineRecoveryActionsTest {

    private class FakeStorage : RecoveryStorage {
        val saved = mutableListOf<BacklogReport>()
        val invalidated = mutableListOf<Pair<Set<String>, List<String>>>()

        override suspend fun saveBacklog(scopeKey: String, report: BacklogReport) {
            saved += report
        }

        override suspend fun invalidateSnapshotPaths(
            scopeKey: String,
            paths: Set<String>,
            roots: Collection<String>
        ) {
            invalidated += paths to roots.toList()
        }
    }

    /** 只回放预设结果的假客户端：move 按顺序取 [moveResults]，stat 用 [statItems]。 */
    private class FakeClient(
        private val moveResults: MutableList<NasOutcome> = mutableListOf(),
        private val statItems: Map<String, NasItem> = emptyMap()
    ) : NasClient {
        val moved = mutableListOf<Pair<String, String>>()

        override suspend fun listDirectory(path: NasPath): DirListing = DirListing.NotFound

        override suspend fun stat(path: NasPath): NasItem? = statItems[path.value]

        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome {
            moved += source.value to destination.value
            return if (moveResults.isEmpty()) NasOutcome.Success else moveResults.removeAt(0)
        }

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun createCollection(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun ensureCollection(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun capabilities(probePath: NasPath): NasCapabilities =
            NasCapabilities(supportsMove = true, supportsDelete = true, serverAgent = null)

        override fun close() = Unit
    }

    private fun report(nasOnly: List<NasOnlyItem>) = BacklogReport(
        nasOnly = nasOnly,
        phoneOnlyCount = 0,
        phoneOnly = emptyList(),
        sizeMismatch = emptyList(),
        alignedCount = 0,
        phoneTotal = 0,
        nasTotal = nasOnly.size,
        block = null
    )

    private fun item(name: String, size: Long, path: String) = NasOnlyItem(
        identity = Identities.of(name, size),
        paths = listOf(path),
        sizeBytes = size
    )

    private class Harness(
        val storage: FakeStorage = FakeStorage(),
        val client: FakeClient = FakeClient()
    ) {
        var current: BacklogReport? = null
        var scanning = false
        var enabled = true
        val landed = mutableListOf<BacklogReport>()
        val countDeltas = mutableListOf<Int>()
        val stats = mutableListOf<Int>()
        val rescans = mutableListOf<Unit>()
        val logs = mutableListOf<String>()

        val actions = NasQuarantineRecoveryActions(
            storage = storage,
            scopeKey = { "scope" },
            currentBacklog = { current },
            landBacklog = { landed += it },
            photosRoot = { NasPath.of("/photos") },
            quarantineRoot = { NasPath.of("/quarantine") },
            nasEnabled = { enabled },
            scanActive = { scanning },
            showingCachedBacklog = { false },
            rescan = { rescans += Unit },
            runWithClient = { block -> block(client) },
            onQuarantineCountDelta = { countDeltas += it },
            recordCleanupStats = { stats += it },
            log = { tag, message -> logs += "$tag:$message" }
        )
    }

    @Test
    fun `undo with no moves is a no-op`() = runBlocking {
        val h = Harness()

        assertFalse(h.actions.undoNasQuarantine())

        assertTrue("没有撤销窗口就不该动计数/账本", h.countDeltas.isEmpty() && h.stats.isEmpty())
        assertTrue("也没有文件要搬", h.client.moved.isEmpty())
        assertTrue(h.storage.saved.isEmpty())
    }

    @Test
    fun `undo moves the file back and splices the removed entry into the list`() = runBlocking {
        val h = Harness()
        val removed = item("a.jpg", 100L, "/photos/a.jpg")
        h.current = report(listOf(removed))
        // 隔离当时留底（此时清单里还有这一条）。
        h.actions.rememberForUndo(setOf(removed.identity.key))
        // 隔离成功后宿主摘掉了这一条：撤销要把它并回去。
        h.current = report(emptyList())
        h.actions.recordMoves(
            listOf(LastNasQuarantine("/photos/a.jpg", "/quarantine/2026-11/a.jpg"))
        )

        assertTrue(h.actions.undoNasQuarantine())

        assertEquals(
            "反向 MOVE：隔离区 → 原位",
            listOf("/quarantine/2026-11/a.jpg" to "/photos/a.jpg"),
            h.client.moved
        )
        assertEquals("计数回冲一笔", listOf(-1), h.countDeltas)
        assertEquals("整理账本回冲一笔", listOf(-1), h.stats)
        assertTrue("撤销成功后要清空窗口（只撤最近一次）", h.actions.lastMoves.isEmpty())
        assertTrue(
            "留底条目要并回清单",
            h.landed.last().nasOnly.any { it.identity.key == removed.identity.key }
        )
        assertEquals("并回后要回写缓存", 1, h.storage.saved.size)
        // stat 在假客户端里取不到料 ⇒ 走 r779 的退路：整轮重扫兜底（有且只有一轮）。
        assertEquals("路径合并取不到料时要退回兜底重扫", 1, h.rescans.size)
    }

    @Test
    fun `partially failed undo keeps the window for manual recovery`() = runBlocking {
        val h = Harness(
            client = FakeClient(
                moveResults = mutableListOf(
                    NasOutcome.Success,
                    NasOutcome.Failed(attempts = 1, lastError = "503")
                )
            )
        )
        h.current = report(emptyList())
        h.actions.recordMoves(
            listOf(
                LastNasQuarantine("/quarantine/2026-11/a.jpg", "/photos/a.jpg"),
                LastNasQuarantine("/quarantine/2026-11/b.jpg", "/photos/b.jpg")
            )
        )

        assertFalse(h.actions.undoNasQuarantine())

        assertEquals("失败也要保留窗口，用户还能去隔离区逐张放回", 2, h.actions.lastMoves.size)
        assertTrue("没全搬回去就不该并清单", h.landed.isEmpty())
        assertEquals("成功的那一张仍要回冲计数", listOf(-1), h.countDeltas)
        assertTrue(
            "失败原因要落日志（现场只能靠它定位）",
            h.logs.any { it.startsWith("LqQuarantine:undo ") }
        )
    }

    @Test
    fun `restore merges by path through stat and skips the rescan`() = runBlocking {
        val restored = item("a.jpg", 100L, "/photos/a.jpg")
        val h = Harness(
            client = FakeClient(
                statItems = mapOf(
                    "/photos/a.jpg" to NasItem(
                        path = NasPath.of("/photos/a.jpg"),
                        displayName = "a.jpg",
                        sizeBytes = 100L,
                        isCollection = false,
                        lastModified = null
                    )
                )
            )
        )
        h.current = report(emptyList())

        h.actions.restoreQuarantinedEntries(
            listOf(
                QuarantinedItem(
                    path = NasPath.of("/quarantine/2026-11/a.jpg"),
                    originalPath = NasPath.of("/photos/a.jpg"),
                    month = "2026-11",
                    displayName = "a.jpg",
                    sizeBytes = 100L
                )
            )
        )

        assertEquals("还原前先失效原目录快照", 1, h.storage.invalidated.size)
        assertTrue(
            "按磁盘 stat 的结果并回清单",
            h.landed.last().nasOnly.any { it.identity.key == restored.identity.key }
        )
        assertEquals("并回后要回写缓存", 1, h.storage.saved.size)
        assertTrue("路径合并当场生效就不该整轮重扫", h.rescans.isEmpty())
    }

    @Test
    fun `repair rescan does not stack on top of a running scan`() = runBlocking {
        val h = Harness()
        h.current = report(emptyList())
        h.scanning = true

        h.actions.repairBacklogFromDisk()
        assertTrue("扫描在跑时不许叠加第二轮", h.rescans.isEmpty())

        h.scanning = false
        h.actions.repairBacklogFromDisk()
        assertEquals(1, h.rescans.size)
    }
}
