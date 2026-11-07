package com.liangqing.photos.nas

import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.BacklogBlock

/**
 * 一轮扫描的历史报告：怎么定性与怎么显示。
 *
 * 单独一个纯函数对象是有原因的：报告的"结论"散在三个地方（`SyncPlan.abort`、
 * `BacklogReport.block`、`scanProblems`），界面若各自解释，同一轮扫描会出现两种说法
 * —— 这个坑在熔断那几轮踩过（引擎判熔断、界面却显示"两端一致"）。
 * 所以定性只在这里做一次，界面只念结果。
 */
object NasScanReport {

    const val OUTCOME_OK = "OK"
    const val OUTCOME_SCAN_INCOMPLETE = "SCAN_INCOMPLETE"
    const val OUTCOME_BREAKER_SCALE = "BREAKER_SCALE"
    const val OUTCOME_BREAKER_PHONE = "BREAKER_PHONE"
    const val OUTCOME_FAILED = "FAILED"

    /** 隔离区计数在扫描那一刻可能还没数过（-1 = 还不知道）：历史里如实留"未知"，不能写成 0。 */
    private fun count(value: Int): String = if (value < 0) "未知" else "$value 项"

    /**
     * 定性优先级：引擎熔断 > 积压熔断/手机侧空 > 扫描不完整 > 正常。
     *
     * 两个来源都要看，且**不能只看一个**：实测 mock 那一轮 `plan.abort` 是 null（没有可执行动作所以
     * 引擎不叫），但 `backlog.block` 是 MATCH_RATE_TOO_LOW（两侧从未对齐）—— 只看前者会把
     * "匹配率 0% 的一轮"记成"正常"，正是这个功能最该记下来的那种轮次。
     */
    fun outcomeOf(abort: AbortReason?, block: BacklogBlock?, problems: Int): String = when {
        abort == AbortReason.SCALE_CIRCUIT_BREAKER || block == BacklogBlock.MATCH_RATE_TOO_LOW ->
            OUTCOME_BREAKER_SCALE
        abort == AbortReason.PHONE_SCALE_CIRCUIT_BREAKER || block == BacklogBlock.PHONE_SIDE_EMPTY ->
            OUTCOME_BREAKER_PHONE
        abort == AbortReason.INCOMPLETE_SCAN || block == BacklogBlock.SCAN_INCOMPLETE || problems > 0 ->
            OUTCOME_SCAN_INCOMPLETE
        else -> OUTCOME_OK
    }

    fun outcomeLabel(outcome: String): String = when (outcome) {
        OUTCOME_OK -> "正常"
        OUTCOME_BREAKER_SCALE -> "规模熔断"
        OUTCOME_BREAKER_PHONE -> "手机侧熔断"
        OUTCOME_SCAN_INCOMPLETE -> "扫描不完整"
        OUTCOME_FAILED -> "扫描失败"
        else -> outcome
    }

    /** 列表里那一行的主句。失败/熔断时总数可能是 0，不能写成"NAS 0 项"让人以为 NAS 空了。 */
    fun headline(row: NasScanReportRow): String = when (row.outcome) {
        OUTCOME_FAILED -> if (row.note.isBlank()) "扫描失败" else "扫描失败：${row.note}"
        OUTCOME_BREAKER_SCALE -> "两侧从未对齐（匹配率 ${matchPercent(row)}%），这份结论不给动作"
        OUTCOME_BREAKER_PHONE -> "手机侧读空或骤减（匹配率 ${matchPercent(row)}%），先修手机侧再重扫"
        OUTCOME_SCAN_INCOMPLETE -> "扫描有 ${row.problems} 项读不出来，这份结论不完整"
        else -> "NAS ${row.nasTotal} 项 · 手机 ${row.phoneTotal} 项 · 对齐 ${row.alignedCount} 项"
    }

