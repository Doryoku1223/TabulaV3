package com.tabula.v3.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.tabula.v3.data.preferences.SourceImageDeletionStrategy
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.components.lqCardColor
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.TabulaColors

/**
 * r603：SettingsScreen 的参数容器（方案 A）。
 *
 * 原来 SettingsScreen 一个函数吃 54 个参数，寄存器直接顶到 235/255；
 * 按语义收进三个 @Immutable 对象后，签名降到 5 个参数，寄存器预算留给函数体。
 * 字段顺序与既有设置页分组一致，新增设置优先加进对应组，别再往函数签名上加参数。
 */
/**
 * r607：二级设置页共用的配色包。
 *
 * 五个 Color 逐项传进 composable 要占 10 个寄存器（Color 是 ULong），
 * 收成一个 @Immutable 对象后只占 1 个引用寄存器 —— ReminderSettingsScreen
 * 的寄存器从 210 降下来的主因之一。构建统一走 [settingsColors]，不要再手写五连。
 */
@Immutable
data class SettingsColors(
    val background: Color,
    val card: Color,
    val text: Color,
    val secondaryText: Color,
    val accent: Color,
)

@Composable
fun settingsColors(isDark: Boolean, accent: Color = TabulaColors.EyeGold): SettingsColors =
    SettingsColors(
        background = LqColor.background(isDark),
        card = lqCardColor(isDark),
        text = LqColor.primaryText(isDark),
        secondaryText = LqColor.secondaryText(),
        accent = accent,
    )

/** r607：「提醒设置」页的开关状态。 */
@Immutable
data class ReminderSettingsState(
    val showDeleteConfirm: Boolean = true,
    val sourceImageDeletionStrategy: SourceImageDeletionStrategy =
        SourceImageDeletionStrategy.MANUAL_IN_ALBUMS,
    val weeklyReminderEnabled: Boolean = false,
)

/** r607：「提醒设置」页的回调包（与 [ReminderSettingsState] 一一对应）。 */
@Immutable
data class ReminderSettingsActions(
    val onShowDeleteConfirmChange: (Boolean) -> Unit = {},
    val onSourceImageDeletionStrategyChange: (SourceImageDeletionStrategy) -> Unit = {},
    val onWeeklyReminderEnabledChange: (Boolean) -> Unit = {},
    val onNavigateBack: () -> Unit = {},
)

@Immutable
data class SettingsDisplayState(
    val imageCount: Int = 0,
    val trashCount: Int = 0,
    val albumCount: Int = 0,
    val showHdrBadges: Boolean = false,
    val showMotionBadges: Boolean = false,
    val playMotionSound: Boolean = false,
    val motionSoundVolume: Int = 100,
    val hapticEnabled: Boolean = true,
    val hapticStrength: Int = 2,
    val swipeHapticsEnabled: Boolean = true,
    val fluidCloudEnabled: Boolean = false,
    val liquidGlassLabEnabled: Boolean = false,
    val tagSelectionMode: TagSelectionMode = TagSelectionMode.SWIPE_AUTO,
    val quickActionEnabled: Boolean = false,
    val excludedAlbumCount: Int = 0,
    val hiddenAlbumCount: Int = 0,
    val seenPhotosCount: Int = 0,
)

@Immutable
data class SettingsIndexState(
    val ocrIndexedCount: Int = 0,
    val ocrIndexableCount: Int = 0,
    val visionIndexedCount: Int = 0,
    val visionIndexableCount: Int = 0,
)

@Immutable
data class SettingsActions(
    val onThemeChange: (ThemeMode) -> Unit = {},
    val onBatchSizeChange: (Int) -> Unit = {},
    val onTopBarModeChange: (TopBarDisplayMode) -> Unit = {},
    val onShowHdrBadgesChange: (Boolean) -> Unit = {},
    val onShowMotionBadgesChange: (Boolean) -> Unit = {},
    val onPlayMotionSoundChange: (Boolean) -> Unit = {},
    val onMotionSoundVolumeChange: (Int) -> Unit = {},
    val onHapticEnabledChange: (Boolean) -> Unit = {},
    val onHapticStrengthChange: (Int) -> Unit = {},
    val onSwipeHapticsEnabledChange: (Boolean) -> Unit = {},
    val onNavigateToAbout: () -> Unit = {},
    val onNavigateBack: () -> Unit = {},
    val onNavigateToStatistics: () -> Unit = {},
    val onNavigateToAlbums: () -> Unit = {},
    /** r661（用户要求）：设置页「照片库」点了进图库（牌堆页的相册模式）。 */
    val onNavigateToGallery: () -> Unit = {},
    /** r661（用户要求）：设置页「回收站」点了直接进回收站页。 */
    val onNavigateToRecycleBin: () -> Unit = {},
    val onRecommendModeChange: () -> Unit = {},
    val onFluidCloudEnabledChange: (Boolean) -> Unit = {},
    val onNavigateToVibrationSound: () -> Unit = {},
    val onNavigateToDisplaySettings: () -> Unit = {},
    val onNavigateToOcrIndex: () -> Unit = {},
    val onLiquidGlassLabEnabledChange: (Boolean) -> Unit = {},
    val onNavigateToTagOrganize: () -> Unit = {},
    val onQuickActionEnabledChange: (Boolean) -> Unit = {},
    val onResetButtonPosition: () -> Unit = {},
    val onNavigateToSupport: () -> Unit = {},
    val onNavigateToReminderSettings: () -> Unit = {},
    val onNavigateToHiddenAlbums: () -> Unit = {},
    val onNavigateToNasSync: () -> Unit = {},
    val onNavigateToPrivacyPolicy: () -> Unit = {},
    val onNavigateToTutorial: () -> Unit = {},
    val onNavigateToOnboarding: () -> Unit = {},
    val onResetSeenPhotos: () -> Unit = {},
)
