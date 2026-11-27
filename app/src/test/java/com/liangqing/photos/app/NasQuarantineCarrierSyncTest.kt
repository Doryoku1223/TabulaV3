package com.liangqing.photos.app

import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.PlanCounts
import com.liangqing.photos.sync.ScanRun
import com.liangqing.photos.sync.SyncBaseline
import com.liangqing.photos.sync.SyncPlan
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: tri-write —— 「三写不同步」的回归（quarantineNasDirect 漏 proposed / applyPartialClean 漏 sticky）。
 *
 * 一份清单在 VM 里有三个载体，`currentBacklog` 依次读：proposed → 预览态 state → stickyBacklog。
 * 只写其中一两份的症状是**静默**的：清单页对了、图库四瓦片停在动作前（或反过来），
 * 重启 / 下一轮扫描又自愈 —— 用户看到的就是「时好时坏」，没有断言就一定会再漏。
 *
 * 行为断言怎么跑起来的：这两个写点都是 private suspend，收尾绑在「NAS 上真的 MOVE 成功」之后，
 * `withClient` 直接 new `WebDavNasClient`、没有可注入的 client 缝（曾用本机 WebDAV stub +
 * Robolectric 驱动真 VM：MOVE 走通了，但 VM 里 `cache.removeNasOnly()` 落的 Room 库在
 * Robolectric 下 SQLITE_CANTOPEN，收尾链走不完）。所以把「摘一批身份」收敛成纯函数
 * [NasCarrierTriple.withoutNasKeys]，**`currentBacklog` 也走同一个读法** —— 这里断言的就是
 * 界面真正读到的那份报告，用整份 `BacklogReport` 相等（不是「包含 / 不包含」）。
 * 写点是否真的调了收敛口、收敛口是否真的三份都写回，另用结构护栏钉住。
 */
class NasQuarantineCarrierSyncTest {

    // ===== 夹具：只造清单，不碰 Android / Room =====

    private fun item(name: String, size: Long): NasOnlyItem = NasOnlyItem(
        identity = Identities.of(name, size),
        paths = listOf("/photos/$name"),
        sizeBytes = size
    )

