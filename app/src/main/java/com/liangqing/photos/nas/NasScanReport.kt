package com.liangqing.photos.nas

import android.content.Context
import androidx.annotation.StringRes
import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.BacklogBlock
import com.tabula.v3.R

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

    /**
     * 一段待显示的文案：原文，或「资源键 + 格式化参数」。
     *
     * task: nas-scan-report-i18n —— 这里不拼最终字符串：本对象是纯函数、拿不到 Context，
     * 而文案必须进资源（values-en）。所以只存"要显示什么"，解析留给
     * `NasHistoryScreen`；纯 JVM 测试也就能直接断言键与参数。
     */
    sealed interface ReportText {
        /** 路径、失败原因这类原样照抄、不翻译的内容。 */
        data class Literal(val text: String) : ReportText

        /** 需要按语言解析的文案。[args] 里可以再嵌套一段 [ReportText]（如副句里的计数）。 */
        data class Res(@StringRes val resId: Int, val args: List<Any> = emptyList()) : ReportText

        companion object {
            fun of(text: String): ReportText = Literal(text)
            fun res(@StringRes id: Int, vararg args: Any): ReportText = Res(id, args.toList())
        }
    }

    /** 隔离区计数在扫描那一刻可能还没数过（-1 = 还不知道）：历史里如实留"未知"，不能写成 0。 */
    private fun countText(value: Int): ReportText =
        if (value < 0) ReportText.Res(R.string.nsr_count_unknown)
        else ReportText.res(R.string.nsr_count_items, value)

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

    /** 未知 outcome 返回 null，调用方自行回落到原始值（日志里还要能看出是什么 outcome）。 */
    @StringRes
    fun outcomeLabelRes(outcome: String): Int? = when (outcome) {
        OUTCOME_OK -> R.string.nsr_outcome_ok
        OUTCOME_BREAKER_SCALE -> R.string.nsr_outcome_breaker_scale
        OUTCOME_BREAKER_PHONE -> R.string.nsr_outcome_breaker_phone
        OUTCOME_SCAN_INCOMPLETE -> R.string.nsr_outcome_scan_incomplete
        OUTCOME_FAILED -> R.string.nsr_outcome_failed
        else -> null
    }

    /** 列表里那一行的主句。失败/熔断时总数可能是 0，不能写成"NAS 0 项"让人以为 NAS 空了。 */
    fun headline(row: NasScanReportRow): ReportText = when (row.outcome) {
        OUTCOME_FAILED ->
            if (row.note.isBlank()) ReportText.Res(R.string.nsr_outcome_failed)
            else ReportText.res(R.string.nsr_headline_failed_note, row.note)
        OUTCOME_BREAKER_SCALE ->
            ReportText.res(R.string.nsr_headline_breaker_scale, matchPercent(row))
        OUTCOME_BREAKER_PHONE ->
            ReportText.res(R.string.nsr_headline_breaker_phone, matchPercent(row))
        OUTCOME_SCAN_INCOMPLETE ->
            ReportText.res(R.string.nsr_headline_incomplete, row.problems)
        else ->
            ReportText.res(
                R.string.nsr_headline_ok,
                row.nasTotal, row.phoneTotal, row.alignedCount
            )
    }

    /** 列表里那一行的副句：四类差异。两段由渲染侧直接拼接（前段末尾不带标点）。 */
    fun subline(row: NasScanReportRow): List<ReportText> = listOf(
        ReportText.res(R.string.nsr_subline_head, row.nasOnly, row.phoneOnly, row.sizeMismatch),
        ReportText.res(R.string.nsr_subline_quarantine, countText(row.quarantined)),
    )

    /** 手机侧匹配率（0-100）。分母沿用引擎那条：分母是手机侧，NAS 比手机多是正常形态。 */
    fun matchPercent(row: NasScanReportRow): Int =
        if (row.phoneTotal <= 0) 0 else row.alignedCount * 100 / row.phoneTotal

    /**
     * 明细页的标签-值表。缺数据的那几行**照样给**（给 0 而不是省略），
     * 因为"这一轮没统计到"和"统计到是 0"在排查时是两回事。
     */
    fun details(row: NasScanReportRow): List<Pair<Int, ReportText>> = buildList {
        add(
            R.string.nsr_detail_outcome to
                (outcomeLabelRes(row.outcome)?.let { ReportText.Res(it) }
                    ?: ReportText.of(row.outcome))
        )
        add(R.string.nsr_detail_nas_total to ReportText.res(R.string.nsr_count_items, row.nasTotal))
        add(R.string.nsr_detail_phone_total to ReportText.res(R.string.nsr_count_items, row.phoneTotal))
        add(
            R.string.nsr_detail_aligned to
                ReportText.res(R.string.nsr_count_items_match, row.alignedCount, matchPercent(row))
        )
        add(R.string.nsr_detail_nas_only to ReportText.res(R.string.nsr_count_items, row.nasOnly))
        add(R.string.nsr_detail_phone_only to ReportText.res(R.string.nsr_count_items, row.phoneOnly))
        add(
            R.string.nsr_detail_size_mismatch to
                ReportText.res(R.string.nsr_count_items, row.sizeMismatch)
        )
        add(R.string.nsr_detail_quarantine to countText(row.quarantined))
        add(
            R.string.nsr_detail_dirs to
                ReportText.res(R.string.nsr_detail_dirs_value, row.dirsVisited, row.dirsPruned)
        )
        add(R.string.nsr_detail_problems to ReportText.res(R.string.nsr_count_items, row.problems))
        if (row.note.isNotBlank()) add(R.string.nsr_detail_note to ReportText.of(row.note))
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
     * 明细页的「目录核对」两段。标题是若干段文本（本体 + 可能的"资料不全"说明）。
     *
     * Migration 3→4 之前的旧历史行两个新字段是空串 —— **没存名单 ≠ 一个目录都没跳过**，
     * 所以标题照旧报当时记下的数量，并在标题上注明「旧记录没有名单」，列表给空。
     */
    fun directoryDetails(row: NasScanReportRow): List<Pair<List<ReportText>, List<String>>> {
        // 空名单有两种完全不同的含义：本轮本来就 0 项，或旧行（Migration 3→4 前）没存名单。
        // 只有「记了数量 > 0 却没名单」才是旧记录缺数据；否则别把正常的一轮说成"资料不全"。
        val prunedItems = decodeList(row.prunedDirs)
        val problemItems = decodeList(row.problemItems)
        val prunedTitle = listOf(ReportText.res(R.string.nsr_dirs_pruned_title, row.dirsPruned)) +
            listCaveat(prunedItems, row.dirsPruned)
        val problemTitle = listOf(ReportText.res(R.string.nsr_problems_title, row.problems)) +
            listCaveat(problemItems, row.problems)
        return listOf(prunedTitle to prunedItems, problemTitle to problemItems)
    }

    /**
     * 名单只有存下来的这部分时该怎么说：
     * 记了数量却一条名单都没有 = 旧记录没存；存的数量少于当时的总数 = 被 [MAX_LIST_ITEMS] 截断。
     * 截断必须写在标题上，否则「（3156 个）」配 500 行列表会被读成"名单就这么全"。
     */
    private fun listCaveat(items: List<String>, recorded: Int): List<ReportText> = when {
        items.isEmpty() && recorded > 0 -> listOf(ReportText.Res(R.string.nsr_caveat_no_list))
        items.isNotEmpty() && items.size < recorded ->
            listOf(ReportText.res(R.string.nsr_caveat_truncated, items.size))
        else -> emptyList()
    }
}

/**
 * 把「资源键 + 参数」落地成字符串；参数里嵌套的子句递归落地。
 *
 * task: i18n-batch2 —— 从 `NasHistoryScreen` 提上来的公共实现：`SyncPreview.headline` 也返回
 * [NasScanReport.ReportText]，两份解析实现会各自演化出「嵌套参数怎么展开」的差异，所以只留这一份。
 * 放在 object 外是必须的：member extension 出了 object 作用域就调不到。
 *
 * `@Suppress("SpreadOperator")`：`Context.getString(int, vararg Object)` 是 Android 标准 API，
 * 参数个数在运行时才知道（1–3 个不等），spread 是唯一写法 —— detekt 这条规则在此属误报。
 */
@Suppress("SpreadOperator")
fun NasScanReport.ReportText.resolve(context: Context): String = when (this) {
    is NasScanReport.ReportText.Literal -> this.text
    is NasScanReport.ReportText.Res -> {
        val mapped = this.args.map {
            if (it is NasScanReport.ReportText) it.resolve(context) else it
        }
        context.getString(this.resId, *mapped.toTypedArray())
    }
}
