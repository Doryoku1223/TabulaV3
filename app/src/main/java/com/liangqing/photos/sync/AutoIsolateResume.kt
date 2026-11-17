package com.liangqing.photos.sync

/**
 * r594（r486 遗留账）：缓存态点了「隔离」之后，补扫完成时该怎么续做。
 *
 * 背景：缓存态（`proposed == null`，冷启动后是常态）没有本轮扫描结论，隔离必须是
 * 「先扫后搬」。r491 已经把**意图**记下来了，但要用户先点隔离、再点重扫、再等结果，
 * 三次交互才走完一件他想一次做完的事；而且重扫后若某些项已不在 NAS 上，只在 logcat
 * 留一行 `dropped=N`，界面上没有任何交代 —— 用户看到的是「隔离了但数字没变」。
 *
 * 这里把「哪些续做、哪些跳过」抽成纯函数：**只有仍在本轮 NAS 独有清单里的项才搬**
 * （身份 key = `displayName@size`，跨扫描稳定），其余的必须单独计数并告诉用户。
 * 绝对不能因为「意图里有 10 项、本轮只剩 7 项」就把 7 项当成 10 项搬 ——
 * 那等于拿旧清单指挥新扫描，是会搬错文件的。
 */
object AutoIsolateResume {

    /**
     * @param pending 缓存态时用户勾中的身份 key。
     * @param present 本轮扫描后 NAS 独有清单里的身份 key。
     */
    data class Plan(
        /** 仍在本轮清单里、可以接着隔离的项。 */
        val run: Set<String>,
        /** 本轮清单里已经没有的项（多半已被别的入口处理过）。 */
        val skipped: Set<String>
    ) {
        val hasWork: Boolean get() = run.isNotEmpty()
    }

    fun plan(pending: Collection<String>, present: Set<String>): Plan {
        val run = LinkedHashSet<String>(pending.size)
        val skipped = LinkedHashSet<String>()
        for (key in pending) {
            if (key in present) run += key else skipped += key
        }
        return Plan(run, skipped)
    }
}
