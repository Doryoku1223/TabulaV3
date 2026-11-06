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
}
