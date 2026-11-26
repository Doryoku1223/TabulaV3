package com.tabula.v3.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit

/**
 * 应用设置管理器
 */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    /**
     * 主题模式
     * 注意：LIQUID_GLASS 已移至实验室，如果用户之前选择了此项，自动降级为 SYSTEM
     */
    var themeMode: ThemeMode
        get() {
            val value = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            val mode = try {
                ThemeMode.valueOf(value ?: ThemeMode.SYSTEM.name)
            } catch (e: Exception) {
                android.util.Log.w("AppPreferences", "theme_mode 读取失败回默认: ${e.message}")
                ThemeMode.SYSTEM
            }
            // LIQUID_GLASS 已移至实验室，降级为 SYSTEM
            return if (mode == ThemeMode.LIQUID_GLASS) ThemeMode.SYSTEM else mode
        }
        set(value) {
            // 不允许直接设置 LIQUID_GLASS，使用 liquidGlassLabEnabled 代替
            val safeValue = if (value == ThemeMode.LIQUID_GLASS) ThemeMode.SYSTEM else value
            prefs.edit().putString(KEY_THEME_MODE, safeValue.name).apply()
        }

    /**
     * 是否显示删除确认
     */
    var showDeleteConfirm: Boolean
        get() = prefs.getBoolean(KEY_DELETE_CONFIRM, true)
        set(value) = prefs.edit().putBoolean(KEY_DELETE_CONFIRM, value).apply()

    /**
     * Show HDR badges
     */
    var showHdrBadges: Boolean
        get() = prefs.getBoolean(KEY_SHOW_HDR_BADGES, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_HDR_BADGES, value).apply()

    /**
     * 回收站「彻底删除」的方式。
     * "direct" = 直接删（现状）；"system" = 先移入系统相册的「最近删除」，
     * 30 天内系统相册还能捞回，多一层保险。
     */
    var recycleDeleteMode: String
        get() = prefs.getString(KEY_RECYCLE_DELETE_MODE, "direct") ?: "direct"
        set(value) = prefs.edit().putString(KEY_RECYCLE_DELETE_MODE, value).apply()

    val isRecycleDeleteViaSystem: Boolean
        get() = recycleDeleteMode == "system"

    /**
     * r250：回收站自动过期开关（用户拍板 §0.4 #8，默认开）。
     * 开启时，打开回收站页会自动「彻底删除」躺了超 30 天的条目
     * （[com.tabula.v3.data.repository.RecycleExpirePolicy] 筛选，去向走用户既定
     * [recycleDeleteMode]）。
     */
    var recycleAutoExpireEnabled: Boolean
        get() = prefs.getBoolean(KEY_RECYCLE_AUTO_EXPIRE, true)
        set(value) = prefs.edit().putBoolean(KEY_RECYCLE_AUTO_EXPIRE, value).apply()

    /**
     * 卡片底部两行元数据（拍摄时间 · 相册 · 大小）。纯本地，零网络。
     */
    var showCardMetadata: Boolean
        get() = prefs.getBoolean(KEY_SHOW_CARD_METADATA, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_CARD_METADATA, value).apply()

    /**
     * 元数据里追加地名。默认关 —— 开启后照片的 GPS 坐标会交给系统定位服务解析，
     * 该服务在多数实现下会联网。与"只连你自己 NAS"的承诺冲突，所以必须显式打开。
     */
    /**
     * 用 commit() 而不是 apply()：实测用户打开开关后立刻杀掉应用（或应用被系统回收），
     * 异步落盘可能还没写下去，重开就变回关闭 —— 对一个"我明明打开了"的开关这是最坏的观感。
     */
    var showCardLocation: Boolean
        get() = prefs.getBoolean(KEY_SHOW_CARD_LOCATION, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_CARD_LOCATION, value).commit()
        }

    /**
     * 已经为"读视频"问过一次权限了吗。
     *
     * 从旧版本升级上来的用户照片权限早就有，视频权限却从来没被问过 ——
     * `MediaStore.Video` 会安静地返回 0 行，表现就是「视频」永远是空的。
     * 只问一次：永久拒绝之后再弹就是骚扰，改为在界面上说明。
     */
    var videoPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_VIDEO_PERMISSION_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_VIDEO_PERMISSION_ASKED, value).apply()

    /**
     * 已经为"读取照片位置"（ACCESS_MEDIA_LOCATION）问过一次权限了吗。
     *
     * 用户把「元数据里显示地点」打开却一直不出地名，最常见的原因就是缺这条权限 ——
     * 系统会把所有照片的 GPS 抹成 0。同样只问一次，被拒绝后就靠设置页那行橙色提示兜底。
     */
    var mediaLocationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_PERMISSION_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCATION_PERMISSION_ASKED, value).apply()

    /**
     * 已经为"发通知"（POST_NOTIFICATIONS）问过一次权限了吗。
     *
     * 系统对「从没问过」和「永久拒绝」都返回 shouldShowRationale=false，
     * 没有这一位就分不开两者，只能一律 launch —— 永久拒绝时那一声不响就是 r243 的报障。
     */
    var notificationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATION_PERMISSION_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATION_PERMISSION_ASKED, value).apply()

    /**
     * Show Live photo badges
     */
    var showMotionBadges: Boolean
        get() = prefs.getBoolean(KEY_SHOW_MOTION_BADGES, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_MOTION_BADGES, value).apply()

    /**
     * Play Live photo sound
     */
    var playMotionSound: Boolean
        get() = prefs.getBoolean(KEY_PLAY_MOTION_SOUND, true)
        set(value) = prefs.edit().putBoolean(KEY_PLAY_MOTION_SOUND, value).apply()

    /**
     * Live photo sound volume (0-100)
     */
    var motionSoundVolume: Int
        get() = prefs.getInt(KEY_MOTION_SOUND_VOLUME, 100)
        set(value) = prefs.edit().putInt(KEY_MOTION_SOUND_VOLUME, value.coerceIn(0, 100)).apply()

    /**
     * Global haptic enable
     */
    var hapticEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, value).apply()

    /**
     * Haptic strength (0-100)
     */
    var hapticStrength: Int
        get() = prefs.getInt(KEY_HAPTIC_STRENGTH, 70)
        set(value) = prefs.edit().putInt(KEY_HAPTIC_STRENGTH, value.coerceIn(0, 100)).apply()

    /**
     * Swipe card haptics enable
     */
    var swipeHapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SWIPE_HAPTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SWIPE_HAPTICS_ENABLED, value).apply()

    /**
     * 一组显示的照片数量（默认 15 张）
     */
    var batchSize: Int
        get() = prefs.getInt(KEY_BATCH_SIZE, DEFAULT_BATCH_SIZE)
        set(value) = prefs.edit().putInt(KEY_BATCH_SIZE, value.coerceIn(5, 50)).apply()

    /**
     * 顶部栏显示模式（索引 或 时间）
     */
    var topBarDisplayMode: TopBarDisplayMode
        get() {
            val value = prefs.getString(KEY_TOP_BAR_MODE, TopBarDisplayMode.DATE.name)
            return TopBarDisplayMode.valueOf(value ?: TopBarDisplayMode.DATE.name)
        }
        set(value) {
            prefs.edit().putString(KEY_TOP_BAR_MODE, value.name).apply()
        }

    /**
     * 累计已查看照片数
     */
    var totalReviewedCount: Long
        get() = prefs.getLong(KEY_TOTAL_REVIEWED, 0L)
        set(value) = prefs.edit().putLong(KEY_TOTAL_REVIEWED, value).apply()

    /**
     * 累计已删除照片数 (包括移入回收站)
     */
    var totalDeletedCount: Long
        get() = prefs.getLong(KEY_TOTAL_DELETED, 0L)
        set(value) = prefs.edit().putLong(KEY_TOTAL_DELETED, value).apply()

    /**
     * 推荐模式（随机漫步 / 相似推荐 / 由新到旧 / 由旧到新 / 由大到小 / 由小到大）
     *
     * 切换模式时重置顺序扫库的游标，否则从随机漫步切回来会从中途继续，看起来像"漏了一批"。
     */
    var recommendMode: RecommendMode
        get() {
            val value = prefs.getString(KEY_RECOMMEND_MODE, RecommendMode.RANDOM_WALK.name)
            return RecommendMode.valueOf(value ?: RecommendMode.RANDOM_WALK.name)
        }
        set(value) {
            prefs.edit()
                .putString(KEY_RECOMMEND_MODE, value.name)
                .remove(KEY_SWEEP_CURSOR_KEY)
                .remove(KEY_SWEEP_CURSOR_URI)
                .putBoolean(KEY_SWEEP_DONE, false)
                .apply()
        }

    /**
     * 顺序扫库模式的游标：上一批最后一张的 (键值, URI)。键值是照片时间还是文件大小，取决于当前模式。
     * 只用键值会在并列的那一组上出事（连拍同一秒、同尺寸的一批文件），要么整组跳过要么整组重复，所以必须带第二关键字做全序比较。
     * 第二关键字用 URI 不用 id：照片表与视频表的 _ID 各自自增，混池后同号会撞成同一个游标并漏掉一条。
     */
    var sweepCursorKey: Long
        get() = prefs.getLong(KEY_SWEEP_CURSOR_KEY, -1L)
        set(value) = prefs.edit().putLong(KEY_SWEEP_CURSOR_KEY, value).apply()

    var sweepCursorUri: String
        get() = prefs.getString(KEY_SWEEP_CURSOR_URI, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SWEEP_CURSOR_URI, value).apply()

    /** 整个库过完一遍的标记：让完成页只出现一次，用户点「继续」时再从头开始。 */
    var sweepDone: Boolean
        get() = prefs.getBoolean(KEY_SWEEP_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_SWEEP_DONE, value).apply()

    /**
     * 上次已知的图片数量（用于小组件检测新增照片）
     */
    var lastKnownImageCount: Int
        get() = prefs.getInt(KEY_LAST_KNOWN_IMAGE_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_KNOWN_IMAGE_COUNT, value).apply()

    /**
     * r362：§0.4 #10 克制版周提醒开关——**默认关**（用户 2026-11-10 21:4x 拍板口径）。
     * 只有用户显式打开才有每周一次的打扰资格。
     */
    var weeklyReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_WEEKLY_REMINDER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_WEEKLY_REMINDER_ENABLED, value).apply()

    /** 上次发出周提醒时的滚动周序号（0 = 从未提醒过）。 */
    var weeklyLastNotifiedWeek: Long
        get() = prefs.getLong(KEY_WEEKLY_LAST_NOTIFIED_WEEK, 0L)
        set(value) = prefs.edit().putLong(KEY_WEEKLY_LAST_NOTIFIED_WEEK, value).apply()

    /**
     * 整理进度提醒开关（历史 key 名沿用 fluid_cloud，改名会丢用户已开的状态，故保留 key）。
     * 功能：退出应用后在通知栏显示本批剩余张数。
     */
    var fluidCloudEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLUID_CLOUD_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_FLUID_CLOUD_ENABLED, value).apply()

    /**
     * 未完成的批次剩余数量（用于整理进度提醒）
     */
    var pendingBatchRemaining: Int
        get() = prefs.getInt(KEY_PENDING_BATCH_REMAINING, 0)
        set(value) = prefs.edit().putInt(KEY_PENDING_BATCH_REMAINING, value).apply()

    /**
     * 卡片样式模式（固定 / 自适应）
     */
    var cardStyleMode: CardStyleMode
        get() {
            val value = prefs.getString(KEY_CARD_STYLE_MODE, CardStyleMode.FIXED.name)
            return CardStyleMode.valueOf(value ?: CardStyleMode.FIXED.name)
        }
        set(value) {
            prefs.edit().putString(KEY_CARD_STYLE_MODE, value.name).apply()
        }

    /**
     * 卡片切换样式（切牌 / 摸牌）
     */
    var swipeStyle: SwipeStyle
        get() {
            val value = prefs.getString(KEY_SWIPE_STYLE, SwipeStyle.SHUFFLE.name)
            return try {
                SwipeStyle.valueOf(value ?: SwipeStyle.SHUFFLE.name)
            } catch (e: Exception) {
                android.util.Log.w("AppPreferences", "swipe_style 读取失败回默认: ${e.message}")
                SwipeStyle.SHUFFLE
            }
        }
        set(value) {
            prefs.edit().putString(KEY_SWIPE_STYLE, value.name).apply()
        }

    // ==================== 标签收纳设置 ====================

    /**
     * 标签选择模式（下滑自动选择 / 固定标签点击）
     */
    var tagSelectionMode: TagSelectionMode
        get() {
            val value = prefs.getString(KEY_TAG_SELECTION_MODE, TagSelectionMode.SWIPE_AUTO.name)
            return try {
                TagSelectionMode.valueOf(value ?: TagSelectionMode.SWIPE_AUTO.name)
            } catch (e: Exception) {
                android.util.Log.w("AppPreferences", "tag_selection_mode 读取失败回默认: ${e.message}")
                TagSelectionMode.SWIPE_AUTO
            }
        }
        set(value) {
            prefs.edit().putString(KEY_TAG_SELECTION_MODE, value.name).apply()
        }

    /**
     * 标签切换速度（仅下滑自动选择模式生效）
     * 范围：0.5 ~ 2.0，默认 1.0
     * 数值越大切换越灵敏
     */
    var tagSwitchSpeed: Float
        get() = prefs.getFloat(KEY_TAG_SWITCH_SPEED, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_TAG_SWITCH_SPEED, value.coerceIn(0.5f, 2.0f)).apply()

    /**
     * 每行显示的标签数量（仅下滑自动选择模式生效）
     * 范围：4 ~ 10，默认 7
     */
    var tagsPerRow: Int
        get() = prefs.getInt(KEY_TAGS_PER_ROW, DEFAULT_TAGS_PER_ROW)
        set(value) = prefs.edit().putInt(KEY_TAGS_PER_ROW, value.coerceIn(4, 10)).apply()

    /**
     * 液态玻璃实验室功能开关（Android 13+，AGSL RuntimeShader 起支持）
     * 实验性：默认关闭；开启后走 LiquidGlassColorScheme + 真实折射组件。
     */
    var liquidGlassLabEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIQUID_GLASS_LAB_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_LIQUID_GLASS_LAB_ENABLED, value).apply()

    /**
     * r451 / iOS 27：Liquid Glass 强度 0..100（0 超清、50 系统默认、100 完全着色）。
     * 只影响控件层真玻璃；关掉「液态玻璃主题」时该值不生效但保留，下次开启接着用。
     */
    var liquidGlassIntensity: Int
        get() = prefs.getInt(KEY_LIQUID_GLASS_INTENSITY, 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_LIQUID_GLASS_INTENSITY, value.coerceIn(0, 100)).apply()

    /**
     * 是否已完成引导流程
     * 首次启动时为 false，完成引导后设为 true
     */
    var hasCompletedOnboarding: Boolean
        get() = prefs.getBoolean(KEY_HAS_COMPLETED_ONBOARDING, false)
        set(value) = prefs.edit().putBoolean(KEY_HAS_COMPLETED_ONBOARDING, value).apply()

    /**
     * 是否已确认使用前须知
     * 首次启动时为 false，确认后设为 true，不再弹出
     */
    var hasAcknowledgedDisclaimer: Boolean
        get() = prefs.getBoolean(KEY_HAS_ACKNOWLEDGED_DISCLAIMER, false)
        set(value) = prefs.edit().putBoolean(KEY_HAS_ACKNOWLEDGED_DISCLAIMER, value).apply()

    // ==================== 拖动排序保持 ====================

    /**
     * 拖动排序保持天数
     * 用户拖动排序后，锁定期内保持用户排好的顺序
     * 到期后恢复默认排序（按图集张数倒序）
     * 范围：1 ~ 30 天，默认 7 天
     */
    var manualOrderLockDays: Int
        get() = prefs.getInt(KEY_MANUAL_ORDER_LOCK_DAYS, 7)
        set(value) = prefs.edit().putInt(KEY_MANUAL_ORDER_LOCK_DAYS, value.coerceIn(1, 30)).apply()

    // ==================== 图集标签设置 ====================

    /**
     * 归档后原图删除策略
     */
    var sourceImageDeletionStrategy: SourceImageDeletionStrategy
        get() {
            val value = prefs.getString(KEY_SOURCE_IMAGE_DELETION_STRATEGY, SourceImageDeletionStrategy.ASK_EVERY_TIME.name)
            return try {
                SourceImageDeletionStrategy.valueOf(value ?: SourceImageDeletionStrategy.ASK_EVERY_TIME.name)
            } catch (e: Exception) {
                android.util.Log.w("AppPreferences", "source_deletion_strategy 读取失败回默认: ${e.message}")
                SourceImageDeletionStrategy.ASK_EVERY_TIME
            }
        }
        set(value) {
            prefs.edit().putString(KEY_SOURCE_IMAGE_DELETION_STRATEGY, value.name).apply()
        }

    // ==================== 快捷操作按钮设置 ====================

    /**
     * 快捷操作按钮功能开关
     */
    var quickActionButtonEnabled: Boolean
        get() = prefs.getBoolean(KEY_QUICK_ACTION_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_QUICK_ACTION_ENABLED, value).apply()

    /**
     * 快捷按钮 X 位置（0-1 百分比）
     */
    var quickActionButtonX: Float
        get() = prefs.getFloat(KEY_QUICK_ACTION_BTN_X, 0.70f)
        set(value) = prefs.edit().putFloat(KEY_QUICK_ACTION_BTN_X, value.coerceIn(0f, 1f)).apply()

    /**
     * 快捷按钮 Y 位置（0-1 百分比）
     */
    var quickActionButtonY: Float
        get() = prefs.getFloat(KEY_QUICK_ACTION_BTN_Y, 0.55f)
        set(value) = prefs.edit().putFloat(KEY_QUICK_ACTION_BTN_Y, value.coerceIn(0f, 1f)).apply()

    /**
     * 重置快捷按钮位置为默认值
     */
    fun resetQuickActionButtonPosition() {
        quickActionButtonX = 0.70f
        quickActionButtonY = 0.55f
    }

    // 照片抽取时间戳和冷却天数记录（用于随机漫步模式冷却期逻辑）
    private val pickTimestampsPrefs: SharedPreferences = context.getSharedPreferences(
        PICK_TIMESTAMPS_PREFS_NAME,
        Context.MODE_PRIVATE
    )
    
    // 相似组冷却记录（用于相似推荐模式，独立于随机漫步模式）
    private val similarGroupsPrefs: SharedPreferences = context.getSharedPreferences(
        SIMILAR_GROUPS_PREFS_NAME,
        Context.MODE_PRIVATE
    )
    
    // 图集清理状态记录
    private val albumCleanupPrefs: SharedPreferences = context.getSharedPreferences(
        ALBUM_CLEANUP_PREFS_NAME,
        Context.MODE_PRIVATE
    )

    // r454：已浏览照片集合（左滑 / 下一张 = 翻过去，重置前不再进整理池）。
    // 独立文件，不与 7/12/24 天冷却池混存 —— 否则 r452 的「抽干清冷却重开一轮」
    // 会把看过的照片一起放回来。
    private val seenKeysPrefs: SharedPreferences = context.getSharedPreferences(
        SEEN_KEYS_PREFS_NAME,
        Context.MODE_PRIVATE
    )

    /**
     * 可选的冷却天数（随机分配）- 用于随机漫步模式
     */
    private val cooldownOptions = listOf(7, 12, 24)
    
    /**
     * 相似组冷却天数选项 - 相似模式的冷却期较短
     */
    private val similarGroupCooldownOptions = listOf(3, 5, 7)

    /**
     * 记录照片被抽取的时间，并随机分配冷却天数。
     *
     * 键用 URI 而不是 MediaStore id：照片与视频两张表的 id 会重号，
     * 混池后"刚看过的视频"会让同号照片一起被踢出推荐池，表现为照片莫名消失。
     * 旧的数字后缀条目不会再被查到，等价于冷却期清零 —— 无害。
     */
    fun recordImagePicked(imageKey: String) {
        val randomCooldownDays = cooldownOptions.random()
        pickTimestampsPrefs.edit()
            .putLong("time_$imageKey", System.currentTimeMillis())
            .putInt("days_$imageKey", randomCooldownDays)
            .apply()
    }

    /**
     * r501（P1-5 用户拍板 A）：**在场短戳**——随机漫步批次生成时打 72 分钟短冷却。
     *
     * 语义：这批正在浏览中，防止「再来一组」秒重复；用户没翻到的照片 72 分钟后
     * 自动回池（原来打 7/12/24 天长冷却，没来得及看的照片会不明不白消失 7-24 天）。
     * 翻过的照片由 seen keys（r454）**永久排除**，比任何冷却戳都强，无需在此打长戳。
     */
    fun recordImagesPickedBrief(imageKeys: List<String>) {
        val now = System.currentTimeMillis()
        val editor = pickTimestampsPrefs.edit()
        for (key in imageKeys) {
            editor.putLong("time_$key", now)
            editor.putInt("days_$key", BRIEF_COOLDOWN_DAYS)
        }
        editor.apply()
    }

    /**
     * 获取照片上次被抽取的时间，如果从未被抽取则返回0
     */
    fun getImagePickedTimestamp(imageKey: String): Long {
        return pickTimestampsPrefs.getLong("time_$imageKey", 0L)
    }

    /**
     * 获取照片的冷却天数
     */
    fun getImageCooldownDays(imageKey: String): Int {
        return pickTimestampsPrefs.getInt("days_$imageKey", cooldownOptions.first())
    }

    /**
     * 检查照片是否在冷却期内
     */
    fun isImageInCooldown(imageKey: String): Boolean {
        val pickedTime = getImagePickedTimestamp(imageKey)
        // r501：冷却判定收口到 companion 纯函数（短戳/长戳共用一套时长语义）。
        return pickInCooldown(pickedTime, getImageCooldownDays(imageKey), System.currentTimeMillis())
    }

    /**
     * 清理过期的抽取记录
     * 使用最大冷却期（24天）来判断是否过期
     */
    fun cleanupExpiredPickRecords() {
        val maxCooldownMillis = 24L * 24 * 60 * 60 * 1000 // 24天
        val now = System.currentTimeMillis()
        val editor = pickTimestampsPrefs.edit()
        val keysToRemove = mutableListOf<String>()
        
        pickTimestampsPrefs.all.forEach { (key, value) ->
            if (key.startsWith("time_") && value is Long && now - value > maxCooldownMillis) {
                val imageId = key.removePrefix("time_")
                keysToRemove.add("time_$imageId")
                keysToRemove.add("days_$imageId")
            }
        }
        
        keysToRemove.forEach { editor.remove(it) }
        editor.apply()
    }

    /**
     * 批量获取当前在冷却期内的图片键集合
     * 一次性读取所有记录，避免多次单独读取 SharedPreferences
     *
     * 键是 URI 而不是 MediaStore id：照片表与视频表的 `_ID` 各自自增，
     * 混池后按裸 id 记冷却会让一条视频把同号照片一起"冷却"掉（反之亦然）。
     */
    fun getCooldownImageKeys(): Set<String> {
        val now = System.currentTimeMillis()
        val cooldownKeys = mutableSetOf<String>()

        pickTimestampsPrefs.all.forEach { (key, value) ->
            if (key.startsWith("time_") && value is Long) {
                val imageKey = key.removePrefix("time_")
                val cooldownDays = pickTimestampsPrefs.getInt("days_$imageKey", cooldownOptions.first())
                val cooldownMillis = cooldownDays.toLong() * 24 * 60 * 60 * 1000

                if (now - value < cooldownMillis) {
                    cooldownKeys.add(imageKey)
                }
            }
        }

        return cooldownKeys
    }

    /**
     * 批量记录照片被抽取的时间
     */
    fun recordImagesPicked(imageKeys: List<String>) {
        if (imageKeys.isEmpty()) return
        val editor = pickTimestampsPrefs.edit()
        val now = System.currentTimeMillis()

        imageKeys.forEach { imageKey ->
            val randomCooldownDays = cooldownOptions.random()
            editor.putLong("time_$imageKey", now)
            editor.putInt("days_$imageKey", randomCooldownDays)
        }

        editor.apply()
    }
    
    /**
     * 从冷却池中移除指定的照片
     * 用于切换推荐算法时，将未浏览的照片从冷却池中移除
     * 
     * 注意：使用 commit() 而非 apply() 以确保移除操作在返回前完成，
     * 避免与后续的批次获取产生竞态条件。
     * 
     * @param imageKeys 要移除的照片键（URI）列表
     */
    fun removeImagesFromCooldown(imageKeys: List<String>) {
        if (imageKeys.isEmpty()) return
        val editor = pickTimestampsPrefs.edit()
        
        imageKeys.forEach { imageKey ->
            editor.remove("time_$imageKey")
            editor.remove("days_$imageKey")
        }
        
        // 使用 commit() 同步执行，确保移除完成后再返回
        // 这样后续获取新批次时，这些照片不会被排除
        editor.commit()
    }
    
    /**
     * 清除所有照片冷却记录
     * 
     * 当总照片数量 <= batchSize 时调用，避免少量照片场景下
     * 所有照片都进入冷却池导致无限循环推送同一批照片。
     */
    fun clearAllPickRecords() {
        pickTimestampsPrefs.edit().clear().commit()
    }

    // ── r454 已浏览照片（永久排除，直到手动重置）─────────────────────────
    /** 逐条 boolean 写入，每次左滑只写一项，不做全量 putStringSet（几千条时会卡）。 */
    fun markSeen(imageKey: String) {
        if (imageKey.isBlank()) return
        seenKeysPrefs.edit().putBoolean(imageKey, true).apply()
    }

    /**
     * r831：撤销「已看过」标记 —— 牌堆「撤销上一张」用（TalkBack 自定义动作）。
     *
     * 为什么必须真的删：`markSeen` 写的是独立 prefs 文件，不删的话这张照片会**永久**被排除在整理池外，
     * 界面上却已经回到上一张 —— 用户会以为「撤销了」，实际下次再也见不到它。
     */
    fun unmarkSeen(imageKey: String) {
        if (imageKey.isBlank()) return
        seenKeysPrefs.edit().remove(imageKey).apply()
    }

    fun getSeenKeys(): Set<String> =
        seenKeysPrefs.all.filterValues { it is Boolean }.keys.toSet()

    val seenCount: Int
        get() = seenKeysPrefs.all.count { it.value is Boolean }

    /** 设置页「重置已看过的照片」：清空后这些照片重新进入整理池。 */
    fun clearSeenKeys() {
        seenKeysPrefs.edit().clear().commit()
    }
    
    // ==================== 相似组冷却机制（独立于随机漫步模式）====================
    
    /**
     * 记录相似组已被处理
     * 
     * @param groupId 相似组的唯一标识
     */
    fun recordSimilarGroupProcessed(groupId: String) {
        val randomCooldownDays = similarGroupCooldownOptions.random()
        similarGroupsPrefs.edit()
            .putLong("time_$groupId", System.currentTimeMillis())
            .putInt("days_$groupId", randomCooldownDays)
            .apply()
    }
    
    /**
     * 检查相似组是否在冷却期内
     * 
     * @param groupId 相似组的唯一标识
     * @return true 如果在冷却期内
     */
    fun isSimilarGroupInCooldown(groupId: String): Boolean {
        val processedTime = similarGroupsPrefs.getLong("time_$groupId", 0L)
        if (processedTime == 0L) return false
        
        val cooldownDays = similarGroupsPrefs.getInt("days_$groupId", similarGroupCooldownOptions.first())
        val cooldownMillis = cooldownDays.toLong() * 24 * 60 * 60 * 1000
        return System.currentTimeMillis() - processedTime < cooldownMillis
    }
    
    /**
     * 获取当前在冷却期内的相似组ID集合
     * 
     * @return 冷却中的组ID集合
     */
    fun getSimilarGroupCooldownIds(): Set<String> {
        val now = System.currentTimeMillis()
        val cooldownIds = mutableSetOf<String>()
        
        similarGroupsPrefs.all.forEach { (key, value) ->
            if (key.startsWith("time_") && value is Long) {
                val groupId = key.removePrefix("time_")
                val cooldownDays = similarGroupsPrefs.getInt("days_$groupId", similarGroupCooldownOptions.first())
                val cooldownMillis = cooldownDays.toLong() * 24 * 60 * 60 * 1000
                
                if (now - value < cooldownMillis) {
                    cooldownIds.add(groupId)
                }
            }
        }
        
        return cooldownIds
    }
    
    /**
     * 清理过期的相似组冷却记录
     * 使用最大冷却期（7天）来判断是否过期
     */
    fun cleanupExpiredSimilarGroupRecords() {
        val maxCooldownMillis = 7L * 24 * 60 * 60 * 1000 // 7天
        val now = System.currentTimeMillis()
        val editor = similarGroupsPrefs.edit()
        val keysToRemove = mutableListOf<String>()
        
        similarGroupsPrefs.all.forEach { (key, value) ->
            if (key.startsWith("time_") && value is Long && now - value > maxCooldownMillis) {
                val groupId = key.removePrefix("time_")
                keysToRemove.add("time_$groupId")
                keysToRemove.add("days_$groupId")
            }
        }
        
        keysToRemove.forEach { editor.remove(it) }
        editor.apply()
    }
    
    // ==================== 图集清理模式 ====================
    
    /**
     * 图集清理显示模式（组 / 张）
     */
    var albumCleanupDisplayMode: AlbumCleanupDisplayMode
        get() {
            val value = prefs.getString(KEY_ALBUM_CLEANUP_DISPLAY_MODE, AlbumCleanupDisplayMode.GROUPS.name)
            return try {
                AlbumCleanupDisplayMode.valueOf(value ?: AlbumCleanupDisplayMode.GROUPS.name)
            } catch (e: Exception) {
                android.util.Log.w("AppPreferences", "cleanup_display_mode 读取失败回默认: ${e.message}")
                AlbumCleanupDisplayMode.GROUPS
            }
        }
        set(value) {
            prefs.edit().putString(KEY_ALBUM_CLEANUP_DISPLAY_MODE, value.name).apply()
        }
    
    /**
     * 当前正在清理的图集ID
     * null 表示全局整理模式
     */
    var currentCleanupAlbumId: String?
        get() = prefs.getString(KEY_CURRENT_CLEANUP_ALBUM_ID, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_CURRENT_CLEANUP_ALBUM_ID, value).apply()
            } else {
                prefs.edit().remove(KEY_CURRENT_CLEANUP_ALBUM_ID).apply()
            }
        }
    
    /**
     * 保存图集分析结果
     * 
     * @param albumId 图集ID
     * @param totalGroups 总组数
     * @param groupIds 所有组的ID列表（JSON数组格式）
     */
    fun saveAlbumAnalysisResult(albumId: String, totalGroups: Int, groupIds: List<String>) {
        albumCleanupPrefs.edit()
            .putInt("total_$albumId", totalGroups)
            .putStringSet("groups_$albumId", groupIds.toSet())
            .putLong("analyzed_$albumId", System.currentTimeMillis())
            .apply()
    }
    
    /**
     * 保存图集的总照片数（涉及相似组的照片）
     * 
     * @param albumId 图集ID
     * @param totalImages 总照片数
     */
    fun saveAlbumTotalImages(albumId: String, totalImages: Int) {
        albumCleanupPrefs.edit()
            .putInt("total_images_$albumId", totalImages)
            .apply()
    }
    
    /**
     * 获取图集的总照片数
     * 
     * @param albumId 图集ID
     * @return 总照片数，未分析返回 0
     */
    fun getAlbumTotalImages(albumId: String): Int {
        return albumCleanupPrefs.getInt("total_images_$albumId", 0)
    }
    
    /**
     * 保存组的照片数量
     * 
     * @param albumId 图集ID
     * @param groupId 组ID
     * @param imageCount 照片数量
     */
    fun saveGroupImageCount(albumId: String, groupId: String, imageCount: Int) {
        albumCleanupPrefs.edit()
            .putInt("group_size_${albumId}_$groupId", imageCount)
            .apply()
    }
    
    /**
     * 批量保存组的照片数量
     * 
     * @param albumId 图集ID
     * @param groupImageCounts 组ID到照片数量的映射
     */
    fun saveGroupImageCounts(albumId: String, groupImageCounts: Map<String, Int>) {
        val editor = albumCleanupPrefs.edit()
        groupImageCounts.forEach { (groupId, count) ->
            editor.putInt("group_size_${albumId}_$groupId", count)
        }
        editor.apply()
    }
    
    /**
     * 获取组的照片数量
     * 
     * @param albumId 图集ID
     * @param groupId 组ID
     * @return 照片数量
     */
    fun getGroupImageCount(albumId: String, groupId: String): Int {
        return albumCleanupPrefs.getInt("group_size_${albumId}_$groupId", 0)
    }
    
    /**
     * 获取图集的剩余照片数
     * 
     * @param albumId 图集ID
     * @return 剩余未处理的照片数
     */
    fun getAlbumRemainingImages(albumId: String): Int {
        val groupIds = getAlbumGroupIds(albumId)
        val permanentlyProcessed = getAlbumPermanentlyProcessedGroups(albumId)
        
        // 计算未处理组的照片数之和
        return groupIds
            .filter { it !in permanentlyProcessed }
            .sumOf { groupId -> getGroupImageCount(albumId, groupId) }
    }
    
    /**
     * 获取图集的总组数
     * 
     * @param albumId 图集ID
     * @return 总组数，未分析返回 -1
     */
    fun getAlbumTotalGroups(albumId: String): Int {
        return albumCleanupPrefs.getInt("total_$albumId", -1)
    }
    
    /**
     * 获取图集的所有组ID
     * 
     * @param albumId 图集ID
     * @return 组ID集合
     */
    fun getAlbumGroupIds(albumId: String): Set<String> {
        return albumCleanupPrefs.getStringSet("groups_$albumId", emptySet()) ?: emptySet()
    }
    
    /**
     * 获取图集的已处理组数
     * 
     * @param albumId 图集ID
     * @return 已处理的组数
     */
    fun getAlbumProcessedGroups(albumId: String): Int {
        val groupIds = getAlbumGroupIds(albumId)
        val permanentlyProcessed = getAlbumPermanentlyProcessedGroups(albumId)
        // 使用永久标记计算已处理的组数
        return groupIds.count { it in permanentlyProcessed }
    }
    
    /**
     * 获取图集中已永久处理的组ID集合
     * 
     * @param albumId 图集ID
     * @return 已永久处理的组ID集合
     */
    fun getAlbumPermanentlyProcessedGroups(albumId: String): Set<String> {
        return albumCleanupPrefs.getStringSet("processed_$albumId", emptySet()) ?: emptySet()
    }
    
    /**
     * 永久标记图集中的组为已处理
     * 
     * @param albumId 图集ID
     * @param groupId 组ID
     */
    fun markAlbumGroupPermanentlyProcessed(albumId: String, groupId: String) {
        val processed = getAlbumPermanentlyProcessedGroups(albumId).toMutableSet()
        processed.add(groupId)
        albumCleanupPrefs.edit()
            .putStringSet("processed_$albumId", processed)
            .apply()
    }
    
    /**
     * 批量永久标记图集中的组为已处理
     * 
     * @param albumId 图集ID
     * @param groupIds 组ID列表
     */
    fun markAlbumGroupsPermanentlyProcessed(albumId: String, groupIds: List<String>) {
        val processed = getAlbumPermanentlyProcessedGroups(albumId).toMutableSet()
        processed.addAll(groupIds)
        albumCleanupPrefs.edit()
            .putStringSet("processed_$albumId", processed)
            .apply()
    }
    
    /**
     * 获取图集的剩余组数
     * 
     * @param albumId 图集ID
     * @return 剩余未处理的组数
     */
    fun getAlbumRemainingGroups(albumId: String): Int {
        val total = getAlbumTotalGroups(albumId)
        if (total <= 0) return 0
        return (total - getAlbumProcessedGroups(albumId)).coerceAtLeast(0)
    }
    
    /**
     * 检查图集是否已完成清理
     * 
     * @param albumId 图集ID
     * @return true 如果已完成
     */
    fun isAlbumCleanupCompleted(albumId: String): Boolean {
        val total = getAlbumTotalGroups(albumId)
        if (total <= 0) return false
        return getAlbumRemainingGroups(albumId) == 0
    }
    
    /**
     * 标记图集清理完成
     * 
     * @param albumId 图集ID
     */
    fun markAlbumCleanupCompleted(albumId: String) {
        val completedSet = getCompletedCleanupAlbumIds().toMutableSet()
        completedSet.add(albumId)
        albumCleanupPrefs.edit()
            .putStringSet(KEY_COMPLETED_CLEANUP_ALBUMS, completedSet)
            .apply()
    }
    
    /**
     * 获取已完成清理的图集ID集合
     * 
     * @return 已完成的图集ID集合
     */
    fun getCompletedCleanupAlbumIds(): Set<String> {
        return albumCleanupPrefs.getStringSet(KEY_COMPLETED_CLEANUP_ALBUMS, emptySet()) ?: emptySet()
    }
    
    /**
     * 重置图集的清理状态（用于重新清理）
     * 
     * @param albumId 图集ID
     */
    fun resetAlbumCleanupState(albumId: String) {
        val completedSet = getCompletedCleanupAlbumIds().toMutableSet()
        completedSet.remove(albumId)
        
        albumCleanupPrefs.edit()
            .remove("total_$albumId")
            .remove("groups_$albumId")
            .remove("analyzed_$albumId")
            .remove("processed_$albumId")  // 清除永久处理记录
            .putStringSet(KEY_COMPLETED_CLEANUP_ALBUMS, completedSet)
            .apply()
    }
    
    /**
     * 清除所有图集清理状态
     */
    fun clearAllAlbumCleanupState() {
        albumCleanupPrefs.edit().clear().apply()
        currentCleanupAlbumId = null
    }
    
    // ==================== 图集清理断点续传 ====================
    
    /**
     * 保存图集清理断点
     * 
     * @param albumId 图集ID
     * @param groupIds 当前批次的组ID列表
     * @param currentIndex 当前在批次中的索引位置
     */
    fun saveAlbumCleanupCheckpoint(albumId: String, groupIds: List<String>, currentIndex: Int) {
        albumCleanupPrefs.edit()
            .putStringSet("checkpoint_groups_$albumId", groupIds.toSet())
            .putString("checkpoint_groups_order_$albumId", groupIds.joinToString(","))  // 保持顺序
            .putInt("checkpoint_index_$albumId", currentIndex)
            .putLong("checkpoint_time_$albumId", System.currentTimeMillis())
            .apply()
    }
    
    /**
     * 获取图集清理断点
     * 
     * @param albumId 图集ID
     * @return 断点信息 (组ID列表, 当前索引)，如果没有断点返回 null
     */
    fun getAlbumCleanupCheckpoint(albumId: String): Pair<List<String>, Int>? {
        val groupsOrder = albumCleanupPrefs.getString("checkpoint_groups_order_$albumId", null)
            ?: return null
        val currentIndex = albumCleanupPrefs.getInt("checkpoint_index_$albumId", 0)
        
        // 检查断点是否过期（超过7天）
        val checkpointTime = albumCleanupPrefs.getLong("checkpoint_time_$albumId", 0L)
        val maxAge = 7L * 24 * 60 * 60 * 1000  // 7天
        if (System.currentTimeMillis() - checkpointTime > maxAge) {
            clearAlbumCleanupCheckpoint(albumId)
            return null
        }
        
        val groupIds = groupsOrder.split(",").filter { it.isNotEmpty() }
        if (groupIds.isEmpty()) return null
        
        return Pair(groupIds, currentIndex)
    }
    
    /**
     * 清除图集清理断点
     * 
     * @param albumId 图集ID
     */
    fun clearAlbumCleanupCheckpoint(albumId: String) {
        albumCleanupPrefs.edit()
            .remove("checkpoint_groups_$albumId")
            .remove("checkpoint_groups_order_$albumId")
            .remove("checkpoint_index_$albumId")
            .remove("checkpoint_time_$albumId")
            .apply()
    }
    
    // ==================== 相似组图片 ID 持久化（性能优化）====================
    
    /**
     * 保存单个组的图片 ID 列表
     * 
     * @param albumId 图集ID
     * @param groupId 组ID
     * @param imageIds 组内图片 ID 列表（按顺序）
     */
    fun saveGroupImageKeys(albumId: String, groupId: String, imageKeys: List<String>) {
        albumCleanupPrefs.edit()
            .putString("group_keys_${albumId}_$groupId", imageKeys.joinToString(","))
            .apply()
    }
    
    /**
     * 批量保存多个组的图片 ID 列表
     * 
     * @param albumId 图集ID
     * @param groupImageIds 组ID到图片ID列表的映射
     */
    fun saveGroupsImageKeys(albumId: String, groupImageKeys: Map<String, List<String>>) {
        val editor = albumCleanupPrefs.edit()
        groupImageKeys.forEach { (groupId, imageKeys) ->
            editor.putString("group_keys_${albumId}_$groupId", imageKeys.joinToString(","))
        }
        editor.apply()
    }
    
    /**
     * 获取单个组的图片 ID 列表
     * 
     * @param albumId 图集ID
     * @param groupId 组ID
     * @return 组内图片 ID 列表，如果不存在返回 null
     */
    fun getGroupImageKeys(albumId: String, groupId: String): List<String>? {
        val idsString = albumCleanupPrefs.getString("group_keys_${albumId}_$groupId", null)
            ?: return null
        return idsString.split(",").filter { it.isNotBlank() }
    }
    
    /**
     * 检查图集是否有持久化的分组数据
     * 
     * @param albumId 图集ID
     * @return true 如果有分组数据可以恢复
     */
    fun hasPersistedGroupData(albumId: String): Boolean {
        val groupIds = getAlbumGroupIds(albumId)
        if (groupIds.isEmpty()) return false
        // 检查第一个组是否有图片数据
        val firstGroupId = groupIds.firstOrNull() ?: return false
        return albumCleanupPrefs.contains("group_keys_${albumId}_$firstGroupId")
    }

    // ==================== "其他图集"收纳设置 ====================

    /**
     * 用户手动从"其他图集"中取出的图集名称集合（pinned）
     * 这些图集始终显示在主图集列表中，不会被收纳
     */
    var pinnedAlbumNames: Set<String>
        get() = prefs.getStringSet(KEY_PINNED_ALBUM_NAMES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_PINNED_ALBUM_NAMES, value).apply()

    // ==================== 浏览页视图状态记忆（r506 图库优化②） ====================
    //
    // 四清单/相册/系统相册浏览页的「宫格/列表、列数、按天月年分组」此前是临时状态，
    // 退出重进全部回默认（GRID / 3 列 / 不分组）——用户上一次调好的视图全丢。
    // 全局一套（不分页记）：「上次在浏览页用的视图」语义简单、跨页一致。

    /** 上次浏览页的视图形态（MediaViewMode.name，未知回 GRID）。 */
    var browseViewMode: String
        get() = prefs.getString(KEY_BROWSE_VIEW_MODE, "GRID") ?: "GRID"
        set(value) = prefs.edit().putString(KEY_BROWSE_VIEW_MODE, value).apply()

    /** 上次浏览页的列数（宫格模式）。 */
    var browseColumns: Int
        get() = prefs.getInt(KEY_BROWSE_COLUMNS, 3)
        set(value) = prefs.edit().putInt(KEY_BROWSE_COLUMNS, value).apply()

    /** 上次浏览页的时间分组（GalleryGrouping.Period.name）。 */
    var browseGroupPeriod: String
        get() = prefs.getString(KEY_BROWSE_GROUP_PERIOD, "NONE") ?: "NONE"
        set(value) = prefs.edit().putString(KEY_BROWSE_GROUP_PERIOD, value).apply()

    /** 上次浏览页的排序（CollectionSort.name；r506 三键漏了这一键，退出重进总是回「新→旧」）。 */
    var browseSort: String
        get() = prefs.getString(KEY_BROWSE_SORT, "TIME_NEWEST") ?: "TIME_NEWEST"
        set(value) = prefs.edit().putString(KEY_BROWSE_SORT, value).apply()

    // ==================== 「稍后处理」的原图提醒（P1-2） ====================
    //
    // 原实现只把「用户推迟过的那批源图」放在 MainActivity 的 remember 里 ⇒ 杀进程即丢，
    // 重进图库又弹一次，而弹窗旁边就是不可回头的「删除原图」。这里落盘续命，
    // 行的编解码/过期清理在 SnoozeStore（纯 JVM，可单测）。

    /**
     * 已「稍后处理」的源图记录（`"<uri>\t<millis>"` 一行一条）。
     * 用 commit() 而非 apply()：点完「稍后处理」立刻杀进程是最常见的路径，
     * 异步落盘没写完就等于没记 —— 正是这次要修的那个 bug。
     */
    var snoozedSourceEntries: Set<String>
        get() = prefs.getStringSet(KEY_SNOOZED_SOURCE_ENTRIES, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_SNOOZED_SOURCE_ENTRIES, value.toSet()).commit()
        }

    // ==================== 收藏（r565 收藏夹第一刀） ====================

    /**
     * 用户手选的收藏照片（MediaStore _ID 字符串集）。StringSet 足够——收藏是人为
     * curated 的量级（几十~几百），「几千条逐条写卡」的教训（见清理记录那条）不适用于这里。
     */
    var favoriteImageIds: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITE_IMAGE_IDS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_FAVORITE_IMAGE_IDS, value).apply()

    // ==================== NAS 瓦片封面成功记忆（r505 图库优化①） ====================
    //
    // 候选链串行退让（每条 6-12s 超时）是瓦片灰格几十秒的根因；把**上次真正取到图的
    // 那条路径**记下来，下次第一条就试它——冷缓存秒出图；失效（文件被移走 404）才
    // 退回候选链逐条试。键 = 清单 kind，值 = NAS 路径。

    /** 上次成功取到封面的 NAS 路径；没有记忆返回 null。 */
    fun nasCoverLastHit(kind: String): String? =
        prefs.getString(KEY_NAS_COVER_HIT_PREFIX + kind, null)

    /** 封面取到图时记下这条路径（每次成功都覆盖，永远指向最近一次可用的）。 */
    fun recordNasCoverHit(kind: String, path: String) {
        prefs.edit().putString(KEY_NAS_COVER_HIT_PREFIX + kind, path).apply()
    }

    /**
     * 将图集从"其他图集"中取出（pin）
     */
    fun pinAlbum(name: String) {
        val current = pinnedAlbumNames.toMutableSet()
        current.add(name)
        pinnedAlbumNames = current
    }

    /**
     * 将图集放回"其他图集"中（unpin）
     */
    fun unpinAlbum(name: String) {
        val current = pinnedAlbumNames.toMutableSet()
        current.remove(name)
        pinnedAlbumNames = current
    }

    /**
     * r203：时间日历页「记住上次月份与选择」。
     * 存 "年|月|起日|止日" 一行字符串，编解码与合法性校验都在 `CalendarRangePolicy`，
     * 这里只当普通字符串读写 —— 坏数据由 decode 兜住，不会把偏好文件写坏。
     */
    var calendarSelectionRaw: String?
        get() = prefs.getString(KEY_CALENDAR_SELECTION, null)
        set(value) = prefs.edit().putString(KEY_CALENDAR_SELECTION, value).apply()

    /**
     * r222：月份 Tab 三级下钻选中的时间段（月多选 + 日拖选的并集），**持久化**——
     * 重开 App 恢复，点「全部/清除」清空。存 `y|m|lo|hi;y|m|lo|hi` 一行，
     * 编解码与合法性校验在 `TimePeriod`，这里只当普通字符串读写。
     * 非空即表示整理范围处于 RANGE 多段模式。
     */
    var cleanupPeriodsRaw: String?
        get() = prefs.getString(KEY_CLEANUP_PERIODS, null)
        set(value) = prefs.edit { putString(KEY_CLEANUP_PERIODS, value) }

    companion object {
        private const val PREFS_NAME = "tabula_prefs"
        private const val KEY_CALENDAR_SELECTION = "calendar_range_selection"
        private const val KEY_CLEANUP_PERIODS = "cleanup_periods"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DELETE_CONFIRM = "delete_confirm"
        private const val KEY_SHOW_HDR_BADGES = "show_hdr_badges"
        private const val KEY_RECYCLE_DELETE_MODE = "recycle_delete_mode"
        private const val KEY_RECYCLE_AUTO_EXPIRE = "recycle_auto_expire"
        private const val KEY_SHOW_CARD_METADATA = "show_card_metadata"
        private const val KEY_VIDEO_PERMISSION_ASKED = "video_permission_asked"
        private const val KEY_LOCATION_PERMISSION_ASKED = "location_permission_asked"
        private const val KEY_NOTIFICATION_PERMISSION_ASKED = "notification_permission_asked"
        private const val KEY_SHOW_CARD_LOCATION = "show_card_location"
        private const val KEY_SHOW_MOTION_BADGES = "show_motion_badges"
        private const val KEY_PLAY_MOTION_SOUND = "play_motion_sound"
        private const val KEY_MOTION_SOUND_VOLUME = "motion_sound_volume"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_HAPTIC_STRENGTH = "haptic_strength"
        private const val KEY_SWIPE_HAPTICS_ENABLED = "swipe_haptics_enabled"
        private const val KEY_BATCH_SIZE = "batch_size"
        private const val KEY_TOP_BAR_MODE = "top_bar_mode"
        private const val KEY_TOTAL_REVIEWED = "total_reviewed"
        private const val KEY_TOTAL_DELETED = "total_deleted"
        private const val KEY_RECOMMEND_MODE = "recommend_mode"
        private const val KEY_SWEEP_CURSOR_KEY = "sweep_cursor_key"
        private const val KEY_SWEEP_CURSOR_URI = "sweep_cursor_uri"
        private const val KEY_SWEEP_DONE = "sweep_done"
        private const val KEY_LAST_KNOWN_IMAGE_COUNT = "last_known_image_count"
        private const val KEY_FLUID_CLOUD_ENABLED = "fluid_cloud_enabled"
        private const val KEY_PENDING_BATCH_REMAINING = "pending_batch_remaining"
        private const val KEY_CARD_STYLE_MODE = "card_style_mode"
        private const val KEY_SWIPE_STYLE = "swipe_style"
        private const val KEY_LIQUID_GLASS_LAB_ENABLED = "liquid_glass_lab_enabled"
        private const val KEY_LIQUID_GLASS_INTENSITY = "liquid_glass_intensity"
        private const val KEY_HAS_COMPLETED_ONBOARDING = "has_completed_onboarding"
        private const val KEY_HAS_ACKNOWLEDGED_DISCLAIMER = "has_acknowledged_disclaimer"
        
        // 快捷操作按钮相关
        private const val KEY_QUICK_ACTION_ENABLED = "quick_action_enabled"
        private const val KEY_QUICK_ACTION_BTN_X = "quick_action_btn_x"
        private const val KEY_QUICK_ACTION_BTN_Y = "quick_action_btn_y"
        
        // 标签收纳相关
        private const val KEY_TAG_SELECTION_MODE = "tag_selection_mode"
        private const val KEY_TAG_SWITCH_SPEED = "tag_switch_speed"
        private const val KEY_TAGS_PER_ROW = "tags_per_row"
        
        // 拖动排序保持相关（沿用历史 key 值，避免已装机用户的设置被重置）
        private const val KEY_MANUAL_ORDER_LOCK_DAYS = "smart_sort_lock_days"
        
        // 图集标签设置相关
        private const val KEY_SOURCE_IMAGE_DELETION_STRATEGY = "source_image_deletion_strategy"
        
        // "其他图集"收纳相关
        private const val KEY_PINNED_ALBUM_NAMES = "pinned_album_names"
        private const val KEY_NAS_COVER_HIT_PREFIX = "nas_cover_hit_"
        private const val KEY_BROWSE_VIEW_MODE = "browse_view_mode"
        private const val KEY_BROWSE_COLUMNS = "browse_columns"
        private const val KEY_BROWSE_GROUP_PERIOD = "browse_group_period"
        private const val KEY_BROWSE_SORT = "browse_sort"

        // 收纳阈值常量
        /** 系统图集总数超过此值时启用收纳 */
        const val OTHER_ALBUMS_TRIGGER_THRESHOLD = 30
        /** 图片数 <= 此值的系统图集会被收纳到"其他" */
        const val OTHER_ALBUMS_SMALL_THRESHOLD = 5
        /** 收纳比例上限：如果被收纳的图集超过总数的此比例，则提高 SMALL_THRESHOLD 直到满足 */
        const val OTHER_ALBUMS_MAX_RATIO = 0.80f

        private const val PICK_TIMESTAMPS_PREFS_NAME = "tabula_pick_timestamps"
        /** r501：在场短戳的冷却天数标记（-1 = 72 分钟，见 recordImagesPickedBrief）。 */
        const val BRIEF_COOLDOWN_DAYS = -1
        /** r501：在场短戳的冷却时长（毫秒）。 */
        const val BRIEF_COOLDOWN_MILLIS = 72L * 60 * 1000

        /** r501：冷却判定纯函数（供 AppPreferences 与单测共用，勿在此重复实现）。 */
        fun pickInCooldown(pickedTime: Long, cooldownDays: Int, now: Long): Boolean {
            if (pickedTime == 0L) return false
            val millis = if (cooldownDays == BRIEF_COOLDOWN_DAYS) BRIEF_COOLDOWN_MILLIS
            else cooldownDays.toLong() * 24 * 60 * 60 * 1000
            return now - pickedTime < millis
        }
        private const val SIMILAR_GROUPS_PREFS_NAME = "tabula_similar_groups"
        private const val ALBUM_CLEANUP_PREFS_NAME = "tabula_album_cleanup"
        private const val SEEN_KEYS_PREFS_NAME = "tabula_seen_keys"
        
        // 图集清理相关 KEY
        private const val KEY_CURRENT_CLEANUP_ALBUM_ID = "current_cleanup_album_id"
        private const val KEY_COMPLETED_CLEANUP_ALBUMS = "completed_cleanup_albums"
        private const val KEY_ALBUM_CLEANUP_DISPLAY_MODE = "album_cleanup_display_mode"

        // r362：§0.4 #10 克制版周提醒（默认关；有疑似重复才提醒；一周最多一条）。
        private const val KEY_WEEKLY_REMINDER_ENABLED = "weekly_reminder_enabled"
        private const val KEY_WEEKLY_LAST_NOTIFIED_WEEK = "weekly_last_notified_week"

        // r565（收藏夹第一刀）：用户手选的收藏照片。
        private const val KEY_FAVORITE_IMAGE_IDS = "favorite_image_ids"

        // P1-2：「稍后处理」过的源图（"uri\tts" 一行一条，见 SnoozeStore）。
        private const val KEY_SNOOZED_SOURCE_ENTRIES = "snoozed_source_image_entries"

        const val DEFAULT_BATCH_SIZE = 15
        const val DEFAULT_TAGS_PER_ROW = 7
        val BATCH_SIZE_OPTIONS = listOf(5, 10, 15, 20, 30, 50)
        val TAGS_PER_ROW_OPTIONS = listOf(4, 5, 6, 7, 8, 9, 10)
        val MANUAL_ORDER_LOCK_DAYS_OPTIONS = listOf(1, 3, 5, 7, 14, 30)
        
        @Volatile
        private var instance: AppPreferences? = null
        
        /**
         * 获取单例实例 (用于小组件等后台服务)
         */
        fun getInstance(context: Context): AppPreferences {
            return instance ?: synchronized(this) {
                instance ?: AppPreferences(context.applicationContext).also { instance = it }
            }
        }
    }

}

