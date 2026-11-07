package com.tabula.v3.data.cache

import android.content.Context

/**
 * r243：后台补算进度。Worker 写、页面读，两边只通过这一份 SharedPreferences 交换事实。
 *
 * 没用 DataStore/Flow 是因为这里只要「每 1 秒读一次」的粗粒度进度，
 * 引入新基础设施反而增加回归面；prefs 的 apply() 在同一进程内内存立即可见。
 *
 * r264 起额外记指纹的**失败面**（已算出 / 未算出 / 出现最多的失败原因）。
 * 之前这里只有进度，Worker 把 `HashResult.Failed.reason` 直接丢了，所以真机整库
 * 算失败时页面照样显示「补算完成」，G18 挂了 200 多轮没人知道原因。
 */
class HashBackfillProgress(context: Context) {

    data class Snapshot(
        val running: Boolean,
        val done: Int,
        val total: Int,
        /**
         * r265：口径是**全库**，不是"上一轮"。
         *
         * 上一轮口径有个洞：真机 r243 时代就把整库算完了，之后再没有"一轮"，
         * 于是缓存里那几条被钉死的失败条目谁也不会再提 —— 界面安静、诊断也说"没有记录"。
         * Worker 每次排队都会把整份缓存读一遍，顺手把「已算出 / 未算出」两个总数报出来，
         * 零额外成本，且没有记录时也能报。
         */
        val computed: Int = 0,
        val failed: Int = 0,
        val reason: String = ""
    )

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun snapshot(): Snapshot = Snapshot(
        running = prefs.getBoolean(KEY_RUNNING, false),
        done = prefs.getInt(KEY_DONE, 0),
        total = prefs.getInt(KEY_TOTAL, 0),
        computed = prefs.getInt(KEY_COMPUTED, 0),
        failed = prefs.getInt(KEY_FAILED, 0),
        reason = prefs.getString(KEY_REASON, "").orEmpty()
    )

    fun start(total: Int) {
        prefs.edit()
            .putBoolean(KEY_RUNNING, true)
            .putInt(KEY_DONE, 0)
            .putInt(KEY_TOTAL, total)
            .apply()
    }

    fun update(done: Int, total: Int) {
        prefs.edit().putInt(KEY_DONE, done).putInt(KEY_TOTAL, total).apply()
    }

    /** 报全库指纹的两项总数；同时解除 running（done 仍按这一轮的进度留着给细条用）。 */
    fun report(computed: Int, failed: Int, reason: String) {
        prefs.edit()
            .putBoolean(KEY_RUNNING, false)
            .putInt(KEY_COMPUTED, computed)
            .putInt(KEY_FAILED, failed)
            .putString(KEY_REASON, reason)
            .apply()
    }

    /** 这一轮没跑成：只解除 running，保留上一轮的计数。 */
    fun idle() {
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
    }

    companion object {
        private const val PREFS_NAME = "liangqing_hash_backfill"
        private const val KEY_RUNNING = "running"
        private const val KEY_DONE = "done"
        private const val KEY_TOTAL = "total"
        private const val KEY_COMPUTED = "computed"
        private const val KEY_FAILED = "failed"
        private const val KEY_REASON = "reason"
    }
}
