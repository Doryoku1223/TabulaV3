package com.tabula.v3.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.tabula.v3.MainActivity

/**
 * r676（用户报障「点通知条无法进入 App」）：后台通知一律挂上「打开 App」的 contentIntent。
 *
 * 以前 NAS 扫描完成 / 大批差异 / 指纹补算 / 周提醒四类通知都没有 contentIntent，
 * 点击既有 no-op 又不 autoCancel —— 观感就是"点了完全没反应"。
 * 用 NEW_TASK|CLEAR_TOP + singleTop：App 在后台会直接回到原界面，冷启动则正常起首屏。
 */
object NotificationLauncher {

    private const val REQUEST_CODE = 9001

    fun openApp(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
