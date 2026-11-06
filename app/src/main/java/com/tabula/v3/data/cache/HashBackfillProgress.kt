package com.tabula.v3.data.cache

import android.content.Context

/**
 * r243：后台补算进度。Worker 写、页面读，两边只通过这一份 SharedPreferences 交换事实。
 *
 * 没用 DataStore/Flow 是因为这里只要「每 1 秒读一次」的粗粒度进度，
 * 引入新基础设施反而增加回归面；prefs 的 apply() 在同一进程内内存立即可见。
 */
class HashBackfillProgress(context: Context) {

    data class Snapshot(val running: Boolean, val done: Int, val total: Int)

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun snapshot(): Snapshot = Snapshot(
        running = prefs.getBoolean(KEY_RUNNING, false),
        done = prefs.getInt(KEY_DONE, 0),
        total = prefs.getInt(KEY_TOTAL, 0)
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

    /** 正常收尾：running=false 且 done=total，页面细条据此自动消失。 */
    fun finish() {
        val total = prefs.getInt(KEY_TOTAL, 0)
        prefs.edit().putBoolean(KEY_RUNNING, false).putInt(KEY_DONE, total).apply()
    }

    /** 失败/被取消：只解除 running，保留已完成数，下次排队接着算。 */
    fun fail() {
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
    }

    companion object {
        private const val PREFS_NAME = "liangqing_hash_backfill"
        private const val KEY_RUNNING = "running"
        private const val KEY_DONE = "done"
        private const val KEY_TOTAL = "total"
    }
}
