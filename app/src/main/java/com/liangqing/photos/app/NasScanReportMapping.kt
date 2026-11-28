package com.liangqing.photos.app

import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.nas.NasScanReport

// task: p1-7-scan-report —— 扫描收尾「留一行历史」的纯映射，从 NasSyncViewModel 原位搬出。
//
// 为什么值得单独摘：这段本来就没有任何 IO（除了调用方之后的落库），只是把
// `state` + `proposed` + `quarantineCount` 摊成一行 `NasScanReportRow`。绑在 VM 里就只能靠
// 「读源码字符串」的护栏看着，而它最该被钉住的两条恰恰是用户能感知的：
// ① **失败轮一个数字都不采信** —— `proposed` 还是上一轮的，照抄就会把旧清单记成这一轮的结论；
// ② **成功轮数字全部取自本轮 proposal** —— 漏抄一个（比如 `dirsVisited`）历史里就少一列。
//
// 留在宿主的：落库（`cache.recordReport`）、刷新 `scanHistory`、以及「拿不到 proposal 就不记」。

internal object NasScanReportMapping {

    /**
     * 把一轮扫描的收尾状态摊成一行可落库的历史报告。
     *
     * 三种情形：
     * - `state` 是 [SyncUiState.Failed]（熔断/断连/异常）⇒ 只留原因 + 隔离区计数，数字全用默认 0。
     *   这轮**更要留**：清单缓存整表替换，最新一份结论会把原因覆盖掉。
     * - 否则 `proposed` 为 null（本轮什么都没扫出来）⇒ 返回 null，调用方不落库也不刷新历史。
     * - 否则按本轮 proposal 的 backlog / 扫描元数据摊满一行。
     *
     * @param quarantineCount 隔离区条数。它是**与扫描无关的既有计数**，失败轮也照实带上
     *   （历史里要能看出「当时隔离区有多少」，不是这一轮扫出来的数）。
     */
    fun row(
        state: SyncUiState,
        proposed: ProposedSync?,
        quarantineCount: Int,
        scopeKey: String,
        atMillis: Long
    ): NasScanReportRow? {
        val failure = state as? SyncUiState.Failed
        if (failure != null) {
            // 失败时 proposed 还是上一轮的，一个数字都不能采信，只留原因。
            return NasScanReportRow(
                scopeKey = scopeKey, atMillis = atMillis,
                outcome = NasScanReport.OUTCOME_FAILED,
                quarantined = quarantineCount, note = failure.message
            )
        }
        val proposal = proposed ?: return null
        val backlog = proposal.backlog
        return NasScanReportRow(
            scopeKey = scopeKey, atMillis = atMillis,
            outcome = NasScanReport.outcomeOf(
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
            prunedDirs = NasScanReport.encodeList(proposal.prunedDirectories),
            problemItems = NasScanReport.encodeList(proposal.scanProblems)
        )
    }
}
