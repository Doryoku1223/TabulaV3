package com.liangqing.photos.hash

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.tabula.v3.data.cache.HashBackfillProgress

/**
 * r243：一次性补存量 + 进页增量的排队入口。
 *
 * 复用 r200 的 CoroutineWorker / WorkManager 模式，不新造调度框架。
 * 用户 2026-11-06 明确拍板「不加约束、尽快算完」⇒ 故意**不设**
 * setRequiresCharging / setRequiresDeviceIdle / 网络约束；代价是补算期间
 * 可能占用 CPU 数分钟、耗电发热，已在 spec 243 与交接文档写明。
 *
 * 重复排队由 running 标记挡住；Worker 自己再核一次 pending，
 * 全部算完时只做一次 MediaStore 查询就安静返回，不会重复解码。
 */
object HashBackfillScheduler {

    const val UNIQUE_WORK = "liangqing_hash_backfill"

    fun enqueueIfNeeded(context: Context) {
        val app = context.applicationContext
        if (HashBackfillProgress(app).snapshot().running) return
        val request = OneTimeWorkRequestBuilder<HashBackfillWorker>().build()
        WorkManager.getInstance(app).enqueueUniqueWork(
            UNIQUE_WORK,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
