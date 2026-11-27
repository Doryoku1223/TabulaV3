package com.tabula.v3.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.liangqing.photos.hash.HashBackfillNotifier
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.R
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.data.repository.SimilarGroupDetector
import java.util.concurrent.TimeUnit

/**
 * r362：§0.4 #10 克制版周提醒。
 *
 * 口径（用户 2026-11-10 21:4x 拍板）：**有疑似重复才提醒 + 默认关 + 设置可关 + 一周最多一条**。
 * 四道闸全过才发（[WeeklyReminder.shouldNotify] 纯函数，单测钉死）；检测走
 * `SimilarGroupDetector` 的 dHash 缓存（r243 补算过就不再解码），Worker 内只在
 * 用户开开关后才存在，关掉即取消排程。绝不影响任何数据。
 */
object WeeklyReminderScheduler {

    const val UNIQUE_WORK = "liangqing_weekly_duplicate_reminder"
    private const val DAYS = 7L

    /** 开关一变就重排/取消唯一任务（与 NasScheduleManager 同一套模式）。 */
    fun apply(context: Context, enabled: Boolean) {
        val manager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            manager.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<WeeklyReminderWorker>(
            DAYS, TimeUnit.DAYS
        ).build()
        manager.enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

class WeeklyReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val week = WeeklyReminder.weekIndexOf(System.currentTimeMillis())
        val enabled = prefs.weeklyReminderEnabled
        if (!enabled) return Result.success()

        // 有疑似重复才提醒：检测走 dHash 缓存（已补算过的照片不解码）。
        val photos = try {
            LocalImageRepository(applicationContext).getAllImages().filterNot { it.isVideo }
        } catch (_: Exception) {
            return Result.retry()
        }
        val hasDuplicates = if (photos.size < 2) false else try {
            val detector = SimilarGroupDetector(ImageHashCache.getInstance(applicationContext))
            detector.detectSimilarGroups(photos).isNotEmpty()
        } catch (_: Exception) {
            // 检测失败 = 当作没有，绝不为了发提醒把异常变成打扰。
            false
        }

        val permission = NasNotifier.canNotify(applicationContext)
        val last = prefs.weeklyLastNotifiedWeek
        if (!WeeklyReminder.shouldNotify(enabled, hasDuplicates, permission, last, week)) {
            return Result.success()
        }

        WeeklyReminderNotifier.notify(
            applicationContext,
            groupCount = try {
                SimilarGroupDetector(ImageHashCache.getInstance(applicationContext))
                    .detectSimilarGroups(photos).size
            } catch (_: Exception) {
                0
            }
        )
        prefs.weeklyLastNotifiedWeek = week
        return Result.success()
    }
}

/**
 * 周提醒通知本体。复用 r243 的「重复照片识别」渠道（语义一致，不为低频通知另开渠道），
 * 但用独立的 notification id，与补算完成通知互不覆盖。
 */
object WeeklyReminderNotifier {

    private const val ID_WEEKLY = 3620

    fun notify(context: Context, groupCount: Int) {
        if (!NasNotifier.canNotify(context)) return
        HashBackfillNotifier.ensureChannel(context)
        // task: i18n-tail-2
        val count = if (groupCount > 0) {
            context.getString(R.string.wkr_group_count, groupCount)
        } else {
            context.getString(R.string.wkr_some_groups)
        }
        val body = context.getString(R.string.wkr_body, count)
        val builder = androidx.core.app.NotificationCompat.Builder(context, HashBackfillNotifier.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.wkr_title))
            .setContentText(body)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(NotificationLauncher.openApp(context))
            .setAutoCancel(true)
        androidx.core.app.NotificationManagerCompat.from(context).notify(ID_WEEKLY, builder.build())
    }
}