    private fun report(vararg items: NasOnlyItem): BacklogReport = BacklogReport(
        nasOnly = items.toList(),
        phoneOnlyCount = 0,
        phoneOnly = emptyList(),
        sizeMismatch = emptyList(),
        alignedCount = 0,
        phoneTotal = 0,
        nasTotal = items.size,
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

    /** 只用到 backlog 字段；其余构造参数取最小合法值。 */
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

    private fun planned(backlog: BacklogReport): SyncUiState.Planned =
        SyncUiState.Planned(
            preview = preview(),
            nasFiles = backlog.nasOnly.size,
            phoneFiles = 0,
            backlog = backlog
        )

    // ===== 行为：整份报告相等（不是弱断言）=====

    /**
     * Bug 1：`quarantineNasDirect` 以前只摘 state / stickyBacklog，不碰 proposed。
     * 直搬发生在批量隔离进行中（state = Scanning，没有 backlog 字段），三条读法里
     * proposed 是**第一条** —— 漏摘它，currentBacklog 就还是动作前那一份。
     */
    @Test
    fun `直搬隔离后 currentBacklog 精确等于预期——proposed 是首读，漏摘必现`() {
        val a = item("a.jpg", 100L)
        val b = item("b.jpg", 200L)
        val full = report(a, b)
        val expected = full.copy(nasOnly = listOf(b))
        val keys = setOf(a.identity.key)

        val before = NasCarrierTriple(
            proposal = proposal(full),
            state = SyncUiState.Scanning(SyncPhase.CLEANUP),
            sticky = full
        )
        assertEquals("前提：摘之前 currentBacklog 就是整份（否则这条测试检不出漏摘）", full, before.backlog)

        val pruned = before.withoutNasKeys(keys)

        assertEquals(
            "隔离完成后 currentBacklog 必须只剩 b —— 漏摘 proposed 会读到 a+b，就是那条点进去必然找不到的幽灵条目",
            expected,
            pruned.backlog
        )
        assertEquals("proposed 自己也要缩到真实剩量", expected, pruned.proposal?.backlog)
        assertEquals("图库四瓦片读的 stickyBacklog 同样要缩", expected, pruned.sticky)
    }

    /**
     * 缓存态（`restoreCachedBacklog` 造出来的 Planned，proposed == null）：
     * 前两份都读不到时靠 sticky，state 也要跟着缩（错误页 / 结果页兜底时会读回来）。
     */
    @Test
    fun `缓存态下预览态与粘性清单也精确等于预期`() {
        val a = item("a.jpg", 100L)
        val b = item("b.jpg", 200L)
        val full = report(a, b)
        val expected = full.copy(nasOnly = listOf(b))

        val pruned = NasCarrierTriple(
            proposal = null,
            state = planned(full),
            sticky = full
        ).withoutNasKeys(setOf(a.identity.key))

        assertEquals("缓存态 currentBacklog 落在预览态那份上", expected, pruned.backlog)
        assertEquals(
            "预览态的 backlog 也必须摘，不能只摘粘性那份",
            expected,
            (pruned.state as SyncUiState.Planned).backlog
        )
        assertEquals("粘性那份同步", expected, pruned.sticky)
    }

    /**
     * Bug 2：取消批量只摘了 proposed，`stickyBacklog` 没同步 ⇒ 图库四瓦片计数停在取消前。
     * 取消路径走不到 cleanBacklog 收尾的 markSynced()，所以这一步必须在 applyPartialClean 里做完。
     */
    @Test
    fun `取消批量后三份载体同为预期——瓦片计数不能停在取消前`() {
        val a = item("a.jpg", 100L)
        val b = item("b.jpg", 200L)
        val full = report(a, b)
        val expected = full.copy(nasOnly = listOf(b))
        val keys = setOf(a.identity.key)

        // 取消发生在 cleanBacklog 已经把 state 切成 Scanning(CLEANUP) 之后。
        val pruned = NasCarrierTriple(
            proposal = proposal(full),
            state = SyncUiState.Scanning(SyncPhase.CLEANUP),
            sticky = full
        ).withoutNasKeys(keys)

        assertEquals("清单页（proposed 首读）", expected, pruned.backlog)
        assertEquals(
            "图库四瓦片（stickyBacklog）：只摘 proposed 的话这里仍是 a+b —— 正是本次修掉的静默错",
            expected,
            pruned.sticky
        )
        assertNotEquals("前提：动作前的粘性清单不同，才说明上面那条断言有区分度", expected, full)
    }

    /** 三份载体一次摘：proposed / 预览态 / 粘性，逐份比对整份报告。 */
    @Test
    fun `三份载体一次摘——proposed 预览态 粘性同为预期`() {
        val a = item("a.jpg", 100L)
        val b = item("b.jpg", 200L)
        val full = report(a, b)
        val expected = full.copy(nasOnly = listOf(b))

        val pruned = NasCarrierTriple(proposal(full), planned(full), full)
            .withoutNasKeys(setOf(a.identity.key))

        assertEquals("proposed（首读）", expected, pruned.proposal?.backlog)
        assertEquals("预览态 state", expected, (pruned.state as SyncUiState.Planned).backlog)
        assertEquals("stickyBacklog（四瓦片）", expected, pruned.sticky)
        assertEquals("currentBacklog 与三份一致", expected, pruned.backlog)
    }

    // ===== 结构护栏：写点没被删、收敛口三份都写回 =====

    @Test
    fun `直搬成功分支走收敛口，且在留底之后`() {
        val vm = viewModelSource()
        val body = vm.substringAfter("private suspend fun quarantineNasDirect(")
            .substringBefore("suspend fun undoNasQuarantine(")
        val success = body.substringAfter("is com.liangqing.photos.nas.NasOutcome.Success ->")
        assertTrue("锚点失效：没找到直搬的成功分支", success.isNotBlank())

        assertTrue(
            "直搬成功后必须走 pruneNasCarriers(keys)（三份载体一次摘）",
            success.contains("pruneNasCarriers(keys)")
        )
        val rememberAt = success.indexOf("rememberForUndo(keys)")
        val pruneAt = success.indexOf("pruneNasCarriers(keys)")
        assertTrue(
            "必须先 rememberForUndo(keys) 再摘：撤销窗口要能取到这一条，反过来就「两边都没有」",
            rememberAt >= 0 && pruneAt > rememberAt
        )
    }

    @Test
    fun `取消批量走同一个收敛口`() {
        val vm = viewModelSource()
        val block = vm.substringAfter("private suspend fun applyPartialClean(")
            .substringBefore("private suspend fun quarantineNasDirect(")
        assertTrue("锚点失效：没找到 applyPartialClean 的摘除段", block.isNotBlank())
        assertTrue(
            "取消路径必须走 pruneNasCarriers(keys)：只摘 proposed 就会漏 stickyBacklog",
            block.contains("pruneNasCarriers(keys)")
        )
    }

    @Test
    fun `收敛口本体三份载体都写回——漏一份就红`() {
        val vm = viewModelSource()
        val body = vm.substringAfter("private fun pruneNasCarriers(keys: Set<String>)")
            .substringBefore("private suspend fun applyPartialClean(")
        assertTrue("锚点失效：没找到 pruneNasCarriers 本体", body.isNotBlank())

        assertTrue("proposed（currentBacklog 首读）", body.contains("proposed = pruned.proposal"))
        assertTrue("state（预览态 / 错误页上一份）", body.contains("updateState(pruned.state)"))
        assertTrue("stickyBacklog（图库四瓦片）", body.contains("stickyBacklog = pruned.sticky"))
        assertEquals(
            "三份必须来自同一次摘除（同一批 key），不能各用各的",
            1,
            Regex("withoutNasKeys\\(keys\\)").findAll(body).count()
        )
    }

    @Test
    fun `cancel path actually reaches partial clean before rethrowing`() {
        // 前提（Bug 2 的可达性）：批量隔离被取消时 cleanBacklog 在 catch 里调 applyPartialClean，
        // 然后把 CancellationException 原样抛出 —— 正因如此，收尾的 markSynced() 永远不会执行。
        val vm = viewModelSource()
        val catchBlock = vm.substringAfter("catch (e: kotlinx.coroutines.CancellationException)")
            .substringBefore("updateState(SyncUiState.BacklogCleaned(report))")
        assertTrue("取消分支要调 applyPartialClean", catchBlock.contains("applyPartialClean("))
        assertTrue("取消必须原样抛出，不能被吞掉", catchBlock.contains("throw e"))
        assertTrue("取消路径不能顺手调 markSynced（它只在成功收尾里）", !catchBlock.contains("markSynced()"))
    }

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun viewModelSource(): String {
        val f = File(sourceRoot(), "com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue("找不到 NasSyncViewModel.kt", f.isFile)
        return f.readText()
    }
}
