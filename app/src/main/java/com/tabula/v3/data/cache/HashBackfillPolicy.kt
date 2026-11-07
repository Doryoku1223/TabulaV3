package com.tabula.v3.data.cache

import java.text.NumberFormat
import java.util.Locale

/**
 * r243：G18 指纹「后台补算」的编排纯函数。
 *
 * r242 把重算放在聚类前的同步路径里，真机实测每轮 1500 张要等 25 秒、20592 张要约 14 轮，
 * 而且组数每轮都在变。用户拍板改成后台异步：页面只读已有指纹、立刻出结果，
 * 存量与新增交给 Worker 分批补算，算完发通知、组数稳定。
 *
 * 这里只做「算哪些 / 进度 / 文案 / 要不要排队」的判定，不碰 Context、不碰 WorkManager。
 */
object HashBackfillPolicy {

    /** 每批写回缓存的张数；与 r242 单轮预算一致，真机实测约 25 秒。 */
    const val BATCH_SIZE = 1500

    /**
     * 还缺指纹的 key。已 SUCCESS 的绝不重算；旧版本 FAILED 由 [HashCachePolicy] 判为失效。
     * 去重是必须的：MediaStore 同一 URI 可能出现在多个 album 查询里。
     */
    fun pendingKeys(
        allKeys: List<String>,
        cachedStatuses: Map<String, Int>,
        version: Int
    ): List<String> = allKeys
        .filter { HashCachePolicy.needsRecompute(cachedStatuses[it], version) }
        .distinct()

    fun progress(done: Int, total: Int): Float =
        if (total <= 0) 1f else (done.toFloat() / total).coerceIn(0f, 1f)

    fun isComplete(done: Int, total: Int): Boolean = total <= 0 || done >= total

    private fun fmt(n: Int): String =
        NumberFormat.getIntegerInstance(Locale.CHINA).format(n.coerceAtLeast(0))

    /** 顶部细条文案，算完自动隐藏，不在页面里写「很快」这种没依据的话。 */
    fun progressText(done: Int, total: Int): String =
        "后台补算指纹 ${fmt(done)} / ${fmt(total)} · 不影响使用"

    /** 没有待算项、或已有任务在跑，就不再排队，避免重复解码。 */
    fun shouldEnqueue(pending: Int, running: Boolean): Boolean = pending > 0 && !running

    /**
     * r264：把一批失败原因归并成「出现最多的那条」。
     * 真机 51307 条全部失败时，只需要知道那一个原因，不需要 51307 条日志。
     */
    fun topFailureReason(counts: Map<String, Int>): String =
        counts.entries.maxByOrNull { it.value }?.key.orEmpty()

    /** 同一批原因累加进台账；空原因不算证据。 */
    fun mergeFailureCounts(counts: MutableMap<String, Int>, batch: List<String>) {
        for (reason in batch) {
            if (reason.isNotBlank()) counts[reason] = (counts[reason] ?: 0) + 1
        }
    }

    /**
     * r264：补算没在跑时，页面上「为什么没结果」的那句话。
     *
     * 分三种：全库本来就无需补算（空串，不占版面）、部分失败、全军覆没。
     * 之前这里什么都不显示，所以指纹一条都没算成，页面也只是安静地少几组，
     * 使用者完全无从判断是「没有相似照片」还是「指纹从来没算出来」。
     *
     * 句子刻意不带张数（整库失败时「全库」已经说明规模，部分失败时才报数），
     * 因为这一行必须和 r243 的进度细条一样只占一行 —— 下面就是两张半高的大图，
     * 折成两行会把画面顶下去。完整数字与完整原因走「关于 → 复制诊断信息」。
     */
    fun outcomeText(success: Int, failed: Int, reason: String): String = when {
        failed <= 0 -> ""
        success <= 0 -> "指纹全库算失败" + reasonSuffix(reason, " · 原因未记录")
        else -> "指纹有 ${fmt(failed)} 张没算出来" + reasonSuffix(reason, "")
    }

    /**
     * 原因后缀。浅色实测这一格一行约容 854px，扣掉「重新补算」还能放 24 个汉字，
     * 所以短原因（`Cannot open input stream` 这类我们自己写的）原样上屏；
     * 长原因（`ImageDecoder: java.lang.…: Failed to decode` 这种把异常消息拼进去的）
     * 不做半截显示 —— 截头会截掉真正有用的那段，截尾会掉孤词，两头都读不懂。
     * 完整原因始终在「关于 → 复制诊断信息」里，那一行不限制长度。
     */
    private const val MAX_INLINE_REASON = 24

    private fun reasonSuffix(reason: String, blank: String): String = when {
        reason.isBlank() -> blank
        reason.length <= MAX_INLINE_REASON -> "：$reason"
        else -> " · 原因见诊断信息"
    }

    /** 诊断文本里那一行：让「粘贴 App 内诊断」就能看出指纹到底跑没跑、跑成什么样。 */
    fun diagnosticsLine(running: Boolean, success: Int, failed: Int, reason: String): String =
        if (running) "后台补算进行中（这一轮的成功/失败数还没写回）"
        else when {
            success == 0 && failed == 0 && reason.isBlank() -> "还没有补算记录"
            else -> "上一轮补算：成功 ${fmt(success)} · 失败 ${fmt(failed)}" +
                if (reason.isBlank()) "" else " · 原因：$reason"
        }
}
