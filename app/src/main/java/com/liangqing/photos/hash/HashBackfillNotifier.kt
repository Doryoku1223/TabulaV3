package com.liangqing.photos.hash

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.R
import java.text.NumberFormat
import java.util.Locale

/**
 * r243：后台指纹补算完成通知。
 *
 * 复用 r200 已验证过的 canNotify()（Android 13+ POST_NOTIFICATIONS 授权检查），
 * 但用自己的 channel —— NAS 那条的描述是「后台周期扫描」，语义不同不混用。
 * 没授权就静默跳过，绝不因为通知失败影响补算结果。
 */
object HashBackfillNotifier {

    // r362：放开为 internal——周提醒（WeeklyReminderNotifier）复用同一渠道，语义同为「重复照片识别」。
    internal const val CHANNEL_ID = "liangqing_hash_backfill"
    private const val ID_DONE = 2401

    internal fun ensureChannel(context: Context) = ensureChannelImpl(context)

    fun notifyDone(context: Context, computed: Int) {
        if (!NasNotifier.canNotify(context)) return
        ensureChannel(context)
        val count = NumberFormat.getIntegerInstance(Locale.CHINA).format(computed)
        // task: i18n-tail-2
        val body = context.getString(R.string.hbn_done_body, count)
        NotificationManagerCompat.from(context).notify(
            ID_DONE,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(context.getString(R.string.hbn_done_title))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(com.tabula.v3.notify.NotificationLauncher.openApp(context))
                .setAutoCancel(true)
                .build()
        )
    }

    private fun ensureChannelImpl(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.hbn_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.hbn_channel_desc) }
        )
    }
}