/**
 * 主题模式枚举
 */
enum class ThemeMode {
    SYSTEM,       // 跟随系统
    LIGHT,        // 浅色
    DARK,         // 深色
    LIQUID_GLASS  // 液态玻璃
}

/**
 * 顶部栏显示模式枚举
 */
enum class TopBarDisplayMode {
    INDEX,    // 显示 x/xx 索引
    DATE      // 显示 2023 Jul 日期
}

/**
 * 推荐模式枚举
 */
enum class RecommendMode {
    RANDOM_WALK,    // 随机漫步 - 真正随机，带冷却期
    SIMILAR,        // 相似推荐 - 优先推荐相似照片
    DATE_DESC,      // 由新到旧 - 按照片时间从新往旧顺序过完整个库
    DATE_ASC,       // 由旧到新 - 按照片时间从旧往新顺序过完整个库
    SIZE_DESC,      // 由大到小 - 按文件占用从大往小顺序过完整个库（腾空间先看最贵的）
    SIZE_ASC        // 由小到大 - 按文件占用从小到大顺序过完整个库
}

/**
 * 卡片样式模式枚举
 */
enum class CardStyleMode {
    FIXED,      // 固定样式 - 3:4 比例，Crop 填充
    ADAPTIVE    // 自适应样式 - 根据图片比例动态调整
}

