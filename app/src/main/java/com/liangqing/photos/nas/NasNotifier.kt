package com.liangqing.photos.nas

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * r200 ⑤：后台扫描完成通知。
 *
 * 只在 [NasBackgroundScanWorker] 里调用 —— App 在前台时用户正看着同步页，不该被同一条消息打扰。
 * Android 13+ 要 POST_NOTIFICATIONS 运行时授权；没授权就静默跳过，绝不因为通知失败影响扫描。
 */
object NasNotifier {

    private const val CHANNEL_NAME = "NAS 后台扫描"
    private const val ID_SCAN_RESULT = 2001
    private const val ID_LARGE_DIFF = 2002

    fun canNotify(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    fun notifyScanResult(
        context: Context,
        outcomeLabel: String,
        nasTotal: Int,
        phoneTotal: Int,
        aligned: Int,
        nasOnly: Int,
        phoneOnly: Int,
        sizeMismatch: Int
    ) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        val body = NasNotificationText.scanBody(
            nasTotal, phoneTotal, aligned, nasOnly, phoneOnly, sizeMismatch, outcomeLabel
        )
        manager.notify(
            ID_SCAN_RESULT,
            NotificationCompat.Builder(context, NasNotificationText.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(NasNotificationText.SCAN_TITLE)
                .setContentText(body.replace('\n', ' '))
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(com.tabula.v3.notify.NotificationLauncher.openApp(context))
                .setAutoCancel(true)
                .build()
        )

        val diff = NasNotificationText.diffCount(nasOnly, phoneOnly, sizeMismatch)
        if (NasNotificationText.shouldNotifyLargeDiff(diff)) {
            manager.notify(
                ID_LARGE_DIFF,
                NotificationCompat.Builder(context, NasNotificationText.CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(NasNotificationText.largeDiffTitle(diff))
                    .setContentText(NasNotificationText.largeDiffBody(diff))
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .bigText(NasNotificationText.largeDiffBody(diff))
                    )
                    .setContentIntent(com.tabula.v3.notify.NotificationLauncher.openApp(context))
                    .setAutoCancel(true)
                    .build()
            )
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(NasNotificationText.CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                NasNotificationText.CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "后台周期扫描完成、发现大批差异时提醒" }
        )
    }
}
