package com.tabula.v3.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.tabula.v3.MainActivity
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences

/**
 * r613：整理进度提醒（原「模拟流体云」）。
 *
 * 做什么：整理照片时退出应用，用一条常驻通知显示本批还剩多少张，点一下回到整理。
 *
 * 为什么以前只像 ColorOS 的功能：旧实现固定用 `MediaSession + MediaStyle` 通知，
 * 只有 ColorOS 系的「流体云」会把它渲染成灵动胶囊；小米 / 三星 / 原生 Android
 * 都把它当**音乐播放器**渲染 —— 实测小米 13（HyperOS 3.0 / Android 16）上会显示成
 * 一张大号媒体卡，底下还挂一条 `00:00 ──── 00:00` 的播放进度条与投屏图标，
 * 既不像「剩余张数」，还容易被误认为在放音乐。
 *
 * 现在的做法（按厂商能力分流，功能本体全安卓通用）：
 * - **能识别媒体通知做实时胶囊的系统**（ColorOS / 原子通知等）：保留 MediaStyle 路径；
 * - **其它系统（含小米 / 红米 / POCO / 三星 / 原生）**：走普通进度通知 ——
 *   标题「还剩 N 张」、副标题「两清 · 照片整理」、一条真实进度条（已整理占比），
 *   不带任何播放控件。小米上就是一张干净的通知，点「继续」直接回应用。
 *
 * 前台服务类型也按同样口径分流：媒体路径用 `mediaPlayback`，通用路径用
 * `specialUse`（Android 14+ 对 mediaPlayback 有「必须真在播放」的约束，
 * 用媒体类型去承载一条进度通知会被系统按媒体归类，正是上面那张音乐卡的来源）。
 */
class FluidCloudService : Service() {

    private var mediaSession: MediaSessionCompat? = null
    private var notificationManager: NotificationManager? = null
    private var remainingCount = 0
    private var appIcon: Bitmap? = null

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "tabula_fluid_cloud"
        private const val EXTRA_REMAINING_COUNT = "remaining_count"
        private const val ACTION_OPEN = "com.tabula.v3.OPEN_APP"
        private const val ACTION_DISMISS = "com.tabula.v3.DISMISS"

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

        /** 通用路径用的前台服务类型（Android 14+ 必须显式声明）。 */
        private val foregroundType: Int
            get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                if (supportsLiveCapsule()) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
            } else {
                0
            }

        fun show(context: Context, remainingCount: Int) {
            val preferences = AppPreferences.getInstance(context)
            if (!preferences.fluidCloudEnabled || remainingCount <= 0) {
                return
            }

            preferences.pendingBatchRemaining = remainingCount

            val intent = Intent(context, FluidCloudService::class.java).apply {
                putExtra(EXTRA_REMAINING_COUNT, remainingCount)
            }

            // r382：onStop 里启动前台服务在 Android 12+ 可能撞上后台启动限制
            // （ForegroundServiceStartNotAllowedException）。捕获后记日志，
            // 不让一次「退出应用」直接把进程崩掉。
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                android.util.Log.w("FluidCloud", "start service failed: ${e.javaClass.simpleName}", e)
            }
        }

        fun hide(context: Context) {
            val preferences = AppPreferences.getInstance(context)
            preferences.pendingBatchRemaining = 0
            context.stopService(Intent(context, FluidCloudService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        // 加载应用图标
        appIcon = BitmapFactory.decodeResource(resources, R.drawable.logo)

        createNotificationChannel()
        if (supportsLiveCapsule()) {
            setupMediaSession()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_OPEN -> {
                openApp()
                return START_NOT_STICKY
            }
            ACTION_DISMISS -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        remainingCount = intent?.getIntExtra(EXTRA_REMAINING_COUNT, 0) ?: 0

        if (remainingCount <= 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (supportsLiveCapsule()) {
            updateMediaSession()
        }
        try {
            // r613：按品牌给前台服务类型 —— 媒体类型只给真的要用媒体通道的系统，
            // 否则系统会把这条进度通知按音乐播放器渲染（小米上会挂 00:00 进度条）。
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                createNotification(),
                foregroundType
            )
        } catch (e: Exception) {
            // Android 14+ 对前台服务类型有额外校验；失败就退出，不崩进程。
            android.util.Log.w("FluidCloud", "startForeground failed: ${e.javaClass.simpleName}", e)
            stopSelf()
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaSession?.release()
        mediaSession = null
        appIcon?.recycle()
        appIcon = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                // task: nassync-widgetguide-service-i18n
                getString(R.string.fcs_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.fcs_channel_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                // 纯展示型进度，不发声不振动
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun setupMediaSession() {
        mediaSession = MediaSessionCompat(this, "Tabula").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    openApp()
                }
                override fun onPause() {
                    // 不做任何事，保持显示
                }
                override fun onStop() {
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    private fun updateMediaSession() {
        mediaSession?.let { session ->
            val metadataBuilder = MediaMetadataCompat.Builder()
                // 主标题 - 显示在胶囊上，用简洁的文字
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, getString(R.string.fcs_remaining_count, remainingCount))
                // 副标题 - 使用应用名
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, getString(R.string.fcs_app_title))
                // 专辑名为空，避免显示多余信息
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "")
                // 显示标题
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, getString(R.string.fcs_remaining_count, remainingCount))
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, getString(R.string.fcs_tap_continue))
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

    private fun createNotification(): Notification {
        // 点击打开应用
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            // 通知小图标只认单色剪影：用彩色启动图会被系统染成一个白块。
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.fcs_remaining_count, remainingCount))
            // 正文只说动作：应用名系统会自己显示在通知上，再写一遍「两清 · 照片整理」
            // 在小米上会拼成「还剩 14 张 ・ 两清 · 照片整理」，重复且长。
            .setContentText(getString(R.string.fcs_tap_continue_organizing))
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
                .setSubText(getString(R.string.fcs_app_title))
                .setStyle(
                    MediaStyle()
                        .setMediaSession(mediaSession?.sessionToken)
                        .setShowActionsInCompactView(0)
                )
                .addAction(R.drawable.ic_quick_start, getString(R.string.fcs_action_continue), openPendingIntent)
                .build()
        } else {
            // 通用通道：普通通知，纯文字 + 一个「继续」动作。
            // 刻意不画进度条：这条通知只在退出应用那一刻生成一次，剩余张数不会实时刷新，
            // 画一条静止的进度条反而会让人以为整理卡住了。
            builder
                .addAction(R.drawable.ic_quick_start, getString(R.string.fcs_action_continue), openPendingIntent)
                .build()
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(intent)
        stopSelf()
    }
}