    /** 列表里那一行的副句：四类差异。 */
    fun subline(row: NasScanReportRow): String =
        "NAS 独有 ${row.nasOnly} · 手机独有 ${row.phoneOnly} · 大小不同 ${row.sizeMismatch}" +
            " · 隔离 ${count(row.quarantined)}"

    /** 手机侧匹配率（0-100）。分母沿用引擎那条：分母是手机侧，NAS 比手机多是正常形态。 */
    fun matchPercent(row: NasScanReportRow): Int =
        if (row.phoneTotal <= 0) 0 else row.alignedCount * 100 / row.phoneTotal

    /**
     * 明细页的标签-值表。缺数据的那几行**照样给**（给 0 而不是省略），
     * 因为"这一轮没统计到"和"统计到是 0"在排查时是两回事。
     */
    fun details(row: NasScanReportRow): List<Pair<String, String>> = buildList {
        add("结论" to outcomeLabel(row.outcome))
        add("NAS 上" to "${row.nasTotal} 项")
        add("手机上" to "${row.phoneTotal} 项")
        add("两侧对齐" to "${row.alignedCount} 项（匹配率 ${matchPercent(row)}%）")
        add("NAS 独有" to "${row.nasOnly} 项")
        add("手机独有" to "${row.phoneOnly} 项")
        add("大小不同" to "${row.sizeMismatch} 项")
        add("隔离区" to count(row.quarantined))
        add("目录" to "扫 ${row.dirsVisited} 个 / 跳过 ${row.dirsPruned} 个未变")
        add("读不出来" to "${row.problems} 项")
        if (row.note.isNotBlank()) add("原因" to row.note)
    }

    // ===== r199 ⑧ 目录健康检查：历史明细里逐目录可展开核对 =====

    /** 一行报告里最多留多少条目录/问题项：别把整库目录塞进一列 TEXT。 */
    const val MAX_LIST_ITEMS = 500
    private const val LIST_SEP = "\n"

    /** 名单存成换行分隔的纯文本：路径里不会有换行，也不必为这个引 JSON 依赖。 */
    fun encodeList(items: List<String>): String =
        items.asSequence().filter { it.isNotBlank() }.take(MAX_LIST_ITEMS).joinToString(LIST_SEP)

    fun decodeList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else raw.split(LIST_SEP).filter { it.isNotBlank() }

    /**
     * 明细页的「目录核对」两段。
     *
     * Migration 3→4 之前的旧历史行两个新字段是空串 —— **没存名单 ≠ 一个目录都没跳过**，
     * 所以标题照旧报当时记下的数量，并在标题上注明「旧记录没有名单」，列表给空。
     */
    fun directoryDetails(row: NasScanReportRow): List<Pair<String, List<String>>> {
        // 空名单有两种完全不同的含义：本轮本来就 0 项，或旧行（Migration 3→4 前）没存名单。
        // 只有「记了数量 > 0 却没名单」才是旧记录缺数据；否则别把正常的一轮说成"资料不全"。
        val prunedItems = decodeList(row.prunedDirs)
        val problemItems = decodeList(row.problemItems)
        val prunedTitle = "跳过的未变目录（${row.dirsPruned} 个）" + listCaveat(prunedItems, row.dirsPruned)
        val problemTitle = "读不出来的项（${row.problems} 项）" + listCaveat(problemItems, row.problems)
        return listOf(prunedTitle to prunedItems, problemTitle to problemItems)
    }

    /**
     * 名单只有存下来的这部分时该怎么说：
     * 记了数量却一条名单都没有 = 旧记录没存；存的数量少于当时的总数 = 被 [MAX_LIST_ITEMS] 截断。
     * 截断必须写在标题上，否则「（3156 个）」配 500 行列表会被读成"名单就这么全"。
     */
    private fun listCaveat(items: List<String>, recorded: Int): String = when {
        items.isEmpty() && recorded > 0 -> " · 旧记录没有名单"
        items.isNotEmpty() && items.size < recorded -> " · 只列出前 ${items.size} 项"
        else -> ""
    }
}
