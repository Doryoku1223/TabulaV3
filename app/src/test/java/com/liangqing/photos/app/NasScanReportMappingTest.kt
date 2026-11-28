package com.liangqing.photos.app

import com.liangqing.photos.nas.NasScanReport
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.BacklogBlock
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.PlanCounts
import com.liangqing.photos.sync.ScanRun
import com.liangqing.photos.sync.SyncBaseline
import com.liangqing.photos.sync.SyncPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * task: p1-7-scan-report —— [NasScanReportMapping] 的纯函数单测。
 *
 * 这段以前绑在 `NasSyncViewModel.recordScanReport()` 里，只能靠「读源码字符串」的护栏看着，
 * 而它最容易错的两处恰好都是用户能感知的：
 *
 * ① **失败轮一个数字都不采信** —— `proposed` 还是上一轮的，照抄就把旧清单记成这一轮的结论；
 * ② **成功轮每个数字都取自本轮** —— 漏抄一个（`dirsVisited` / `sizeMismatch` / 目录名单）
 *    历史里就永久少一列，且没有任何测试会红。
 */
class NasScanReportMappingTest {

    private val scopeKey = "http://192.168.6.110:5005|sata11|相册备份"
    private val atMillis = 1_793_860_000_000L

    private fun backlog(
        nasTotal: Int = 232,
        phoneTotal: Int = 2563,
        alignedCount: Int = 2000,
        nasOnlyCount: Int = 3,
        phoneOnlyCount: Int = 5,
        sizeMismatchCount: Int = 2,
        block: BacklogBlock? = null
    ) = BacklogReport(
        nasOnly = List(nasOnlyCount) { index ->
            NasOnlyItem(
                identity = com.liangqing.photos.sync.Identities.of("IMG_$index.jpg", 5_000_000L),
                paths = listOf("/sata11/相册备份/IMG_$index.jpg"),
                sizeBytes = 5_000_000L
            )
        },
        phoneOnlyCount = phoneOnlyCount,
        phoneOnly = emptyList(),
        sizeMismatch = List(sizeMismatchCount) {
            com.liangqing.photos.sync.SizeMismatchItem(
                displayName = "M$it.jpg",
                nasIdentity = com.liangqing.photos.sync.Identities.of("M$it.jpg", 100L),
                nasPaths = listOf("/n/$it.jpg"),
                nasSizeBytes = 100L,
                phoneIdentity = com.liangqing.photos.sync.Identities.of("M$it.jpg", 200L),
                phoneUris = listOf("content://p/$it.jpg"),
                phoneSizeBytes = 200L,
                phoneRelativePaths = listOf("Camera/M$it.jpg"),
                isVideo = false
            )
        },
        alignedCount = alignedCount,
        phoneTotal = phoneTotal,
        nasTotal = nasTotal,
        block = block
    )

    private fun proposal(
        backlog: BacklogReport = backlog(),
        abort: AbortReason? = null,
        problems: List<String> = emptyList(),
        visited: Int = 0,
        pruned: Int = 0,
        prunedDirectories: List<String> = emptyList()
    ) = ProposedSync(
        scanId = 7L,
        baseline = SyncBaseline.EMPTY,
        observed = ObservedState(
            scanRun = ScanRun(id = 7L, complete = true),
            nasPathsByIdentity = emptyMap(),
            phoneByIdentity = emptyMap()
        ),
        plan = SyncPlan(
            actions = emptyList(),
            counts = PlanCounts.ZERO,
            tier = ConfirmationTier.NONE,
            abort = abort
        ),
        backlog = backlog,
        nasMediaFiles = 0,
        phoneEntries = 0,
        scanProblems = problems,
        nasDirectoriesVisited = visited,
        nasDirectoriesPruned = pruned,
        prunedDirectories = prunedDirectories
    )

    private fun row(
        state: SyncUiState = SyncUiState.Idle,
        proposed: ProposedSync? = null,
        quarantineCount: Int = 0
    ) = NasScanReportMapping.row(
        state = state,
        proposed = proposed,
        quarantineCount = quarantineCount,
        scopeKey = scopeKey,
        atMillis = atMillis
    )

    // ===== ① 失败轮：只留原因 =====

    /**
     * 失败轮的 `proposed` 还是上一轮的 ⇒ 所有数字必须留默认 0。
     * 隔离区计数是**与扫描无关的既有值**，失败轮照实带上（历史里要能看出当时有多少）。
     */
    @Test
    fun `失败轮只留原因一个数字都不采信`() {
        val previousRound = proposal(
            backlog = backlog(nasTotal = 232, phoneTotal = 2563, alignedCount = 2000),
            problems = listOf("Camera/2025 读不出来"),
            visited = 42,
            pruned = 9,
            prunedDirectories = listOf("Camera", "Download")
        )

        val recorded = row(
            state = SyncUiState.Failed("连接被重置"),
            proposed = previousRound,
            quarantineCount = 7
        ) ?: throw AssertionError("失败轮更要留一行历史")

        assertEquals(NasScanReport.OUTCOME_FAILED, recorded.outcome)
        assertEquals("连接被重置", recorded.note)
        assertEquals("隔离区计数与扫描无关，照实带上", 7, recorded.quarantined)
        assertEquals(0, recorded.nasTotal)
        assertEquals(0, recorded.phoneTotal)
        assertEquals(0, recorded.alignedCount)
        assertEquals(0, recorded.nasOnly)
        assertEquals(0, recorded.phoneOnly)
        assertEquals(0, recorded.sizeMismatch)
        assertEquals(0, recorded.dirsVisited)
        assertEquals(0, recorded.dirsPruned)
        assertEquals(0, recorded.problems)
        assertEquals("", recorded.prunedDirs)
        assertEquals("", recorded.problemItems)
    }

