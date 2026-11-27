package com.tabula.v3.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.tabula.v3.MainActivity
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences

/**
 * 整理进度提醒（原「模拟流体云」）。
 *
 * 做什么：整理照片时退出应用，用一条常驻通知显示本批还剩多少张，点一下回到整理。
 *
 * **它不再是 Service**（2026-11-27，docs/TODO.md P2）。以前这是个前台服务，可它唯一的
 * 职责就是发一条通知 —— 前台身份没换来任何东西，反而要满足「startForeground 必须在
 * 5 秒内调用」的硬约束：进程被强杀后重建时撞 `ForegroundServiceDidNotStartInTimeException`
 * 直接崩（普通退后台 0 次崩溃，只有强杀才会撞）。现在 `show()` 直接 notify()、
 * `hide()` 直接 cancel()，不再 `startService` / `startForeground`。类名与文件路径保留，
 * 调用点（MainActivity）、通知 id、渠道 id 一律不变。
 *
 * 为什么以前只像 ColorOS 的功能：旧实现固定用 `MediaSession + MediaStyle` 通知，
 * 只有 ColorOS 系的「流体云」会把它渲染成灵动胶囊；小米 / 三星 / 原生 Android
 * 都把它当**音乐播放器**渲染 —— 实测小米 13（HyperOS 3.0 / Android 16）上会显示成
 * 一张大号媒体卡，底下还挂一条 `00:00 ──── 00:00` 的播放进度条与投屏图标，
 * 既不像「剩余张数」，还容易被误认为在放音乐。
 *
 * 现在的做法（按厂商能力分流，功能本体全安卓通用）：
 * - **能识别媒体通知做实时胶囊的系统**（ColorOS / 原子通知等）：保留 MediaStyle 路径；
 * - **其它系统（含小米 / 红米 / POCO / 三星 / 原生）**：走普通通知 ——
 *   标题「还剩 N 张」、一条「点击继续整理」、一个「继续」动作，不带任何播放控件。
 *   小米上就是一张干净的通知，点「继续」直接回应用。
 */
object FluidCloudService {

    private const val NOTIFICATION_ID = 1001
    private const val CHANNEL_ID = "tabula_fluid_cloud"

    private var mediaSession: MediaSessionCompat? = null
    private var appIcon: Bitmap? = null

    /**
     * 该系统是否会把 MediaSession 通知渲染成「实时胶囊 / 流体云」。
     *
     * 只有这类系统才值得付 MediaStyle 的代价（在别的系统上它会被当音乐播放器）。
     * 新增厂商前先在真机确认它确实认这条通道，否则一律走通用通知。
     */
    private fun supportsLiveCapsule(): Boolean {
        val brand = Build.MANUFACTURER.lowercase()
        return brand == "oppo" || brand == "oneplus" || brand == "realme"
    }

    /**
     * 显示 / 刷新「还剩 N 张」提醒。
     *
     * task: notify-not-fgs —— 直接发普通通知，不再起前台服务（见类注释）。
     * 渠道、通知 id、文案、图标、点击跳转与旧实现逐字一致。
     */
    fun show(context: Context, remainingCount: Int) {
        val app = context.applicationContext
        val preferences = AppPreferences.getInstance(app)
        if (!preferences.fluidCloudEnabled || remainingCount <= 0) {
            return
        }

        preferences.pendingBatchRemaining = remainingCount

        // Android 13+ 没授权 POST_NOTIFICATIONS 时 notify() 会被系统静默丢掉；
        // 旧前台服务在没有该权限时也不会出现在通知栏（只在任务管理器里），表现一致。
        if (!canNotify(app)) {
            return
        }

        ensureChannel(app)
        if (supportsLiveCapsule()) {
            ensureMediaSession(app)
            updateMediaSession(app, remainingCount)
        }
        NotificationManagerCompat.from(app).notify(
            NOTIFICATION_ID,
            createNotification(app, remainingCount)
        )
    }

    /** 撤掉提醒（回到应用时调用）。 */
    fun hide(context: Context) {
        val app = context.applicationContext
        AppPreferences.getInstance(app).pendingBatchRemaining = 0
        NotificationManagerCompat.from(app).cancel(NOTIFICATION_ID)
        mediaSession?.release()
        mediaSession = null
        appIcon?.recycle()
        appIcon = null
    }

