package com.tabula.v3.data.cache

import android.content.Context

/**
 * r243：后台补算进度。Worker 写、页面读，两边只通过这一份 SharedPreferences 交换事实。
 *
 * 没用 DataStore/Flow 是因为这里只要「每 1 秒读一次」的粗粒度进度，
 * 引入新基础设施反而增加回归面；prefs 的 apply() 在同一进程内内存立即可见。
 *
 * r264 起额外记**上一轮的失败面**（成功/失败张数 + 出现最多的失败原因）。
 * 之前这里只有进度，Worker 把 `HashResult.Failed.reason` 直接丢了，所以真机整库
 * 算失败时页面照样显示「补算完成」，G18 挂了 200 多轮没人知道原因。
 */
class HashBackfillProgress(context: Context) {

    data class Snapshot(
        val running: Boolean,
        val done: Int,
        val total: Int,
        /** 上一轮补算的成功/失败张数，以及出现最多的那条失败原因；没跑过时是 0 / 空。 */
        val lastSuccess: Int = 0,
        val lastFailed: Int = 0,
        val lastReason: String = ""
    )

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun snapshot(): Snapshot = Snapshot(
        running = prefs.getBoolean(KEY_RUNNING, false),
        done = prefs.getInt(KEY_DONE, 0),
        total = prefs.getInt(KEY_TOTAL, 0),
        lastSuccess = prefs.getInt(KEY_LAST_SUCCESS, 0),
        lastFailed = prefs.getInt(KEY_LAST_FAILED, 0),
        lastReason = prefs.getString(KEY_LAST_REASON, "").orEmpty()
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

    /** 正常收尾：running=false 且 done=total，同时把这一轮的失败面写进去。 */
    fun finish(success: Int, failed: Int, reason: String) {
        val total = prefs.getInt(KEY_TOTAL, 0)
        prefs.edit()
            .putBoolean(KEY_RUNNING, false)
            .putInt(KEY_DONE, total)
            .putInt(KEY_LAST_SUCCESS, success)
            .putInt(KEY_LAST_FAILED, failed)
            .putString(KEY_LAST_REASON, reason)
            .apply()
    }

    /** 这一轮没跑成或没东西可跑：只解除 running，保留已完成数与上一轮的失败面。 */
    fun idle() {
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
    }

    companion object {
        private const val PREFS_NAME = "liangqing_hash_backfill"
        private const val KEY_RUNNING = "running"
        private const val KEY_DONE = "done"
        private const val KEY_TOTAL = "total"
        private const val KEY_LAST_SUCCESS = "last_success"
        private const val KEY_LAST_FAILED = "last_failed"
        private const val KEY_LAST_REASON = "last_reason"
    }
}
