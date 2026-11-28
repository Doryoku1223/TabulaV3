package com.liangqing.photos.app

import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.nas.NasScanReport

// task: p1-7-scan-report —— 扫描收尾「留一行历史」的摊行逻辑，从 NasSyncViewModel 原位搬出。
//
// 这段本来就没有 IO，所以不做窄口，只做纯对象：落库（cache.recordReport）、刷新 scanHistory、
// 「拿不到 proposal 就不记」都留在宿主。
//
// 两条用户能感知的不变式由 NasScanReportMappingTest 钉住：
// ① 失败轮一个数字都不采信 —— `proposed` 还是上一轮的，照抄就会把旧清单记成这一轮的结论；
// ② 成功轮数字全部取自本轮 proposal —— 漏抄一个（比如 `dirsVisited`）历史里就永久少一列。

internal object NasScanReportMapping {

    /**
     * 一轮扫描的收尾状态摊成一行可落库的历史；非失败轮且没有 proposal 时返回 null
     * （调用方据此既不落库也不刷历史）。
     *
     * 失败轮**更要留**：清单缓存整表替换，最新一份结论会把原因覆盖掉。
     *
     * @param quarantineCount 隔离区条数。它是与扫描无关的既有计数，失败轮也照实带上。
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
            // 名单按轮次落库，历史明细里才能逐条展开核对（只存内存只能看最新一轮）。
            prunedDirs = NasScanReport.encodeList(proposal.prunedDirectories),
            problemItems = NasScanReport.encodeList(proposal.scanProblems)
        )
    }
}