/**
 * 卡片切换样式枚举
 */
enum class SwipeStyle {
    SHUFFLE,    // 切牌样式 - 左右滑动循环切换，牌插入底部
    DRAW        // 摸牌样式 - 右滑发牌飞出，左滑收牌飞回
}

/**
 * 标签选择模式枚举
 */
enum class TagSelectionMode {
    SWIPE_AUTO,    // 下滑自动选择 - 下滑时标签自动切换，松手归类
    FIXED_TAP,     // 固定标签点击 - 标签固定显示，点击即归类
    LIST_POPUP     // 弹层列表选择 - 下滑弹出图集列表，点击选择
}

/**
 * 图集清理显示模式枚举
 */
enum class AlbumCleanupDisplayMode {
    GROUPS,  // 显示组数：共 X 组 · 剩余 X 组
    PHOTOS   // 显示照片数：共 X 张 · 剩余 X 张
}

/**
 * 归档后原图删除策略枚举
 */
enum class SourceImageDeletionStrategy {
    MANUAL_IN_ALBUMS,  // 老办法：在图库界面手动删除原图
    ASK_EVERY_TIME     // 每次提醒：切换到图库界面时询问是否删除原图
}

/**
 * 记住 AppPreferences 实例
 */
@Composable
fun rememberAppPreferences(): AppPreferences {
    val context = LocalContext.current
    return remember { AppPreferences(context) }
}