    // ===== ② 成功轮：每个数字取自本轮 =====

    /** 成功轮的每个字段都必须来自本轮 proposal（漏抄一个就永久少一列，且没有测试会红）。 */
    @Test
    fun `成功轮每个数字都取自本轮`() {
        val recorded = row(
            proposed = proposal(
                backlog = backlog(
                    nasTotal = 232, phoneTotal = 2563, alignedCount = 2000,
                    nasOnlyCount = 3, phoneOnlyCount = 5, sizeMismatchCount = 2
                ),
                visited = 42,
                pruned = 9,
                prunedDirectories = listOf("Camera", "Download", "  ")
            ),
            quarantineCount = 11
        ) ?: throw AssertionError("拿到 proposal 必须记一行")

        assertEquals(NasScanReport.OUTCOME_OK, recorded.outcome)
        assertEquals(232, recorded.nasTotal)
        assertEquals(2563, recorded.phoneTotal)
        assertEquals(2000, recorded.alignedCount)
        assertEquals("NAS 独有按本轮条数，不是计数快照", 3, recorded.nasOnly)
        assertEquals(5, recorded.phoneOnly)
        assertEquals(2, recorded.sizeMismatch)
        assertEquals(11, recorded.quarantined)
        assertEquals(42, recorded.dirsVisited)
        assertEquals(9, recorded.dirsPruned)
        assertEquals(0, recorded.problems)
        assertEquals("", recorded.note)
        assertEquals("Camera\nDownload", recorded.prunedDirs)
        assertEquals(scopeKey, recorded.scopeKey)
        assertEquals(atMillis, recorded.atMillis)
    }

    /**
     * 扫描有问题的一轮：定性降级成「不完整」、`note` 留第一条原因，
     * `problemItems` 存完整名单（`problems` 只存条数，明细页要靠名单逐条展开）。
     */
    @Test
    fun `读不出来的条目让定性降级并留下名单`() {
        val recorded = row(
            proposed = proposal(
                problems = listOf("Camera/2025 读不出来", "Download 超时"),
                visited = 12
            )
        ) ?: throw AssertionError("有问题的一轮照样要记")

        assertEquals(NasScanReport.OUTCOME_SCAN_INCOMPLETE, recorded.outcome)
        assertEquals(2, recorded.problems)
        assertEquals("Camera/2025 读不出来", recorded.note)
        assertEquals("Camera/2025 读不出来\nDownload 超时", recorded.problemItems)
    }

    /** 熔断方向的定性不能被「扫描不完整」盖掉：引擎熔断 > 不完整（与 `NasScanReport.outcomeOf` 同口径）。 */
    @Test
    fun `熔断轮按方向定性`() {
        val phoneBreaker = row(
            proposed = proposal(
                backlog = backlog(block = BacklogBlock.PHONE_SIDE_EMPTY),
                abort = AbortReason.PHONE_SCALE_CIRCUIT_BREAKER
            )
        )!!.outcome
        val scaleBreaker = row(
            proposed = proposal(backlog = backlog(block = BacklogBlock.MATCH_RATE_TOO_LOW))
        )!!.outcome

        assertEquals(NasScanReport.OUTCOME_BREAKER_PHONE, phoneBreaker)
        assertEquals(NasScanReport.OUTCOME_BREAKER_SCALE, scaleBreaker)
    }

    // ===== ③ 什么都不记的情形 =====

    /**
     * 非失败轮且没有 proposal（本轮没扫出任何结论）：不记行 —— 调用方据此既不落库也不刷历史。
     * 这时候硬记一行全 0，会让历史里出现「NAS 0 项」的假扫描。
     */
    @Test
    fun `没有提案也不是失败时不留历史`() {
        assertNull(row(state = SyncUiState.Idle, proposed = null))
        assertNull(row(state = SyncUiState.Scanning(), proposed = null))
    }

    /** 失败轮即使没有 proposal 也要留一行 —— 熔断/断连的原因必须能事后查。 */
    @Test
    fun `失败轮没有提案也要留一行`() {
        val recorded = row(state = SyncUiState.Failed("x"), proposed = null)
        assertNotNull(recorded)
        assertEquals(NasScanReport.OUTCOME_FAILED, recorded!!.outcome)
        assertEquals("x", recorded.note)
    }
}