    /** 通知渠道仍是同一个 id —— 用户已存的渠道设置（声音/震动/锁屏）不会丢。 */
    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // 已存在就是用户的地盘：不再覆盖写，只保证「不存在时创建一次」。
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            // task: nassync-widgetguide-service-i18n
            context.getString(R.string.fcs_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.fcs_channel_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            // 纯展示型进度，不发声不振动
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun canNotify(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    private fun ensureMediaSession(context: Context) {
        if (mediaSession != null) return
        appIcon = BitmapFactory.decodeResource(context.resources, R.drawable.logo)
        mediaSession = MediaSessionCompat(context, "Tabula").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    openApp(context)
                }
                override fun onPause() {
                    // 不做任何事，保持显示
                }
                override fun onStop() {
                    hide(context)
                }
            })
            isActive = true
        }
    }

    private fun updateMediaSession(context: Context, remainingCount: Int) {
        mediaSession?.let { session ->
            val metadataBuilder = MediaMetadataCompat.Builder()
                // 主标题 - 显示在胶囊上，用简洁的文字
                .putString(
                    MediaMetadataCompat.METADATA_KEY_TITLE,
                    context.getString(R.string.fcs_remaining_count, remainingCount)
                )
                // 副标题 - 使用应用名
                .putString(
                    MediaMetadataCompat.METADATA_KEY_ARTIST,
                    context.getString(R.string.fcs_app_title)
                )
                // 专辑名为空，避免显示多余信息
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "")
                // 显示标题
                .putString(
                    MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE,
                    context.getString(R.string.fcs_remaining_count, remainingCount)
                )
                .putString(
                    MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE,
                    context.getString(R.string.fcs_tap_continue)
                )
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_DESCRIPTION, "")
                // 关键：不设置时长，这样胶囊不会显示进度条
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, -1L)

            // 设置图标 - 这会显示在胶囊中
            appIcon?.let { bitmap ->
                metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, bitmap)
                metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ART, bitmap)
                metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, bitmap)
            }

            session.setMetadata(metadataBuilder.build())

            // 必须使用 STATE_PLAYING 状态，实时胶囊才会显示
            // 设置 position 为 0，speed 为 0 来避免进度动画
            val playbackState = PlaybackStateCompat.Builder()
                .setState(
                    PlaybackStateCompat.STATE_PLAYING,
                    0L,
                    0f  // speed = 0，进度不会移动
                )
                .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_STOP)
                .build()

            session.setPlaybackState(playbackState)
        }
    }

    private fun createNotification(context: Context, remainingCount: Int): Notification {
        // 点击打开应用
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            // 通知小图标只认单色剪影：用彩色启动图会被系统染成一个白块。
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(context.getString(R.string.fcs_remaining_count, remainingCount))
            // 正文只说动作：应用名系统会自己显示在通知上，再写一遍「两清 · 照片整理」
            // 在小米上会拼成「还剩 14 张 ・ 两清 · 照片整理」，重复且长。
            .setContentText(context.getString(R.string.fcs_tap_continue_organizing))
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setShowWhen(false)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        return if (supportsLiveCapsule()) {
            // 媒体通道：给识别实时胶囊的系统（ColorOS 系）用
            builder
                .setLargeIcon(appIcon)
                .setSubText(context.getString(R.string.fcs_app_title))
                .setStyle(
                    MediaStyle()
                        .setMediaSession(mediaSession?.sessionToken)
                        .setShowActionsInCompactView(0)
                )
                .addAction(
                    R.drawable.ic_quick_start,
                    context.getString(R.string.fcs_action_continue),
                    openPendingIntent
                )
                .build()
        } else {
            // 通用通道：普通通知，纯文字 + 一个「继续」动作。
            // 刻意不画进度条：这条通知只在退出应用那一刻生成一次，剩余张数不会实时刷新，
            // 画一条静止的进度条反而会让人以为整理卡住了。
            builder
                .addAction(
                    R.drawable.ic_quick_start,
                    context.getString(R.string.fcs_action_continue),
                    openPendingIntent
                )
                .build()
        }
    }

    private fun openApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
        hide(context)
    }
}
