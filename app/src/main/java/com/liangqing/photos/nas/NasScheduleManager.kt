package com.liangqing.photos.nas

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * r200 ④：后台周期扫描的排程入口。
 *
 * 只排队「扫描 + 对账」，Worker 内绝不调用 apply/execute/rebase/cleanBacklog ——
 * 后台任务动文件是误删红线（§11）。开关、周期、充电/WiFi 条件一变就重排一次唯一任务。
 */
object NasScheduleManager {

    const val UNIQUE_WORK = "liangqing_nas_periodic_scan"

    fun apply(context: Context, schedule: NasSchedule) {
        val manager = WorkManager.getInstance(context.applicationContext)
        if (!schedule.enabled) {
            manager.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (schedule.requireUnmetered) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .setRequiresCharging(schedule.requireCharging)
            .build()
        val request = PeriodicWorkRequestBuilder<NasBackgroundScanWorker>(
            schedule.intervalHours.toLong(), TimeUnit.HOURS
        ).setConstraints(constraints).build()
        manager.enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
