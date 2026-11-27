package com.tabula.v3.data.cache

import androidx.annotation.StringRes
import com.tabula.v3.R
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

    /**
     * task: i18n-tail-3：一段待显示文案 = 资源键 + 参数。
     * 本对象是纯函数（JVM 可测、不碰 Context），字符串由调用点解析。
     */
    data class Text(@StringRes val resId: Int, val args: List<Any> = emptyList())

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
    fun progressText(done: Int, total: Int): Text =
        Text(R.string.hbp_progress, listOf(fmt(done), fmt(total)))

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
     * r265 起两个数是**全库**口径（已算出 / 仍未算出），不是"上一轮"——
     * 真机早在 r243 就把整库算完了，"上一轮"这个口径永远不会再触发这句话，
     * 而缓存里那几条被钉死的失败也就没人再提。
     *
     * ⚠️ **原因不在这行里显示**（真机实测打脸）：原先按模拟器量出的 854px 给原因设了 24 字符上限，
     * 真机这一格有 942px 反而更宽，却仍然把 `Cannot open input stream` 截成 `…input strea` ——
     * 同一句字在不同 ROM 的默认字体下宽度不同，**用像素反推字符数这件事本身不成立**。
     * 所以这行只留"有没有问题、剩几张"，完整原因走「关于 → 复制诊断信息」（那里不限长度）。
     */
    fun outcomeText(computed: Int, failed: Int): Text? = when {
        failed <= 0 -> null
        computed <= 0 -> Text(R.string.hbp_outcome_all_failed)
        else -> Text(R.string.hbp_outcome_partial, listOf(fmt(failed)))
    }

    /** 诊断文本里那一行：让「粘贴 App 内诊断」就能看出指纹到底算没算、剩几条没算出来。 */
    fun diagnosticsLine(running: Boolean, computed: Int, failed: Int, reason: String): Text =
        if (running) Text(R.string.hbp_diag_running)
        else when {
            computed == 0 && failed == 0 && reason.isBlank() -> Text(R.string.hbp_diag_not_counted)
            reason.isBlank() -> Text(R.string.hbp_diag_counts, listOf(fmt(computed), fmt(failed)))
            else -> Text(
                R.string.hbp_diag_counts_reason,
                listOf(fmt(computed), fmt(failed), reason)
            )
        }
}
