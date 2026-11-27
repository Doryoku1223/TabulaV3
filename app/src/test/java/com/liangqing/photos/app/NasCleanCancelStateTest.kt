package com.liangqing.photos.app

import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.ExecutionReport
import com.liangqing.photos.sync.ConfirmationTier
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: state-residue —— 批量隔离「取消」后 state 卡在 `Scanning(CLEANUP)` 的回归。
 *
 * 用户能感知的后果（这条测试钉的就是它）：取消后 `state` 只要还是 `Scanning`，
 * 1) 再点「批量隔离」会被入口的 `if (state is Scanning) reject(SCANNING)` 拒掉；
 * 2) `awaitScanSettled()` 永远等不到「非扫描」，挂到超时。
 *
 * 为什么终态判断抽成 [cancelledCleanTerminalState] 这个纯函数：`cleanBacklog` 的取消分支
 * 是 private 函数里的一小段，`withClient` 直接 new `WebDavNasClient`、没有可注入的 client 缝
 * （同 `NasQuarantineCarrierSyncTest` 的说明：Robolectric 下真 VM 的 Room 打不开，
 * 收尾链走不完）。把「落哪个 state」抽成纯函数后，行为断言才真正跑得起来；
 * 结构断言只用来保证调用点没被删掉。
 */
class NasCleanCancelStateTest {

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

    /**
     * 结构护栏：调用点不能把修复悄悄删掉。
     *
     * （行为断言已经覆盖「落哪个 state」，这条只防「忘了调」：取消分支里必须 updateState 一次
     * 终态，并且取消前的载体要在切 Scanning 之前捕获。）
     */
    @Test
    fun `取消分支真的调了终态落点且取消前载体先被捕获`() {
        val vm = viewModelSource()
        val cleanBody = vm.substringAfter("fun cleanBacklog(")
            .substringBefore("// ==================== r524（⑦批量进度+取消） ====================")

        val catchBlock = cleanBody
            .substringAfter("catch (e: kotlinx.coroutines.CancellationException)")
            .substringBefore("throw e")
        assertTrue("取消分支要先把已搬走的部分摘掉", catchBlock.contains("applyPartialClean("))
        assertTrue(
            "取消分支必须 updateState(cancelledCleanTerminalState(...))，" +
                "否则 state 会卡在 Scanning(CLEANUP)",
            catchBlock.contains("updateState(") && catchBlock.contains("cancelledCleanTerminalState(")
        )

        val capturedAt = cleanBody.indexOf("val stateBeforeClean = state")
        val scanningAt = cleanBody.indexOf("updateState(SyncUiState.Scanning(SyncPhase.CLEANUP))")
        assertTrue("锚点失效：没找到 stateBeforeClean 的捕获", capturedAt >= 0)
        assertTrue("锚点失效：没找到切 CLEANUP 的那行", scanningAt >= 0)
        assertTrue(
            "取消前的载体必须在切 Scanning(CLEANUP) 之前捕获（反过来记到的永远是 Scanning）",
            capturedAt < scanningAt
        )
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
