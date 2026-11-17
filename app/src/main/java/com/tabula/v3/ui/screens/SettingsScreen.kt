package com.tabula.v3.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Widgets
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.Manifest
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.permission.NotificationPermissionPolicy
import com.tabula.v3.ui.util.findActivity
import android.util.Log
import android.widget.Toast
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.widget.TabulaWidgetProvider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.tabula.v3.ui.components.JustifiedNoteText
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.tabula.v3.BuildConfig
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.CardStyleMode
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.SourceImageDeletionStrategy
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.components.GlassBottomSheet
import com.tabula.v3.ui.components.GlassDivider
import androidx.compose.ui.draw.shadow
import com.tabula.v3.ui.components.lqGlassChipColor
import com.tabula.v3.ui.components.LocalGroupPressSource
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.components.lqGlassChip
import com.tabula.v3.ui.components.lqGlassSwitchColors
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.components.LqConfirmDialog
import com.tabula.v3.ui.components.LocalLiquidGlassIntensity
import com.tabula.v3.ui.components.LocalGlassIntensityChange
import com.tabula.v3.ui.components.liquidGlassBackdrop
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import androidx.compose.ui.graphics.Brush
import kotlin.math.roundToInt
import com.tabula.v3.ui.theme.LqColor

/**
 * 设置屏幕 - 极简主义设计风格
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun SettingsScreen(
    preferences: AppPreferences,
    imageCount: Int,
    trashCount: Int,
    onThemeChange: (ThemeMode) -> Unit,
    onBatchSizeChange: (Int) -> Unit,
    onTopBarModeChange: (TopBarDisplayMode) -> Unit,
    showHdrBadges: Boolean,
    showMotionBadges: Boolean,
    playMotionSound: Boolean,
    motionSoundVolume: Int,
    hapticEnabled: Boolean,
    hapticStrength: Int,
    swipeHapticsEnabled: Boolean,
    onShowHdrBadgesChange: (Boolean) -> Unit,
    onShowMotionBadgesChange: (Boolean) -> Unit,
    onPlayMotionSoundChange: (Boolean) -> Unit,
    onMotionSoundVolumeChange: (Int) -> Unit,
    onHapticEnabledChange: (Boolean) -> Unit,
    onHapticStrengthChange: (Int) -> Unit,
    onSwipeHapticsEnabledChange: (Boolean) -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateBack: () -> Unit,
    // r555：带默认值的参数统一排在无默认之后（Compose 参数顺序规则，r555 lint 报错真修）。
    albumCount: Int = 0,
    onNavigateToStatistics: () -> Unit = {},
    onNavigateToAlbums: () -> Unit = {},
    onRecommendModeChange: () -> Unit = {},  // 推荐模式变更后通知主页刷新
    fluidCloudEnabled: Boolean = false,
    onFluidCloudEnabledChange: (Boolean) -> Unit = {},
    onNavigateToVibrationSound: () -> Unit = {},
    onNavigateToDisplaySettings: () -> Unit = {},
    // r551：文字索引（照片 OCR）进度与本页入口；r555 起覆盖全部照片，不再限于截图。
    onNavigateToOcrIndex: () -> Unit = {},
    ocrIndexedCount: Int = 0,
    ocrIndexableCount: Int = 0,
    // r558：场景/物品识别（ML Kit 图像标签）进度。
    visionIndexedCount: Int = 0,
    visionIndexableCount: Int = 0,
    // r595：液态玻璃从实验室迁到「外观与显示」，实验性改用行内徽标标注。
    liquidGlassLabEnabled: Boolean = false,
    onLiquidGlassLabEnabledChange: (Boolean) -> Unit = {},
    // r595：标签收纳从实验室迁到「整理与手势」，内容较多收进独立子页。
    tagSelectionMode: TagSelectionMode = TagSelectionMode.SWIPE_AUTO,
    onNavigateToTagOrganize: () -> Unit = {},
    // r595：快捷操作从「显示设置」上移到「整理与手势」（它不是显示相关）。
    quickActionEnabled: Boolean = false,
    onQuickActionEnabledChange: (Boolean) -> Unit = {},
    onResetButtonPosition: () -> Unit = {},
    onNavigateToSupport: () -> Unit = {},
    onNavigateToReminderSettings: () -> Unit = {},
    excludedAlbumCount: Int = 0,  // 已屏蔽图集数量
    hiddenAlbumCount: Int = 0,    // 已隐藏图集数量
    onNavigateToHiddenAlbums: () -> Unit = {},  // 导航到隐藏与屏蔽图集管理
    onNavigateToNasSync: () -> Unit = {},  // 导航到 NAS 双向删除同步
    onNavigateToPrivacyPolicy: () -> Unit = {},  // 导航到隐私政策
    onNavigateToTutorial: () -> Unit = {},  // 导航到使用教程
    onNavigateToOnboarding: () -> Unit = {},  // 重新走一遍引导/个性化/须知（不重置任何偏好）
    // r454：已浏览照片数量与重置入口（左滑过的照片直到重置前不再进整理池）。
    seenPhotosCount: Int = 0,
    onResetSeenPhotos: () -> Unit = {},
    scrollState: ScrollState? = null  // 外部传入的滚动状态，用于保持导航返回时的位置
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    // r454：重置确认走全 App 唯一的 LqConfirmDialog；数量随参数变化刷新，重置后立刻归零。
    var showResetSeenDialog by remember { mutableStateOf(false) }
    // r595：桌面小组件从实验室迁入根页，引导弹窗状态跟着上来。
    var showWidgetGuideSheet by remember { mutableStateOf(false) }
    // r382/r595：流体云靠前台通知触发，Android 13+ 没 POST_NOTIFICATIONS 会被系统丢掉，
    // 开关看着像「打开了没作用」。开启时顺手申请一次（从实验室页搬过来）。
    val fluidCloudPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "未授予通知权限，流体云无法显示", Toast.LENGTH_SHORT).show()
        }
    }
    var seenCountShown by remember(seenPhotosCount) { mutableIntStateOf(seenPhotosCount) }
    
    // 主题色配置 - 根据主题类型调整
    // 液态玻璃主题使用纯白/纯黑背景，只有卡片有玻璃效果
    val backgroundColor = when {
        isDarkTheme -> Color.Black
        else -> Color(0xFFF2F2F7) // iOS 风格背景灰
    }
    val cardColor = when {
        isLiquidGlass -> TabulaColors.LiquidGlass.GlassSurface
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val textColor = when {
        // 液态玻璃深色档下底色是深色渐变，必须用白字，否则黑字糊在深色玻璃上。
        isLiquidGlass -> if (isDarkTheme) Color.White else Color.Black
        isDarkTheme -> Color.White
        else -> Color.Black
    }
    // r276/#85：深色不再自留 8E8E93 档（对黑背景 4.6:1 不达小字 AA），并入 LqColor.secondaryText —— 浅色零变化。
    val secondaryTextColor = if (isLiquidGlass) {
        if (isDarkTheme) Color(0xFFD0D0D0) else TabulaColors.LiquidGlass.TextSecondary
    } else {
        LqColor.secondaryText()
    }
    
    // 品牌强调色
    val accentColor = TabulaColors.EyeGold
    
    // 当前设置状态
    var currentTheme by remember { mutableStateOf(preferences.themeMode) }
    var currentTopBarMode by remember { mutableStateOf(preferences.topBarDisplayMode) }
    var currentRecommendMode by remember { mutableStateOf(preferences.recommendMode) }

    // 底栏状态
    var showThemeSheet by remember { mutableStateOf(false) }
    var showTopBarModeSheet by remember { mutableStateOf(false) }
    var showRecommendModeSheet by remember { mutableStateOf(false) }

    // r343：通知权限常驻入口（销 r243 遗留 —— 原来只有重复清单细条上一枚「开启通知」，算完就没了）。
    // 与下面显示设置页的 locationPermissionGranted 同一套：授权可能在系统设置里被改，回前台重查。
    val notificationEntryVisible = NotificationPermissionPolicy.entryVisible(Build.VERSION.SDK_INT)
    var notifyGranted by remember { mutableStateOf(NasNotifier.canNotify(context)) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { notifyGranted = NasNotifier.canNotify(context) }
    val notificationLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(notificationLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifyGranted = NasNotifier.canNotify(context)
            }
        }
        notificationLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { notificationLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openNotificationPermission() {
        val rationale = context.findActivity()
            ?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) ?: false
        when (
            NotificationPermissionPolicy.actionFor(
                granted = notifyGranted,
                askedBefore = preferences.notificationPermissionAsked,
                shouldShowRationale = rationale
            )
        ) {
            NotificationPermissionPolicy.Action.REQUEST_DIALOG -> {
                preferences.notificationPermissionAsked = true
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            NotificationPermissionPolicy.Action.SYSTEM_SETTINGS -> context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }

    Column(
            modifier = Modifier
                .fillMaxSize()
                // r387：自己铺不透明渐变，不能让底下的牌堆透上来（双重曝光）。
                .settingsScreenBackground(isDarkTheme, backgroundColor)
                .statusBarsPadding()
                // navigationBarsPadding 移到滚动内容底部，实现沉浸式效果
        ) {
            // ========== 顶部标题栏 ==========
            // 与回收站 / 整理范围 / 相册页同一套：56dp 行高、返回箭头 + 左对齐标题。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = textColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "设置",
                    color = textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            // ========== 内容滚动区 ==========
            // 使用外部传入的滚动状态（如果有），否则使用本地状态
            val effectiveScrollState = scrollState ?: rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(effectiveScrollState)
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))

            // ========== 搜索（r596：逐行匹配） ==========
            // r595：设置页重组（用户 2026-11-17 拍板：把实验室提出来 + 按推荐方案重排 + iOS 27 风格）。
            // 分组口径＝「你在改什么」，不按模块切；每组 3–5 行，最长的一组不超过 5 行。
            // 实验室不复存在：液态玻璃 / 标签收纳 / 模拟流体云 / 桌面小组件各有归处，
            // 真正实验性的只在行内打「实验」徽标，不再整页罩一句「可能不稳定」。
            //
            // r596（用户 2026-11-17「把逐行搜索补上」）：行是数据（SettingsRowSpec），
            // 先按查询词筛行再渲染，分隔线由 SettingsRows 按可见行生成 —— 见 SettingsRowSearch.kt。
            var query by remember { mutableStateOf("") }

            SettingsSearchField(
                query = query,
                onQueryChange = { query = it },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                isDarkTheme = isDarkTheme
            )

            // r596：搜索框 → 第一个分组标题之间 28dp，与其他「上一块 → 下一个标题」同口径。
            // 原来两者贴着（0dp），「外观与显示」看起来像搜索框的附属标签。
            Spacer(modifier = Modifier.height(28.dp))

            // ========== 1 外观与显示 ==========
            val appearanceRows = buildList {
                add(SettingsRowSpec("主题模式", listOf("主题", "深色", "浅色", "跟随系统", "外观", "夜间")) {
                    SettingsItem(
                        icon = Icons.Outlined.DarkMode,
                        iconTint = Color(0xFF5E5CE6), // Indigo
                        title = "主题模式",
                        value = when (currentTheme) {
                            ThemeMode.SYSTEM -> "跟随系统"
                            ThemeMode.LIGHT -> "浅色"
                            ThemeMode.DARK -> "深色"
                            ThemeMode.LIQUID_GLASS -> "跟随系统" // 旧值降级，实际由「液态玻璃」开关控制
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            showThemeSheet = true
                        }
                    )
                })
                add(SettingsRowSpec("顶部显示", listOf("顶栏", "索引", "日期", "状态栏")) {
                    SettingsItem(
                        icon = Icons.Outlined.TextFormat,
                        iconTint = Color(0xFFFF9F0A), // Orange
                        title = "顶部显示",
                        value = when (currentTopBarMode) {
                            TopBarDisplayMode.INDEX -> "索引"
                            TopBarDisplayMode.DATE -> "日期"
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            showTopBarModeSheet = true
                        }
                    )
                })
                add(SettingsRowSpec("显示设置", listOf("网格", "列数", "缩略图", "图片大小")) {
                    SettingsItem(
                        icon = Icons.Outlined.Tune,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = "显示设置",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToDisplaySettings()
                        }
                    )
                })
                // r595：从「实验室」迁入。液态玻璃确实是实验性的（Android 13+ AGSL），
                // 所以行内打「实验」徽标、低版本置灰，而不是整页劝退。
                // r596：强度滑杆是这一行的**附属内容**，必须跟着行一起筛走，不能留在原地。
                add(SettingsRowSpec("液态玻璃", listOf("玻璃", "模糊", "强度", "透明", "实验")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.Science,
                        iconTint = Color(0xFF667EEA), // 靛蓝紫
                        title = "液态玻璃",
                        badge = "实验",
                        textColor = textColor,
                        checked = liquidGlassLabEnabled,
                        onCheckedChange = { enabled ->
                            HapticFeedback.lightTap(context)
                            if (enabled && Build.VERSION.SDK_INT < 33) {
                                Toast.makeText(context, "需要 Android 13 及以上", Toast.LENGTH_SHORT).show()
                            } else {
                                onLiquidGlassLabEnabledChange(enabled)
                            }
                        },
                        enabled = true
                    )

                    if (liquidGlassLabEnabled) {
                        val glassIntensity = LocalLiquidGlassIntensity.current
                        val onGlassIntensityChange = LocalGlassIntensityChange.current
                        val intensityLabel = when {
                            glassIntensity <= 20 -> "超清"
                            glassIntensity >= 80 -> "完全着色"
                            else -> "默认"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 2.dp, bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("玻璃强度", style = MaterialTheme.typography.bodyMedium, color = textColor)
                                Text(
                                    "$intensityLabel · $glassIntensity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            StyledSlider(
                                value = glassIntensity,
                                enabled = true,
                                activeColor = Color(0xFF667EEA),
                                inactiveColor = secondaryTextColor.copy(alpha = 0.25f),
                                onValueChange = onGlassIntensityChange
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "超清",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                                Text(
                                    "完全着色",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                })
                // r595：从「实验室」迁入。小组件是桌面呈现，与主题/顶部显示同类。
                add(SettingsRowSpec("桌面小组件", listOf("小组件", "桌面", "待整理", "widget")) {
                    val appWidgetManager = AppWidgetManager.getInstance(context)
                    val widgetComponent = ComponentName(context, TabulaWidgetProvider::class.java)
                    val widgetIds = appWidgetManager.getAppWidgetIds(widgetComponent)
                    val isWidgetAdded = widgetIds.isNotEmpty()
                    SettingsItem(
                        icon = Icons.Outlined.Widgets,
                        iconTint = Color(0xFF30D158), // Green
                        title = "桌面小组件",
                        value = if (isWidgetAdded) "已添加 (${widgetIds.size})" else "去添加",
                        textColor = textColor,
                        secondaryTextColor = if (isWidgetAdded) Color(0xFF30D158) else secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            if (isWidgetAdded) {
                                Toast.makeText(context, "小组件已添加到桌面", Toast.LENGTH_SHORT).show()
                            } else {
                                showWidgetGuideSheet = true
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp)
                    ) {
                        JustifiedNoteText(
                            text = "在桌面添加小组件，快速查看待整理照片数量。",
                            color = secondaryTextColor.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                })
            }.matching(query, "外观与显示", "显示")

            if (appearanceRows.isNotEmpty()) {
                SectionHeader("外观与显示", textColor)
                SettingsGroup(cardColor) { SettingsRows(appearanceRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(28.dp))
            }

            // ========== 2 整理与手势 ==========
            val gestureRows = buildList {
                // r595：从「实验室」迁入。牌堆核心交互，不是实验功能。
                add(SettingsRowSpec("标签收纳", listOf("标签", "下滑", "弹层", "牌堆", "收纳")) {
                    SettingsItem(
                        icon = Icons.Outlined.SwipeRight,
                        iconTint = Color(0xFF5E5CE6), // Indigo
                        title = "标签收纳",
                        value = when (tagSelectionMode) {
                            TagSelectionMode.SWIPE_AUTO -> "下滑自动"
                            TagSelectionMode.FIXED_TAP -> "固定点击"
                            TagSelectionMode.LIST_POPUP -> "弹层列表"
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToTagOrganize()
                        }
                    )
                })
                add(SettingsRowSpec("快捷操作按钮", listOf("快捷", "按钮", "上一张", "下一张", "长按", "拖动")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.TouchApp,
                        iconTint = Color(0xFF30D158), // Green
                        title = "快捷操作按钮",
                        textColor = textColor,
                        checked = quickActionEnabled,
                        onCheckedChange = onQuickActionEnabledChange
                    )

                    if (quickActionEnabled) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp)
                        ) {
                            JustifiedNoteText(
                                text = "浏览照片时显示快捷按钮，左侧上一张、右侧下一张，长按可拖动调整位置。",
                                color = secondaryTextColor.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                })
                // r596：只有快捷按钮开着时这一行才存在。原先靠手写 Divider 兜住，
                // 现在由 SettingsRows 按可见行生成分隔线，筛走也不会留悬空线。
                if (quickActionEnabled) {
                    add(SettingsRowSpec("重置按钮位置", listOf("重置", "位置", "按钮", "拖动")) {
                        SettingsItem(
                            icon = Icons.Outlined.Refresh,
                            iconTint = Color(0xFFFF9F0A), // Orange
                            title = "重置按钮位置",
                            value = "",
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = {
                                HapticFeedback.lightTap(context)
                                onResetButtonPosition()
                                Toast.makeText(context, "按钮位置已重置", Toast.LENGTH_SHORT).show()
                            }
                        )
                    })
                }
                add(SettingsRowSpec("振动与声音", listOf("振动", "声音", "静音", "触感", "音效")) {
                    SettingsItem(
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        iconTint = Color(0xFF64D2FF), // Light Blue
                        title = "振动与声音",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToVibrationSound()
                        }
                    )
                })
                add(SettingsRowSpec("图集标签管理", listOf("图集", "标签", "隐藏", "排除", "相册")) {
                    SettingsItem(
                        icon = Icons.Outlined.VisibilityOff,
                        iconTint = Color(0xFFFF9500), // Orange-yellow
                        title = "图集标签管理",
                        value = run {
                            val total = hiddenAlbumCount + excludedAlbumCount
                            if (total > 0) "$total 个图集" else ""
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToHiddenAlbums()
                        }
                    )
                })
            }.matching(query, "整理与手势")

            if (gestureRows.isNotEmpty()) {
                SectionHeader("整理与手势", textColor)
                SettingsGroup(cardColor) { SettingsRows(gestureRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(28.dp))
            }

            // ========== 3 搜索与索引 ==========
            val indexRows = buildList {
                add(SettingsRowSpec("本地索引", listOf("索引", "文字", "场景", "识别", "OCR", "搜索")) {
                    SettingsItem(
                        icon = Icons.Outlined.TextFormat,
                        iconTint = Color(0xFF5E5CE6), // Indigo
                        title = "本地索引",
                        // r584：长文案会把标题挤出屏幕，只给百分比短格式。
                        value = when {
                            ocrIndexableCount <= 0 && visionIndexableCount <= 0 -> "未建立"
                            ocrIndexedCount >= ocrIndexableCount &&
                                visionIndexedCount >= visionIndexableCount &&
                                ocrIndexableCount > 0 -> "文字 · 场景 已完成"
                            else -> "文字 ${ocrIndexedCount * 100 / ocrIndexableCount.coerceAtLeast(1)}%" +
                                " · 场景 ${visionIndexedCount * 100 / visionIndexableCount.coerceAtLeast(1)}%"
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToOcrIndex()
                        }
                    )
                })
                add(SettingsRowSpec("推荐模式", listOf("推荐", "随机", "漫步", "相似", "排序", "新到旧")) {
                    SettingsItem(
                        icon = Icons.Outlined.Shuffle,
                        iconTint = Color(0xFFBF5AF2), // Purple
                        title = "推荐模式",
                        value = when (currentRecommendMode) {
                            RecommendMode.RANDOM_WALK -> "随机漫步"
                            RecommendMode.SIMILAR -> "相似推荐"
                            RecommendMode.DATE_DESC -> "由新到旧"
                            RecommendMode.DATE_ASC -> "由旧到新"
                            RecommendMode.SIZE_DESC -> "由大到小"
                            RecommendMode.SIZE_ASC -> "由小到大"
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            showRecommendModeSheet = true
                        }
                    )
                })
                // r455/r595：与推荐模式是同一件事的两面——推荐决定怎么抽，这里决定抽过的不再抽。
                // iOS 27 口径：重置收进这一行（右侧值即入口），不再单列一条重复项。
                add(SettingsRowSpec("已看过的照片", listOf("看过", "已浏览", "重置", "冷却", "排除")) {
                    SettingsItem(
                        icon = Icons.Outlined.Refresh,
                        iconTint = Color(0xFF30D158),
                        title = "已看过的照片",
                        value = "$seenCountShown 张 · 重置",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        showArrow = false,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            showResetSeenDialog = true
                        }
                    )
                })
            }.matching(query, "搜索与索引")

            if (indexRows.isNotEmpty()) {
                SectionHeader("搜索与索引", textColor)
                SettingsGroup(cardColor) { SettingsRows(indexRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(28.dp))
            }

            // ========== 4 备份与提醒 ==========
            val backupRows = buildList {
                add(SettingsRowSpec("NAS 同步", listOf("nas", "同步", "备份", "备份盘", "webdav")) {
                    SettingsItem(
                        icon = Icons.Outlined.Cloud,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = "NAS 同步",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToNasSync()
                        }
                    )
                })
                add(SettingsRowSpec("提醒设置", listOf("提醒", "通知", "每日", "每周")) {
                    SettingsItem(
                        icon = Icons.Outlined.Notifications,
                        iconTint = Color(0xFFFF9F0A), // Orange
                        title = "提醒设置",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToReminderSettings()
                        }
                    )
                })
                if (notificationEntryVisible) {
                    add(SettingsRowSpec("通知权限", listOf("权限", "通知", "状态栏")) {
                        SettingsItem(
                            icon = Icons.Outlined.NotificationsActive,
                            iconTint = if (notifyGranted) Color(0xFF30D158) else Color(0xFFFF453A),
                            title = "通知权限",
                            value = NotificationPermissionPolicy.statusText(notifyGranted),
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = {
                                HapticFeedback.lightTap(context)
                                openNotificationPermission()
                            }
                        )
                    })
                }
                // r595：从「实验室」迁入。它本质是通知能力，紧挨「通知权限」才讲得通。
                add(SettingsRowSpec("模拟流体云", listOf("流体云", "状态栏", "实时", "剩余张数")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.Speed,
                        iconTint = Color(0xFF5E5CE6), // Indigo
                        title = "模拟流体云",
                        textColor = textColor,
                        checked = fluidCloudEnabled,
                        onCheckedChange = { enabled ->
                            onFluidCloudEnabledChange(enabled)
                            if (enabled && Build.VERSION.SDK_INT >= 33 && !NasNotifier.canNotify(context)) {
                                fluidCloudPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp)
                    ) {
                        JustifiedNoteText(
                            text = "整理照片时退出应用，状态栏会显示本批剩余张数（需通知权限，ColorOS 上呈现为流体云）。",
                            color = secondaryTextColor.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                })
            }.matching(query, "备份与提醒", "备份")

            if (backupRows.isNotEmpty()) {
                SectionHeader("备份与提醒", textColor)
                SettingsGroup(cardColor) { SettingsRows(backupRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(28.dp))
            }

            // ========== 5 数据与存储 ==========
            val dataRows = buildList {
                add(SettingsRowSpec("综合统计", listOf("统计", "累计", "整理量", "数字")) {
                    SettingsItem(
                        icon = Icons.Outlined.Analytics,
                        iconTint = Color(0xFFBF5AF2), // Purple
                        title = "综合统计",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToStatistics()
                        }
                    )
                })
                add(SettingsRowSpec("照片库", listOf("照片", "数量", "库", "共")) {
                    SettingsItem(
                        icon = Icons.Outlined.Image,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = "照片库",
                        value = "$imageCount 张",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        showArrow = false,
                        onClick = { }
                    )
                })
                add(SettingsRowSpec("回收站", listOf("回收站", "删除", "清除", "恢复")) {
                    SettingsItem(
                        icon = Icons.Outlined.Delete,
                        iconTint = Color(0xFFFF9F0A), // Orange
                        title = "回收站",
                        value = "$trashCount 项",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        showArrow = false,
                        onClick = { }
                    )
                })
            }.matching(query, "数据与存储", "数据")

            if (dataRows.isNotEmpty()) {
                SectionHeader("数据与存储", textColor)
                SettingsGroup(cardColor) { SettingsRows(dataRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(28.dp))
            }

            // ========== 6 关于与帮助 ==========
            val aboutRows = buildList {
                add(SettingsRowSpec("关于 Tabula", listOf("关于", "版本", "更新", "版本号")) {
                    SettingsItem(
                        icon = Icons.Outlined.Info,
                        iconTint = accentColor,
                        title = "关于 Tabula",
                        value = "v${BuildConfig.VERSION_NAME}",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToAbout()
                        }
                    )
                })
                add(SettingsRowSpec("使用教程", listOf("教程", "怎么用", "帮助", "说明")) {
                    SettingsItem(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        iconTint = Color(0xFF30D158), // Green
                        title = "使用教程",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToTutorial()
                        }
                    )
                })
                add(SettingsRowSpec("重新看引导", listOf("引导", "新手", "重看", "欢迎页")) {
                    SettingsItem(
                        icon = Icons.Outlined.Replay,
                        iconTint = Color(0xFF5E5CE6), // Indigo
                        title = "重新看引导",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToOnboarding()
                        }
                    )
                })
                add(SettingsRowSpec("支持开发者", listOf("支持", "捐赠", "打赏", "开发者")) {
                    SettingsItem(
                        icon = Icons.Outlined.Favorite,
                        iconTint = Color(0xFFFF2D55), // 粉红
                        title = "支持开发者",
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onNavigateToSupport()
                        }
                    )
                })
            }.matching(query, "关于与帮助", "关于")

            if (aboutRows.isNotEmpty()) {
                SectionHeader("关于与帮助", textColor)
                SettingsGroup(cardColor) { SettingsRows(aboutRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(28.dp))
            }

            if (query.isNotBlank()) {
                // r596：逐行匹配后的结果说明。命中 0 行时必须明说「没找到」，
                // 否则用户只看到一页空白，会以为搜索坏了。
                val anyMatch = appearanceRows.isNotEmpty() || gestureRows.isNotEmpty() ||
                    indexRows.isNotEmpty() || backupRows.isNotEmpty() ||
                    dataRows.isNotEmpty() || aboutRows.isNotEmpty()
                JustifiedNoteText(
                    text = if (anyMatch) {
                        "已按逐行匹配筛选：只显示标题或别名命中的设置项。清空搜索框可看全部。"
                    } else {
                        "没有找到匹配的设置项。换个更短的关键词试试，例如「主题」「NAS」「回收站」。"
                    },
                    color = secondaryTextColor.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }

            // r454：重置走全 App 唯一的 LqConfirmDialog（不删照片，仅清空记录）。
            if (showResetSeenDialog) {
                LqConfirmDialog(
                    title = "重置已看过的照片",
                    text = "当前已标记 $seenCountShown 张照片不再进入整理。重置后它们会重新回到整理池；不会删除或还原任何照片。",
                    confirmText = "重置",
                    cancelText = "取消",
                    onConfirm = {
                        seenCountShown = 0
                        onResetSeenPhotos()
                        showResetSeenDialog = false
                    },
                    onDismiss = { showResetSeenDialog = false }
                )
            }

            if (showWidgetGuideSheet) {
                WidgetGuideBottomSheet(
                    onDismiss = { showWidgetGuideSheet = false },
                    containerColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor
                )
            }

            Spacer(modifier = Modifier.height(40.dp))

            // ========== 隐私声明 ==========
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDarkTheme) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = secondaryTextColor.copy(alpha = 0.5f)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "所有数据均在本地处理",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "《隐私政策》",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        HapticFeedback.lightTap(context)
                        onNavigateToPrivacyPolicy()
                    }
                )
            }

            // 底部留出导航栏空间，实现沉浸式效果
            Spacer(modifier = Modifier.height(40.dp).navigationBarsPadding())
        }
    }

    // ========== 各种底栏 (Modals) ==========
        
        // 主题选择
        if (showThemeSheet) {
            CustomBottomSheet(
                title = "选择主题",
                onDismiss = { showThemeSheet = false },
                containerColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme),
                textColor = textColor
            ) {
                OptionItem("跟随系统", currentTheme == ThemeMode.SYSTEM, accentColor, textColor) {
                    val mode = ThemeMode.SYSTEM
                    currentTheme = mode
                    preferences.themeMode = mode
                    onThemeChange(mode)
                    showThemeSheet = false
                }
                OptionItem("浅色模式", currentTheme == ThemeMode.LIGHT, accentColor, textColor) {
                    val mode = ThemeMode.LIGHT
                    currentTheme = mode
                    preferences.themeMode = mode
                    onThemeChange(mode)
                    showThemeSheet = false
                }
                OptionItem("深色模式", currentTheme == ThemeMode.DARK, accentColor, textColor) {
                    val mode = ThemeMode.DARK
                    currentTheme = mode
                    preferences.themeMode = mode
                    onThemeChange(mode)
                    showThemeSheet = false
                }
                // 液态玻璃已移至实验室
            }
        }

        // 顶部显示模式选择
        if (showTopBarModeSheet) {
            CustomBottomSheet(
                title = "顶部显示模式",
                onDismiss = { showTopBarModeSheet = false },
                containerColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme),
                textColor = textColor
            ) {
                OptionItem("索引 (1/15)", currentTopBarMode == TopBarDisplayMode.INDEX, accentColor, textColor) {
                    val mode = TopBarDisplayMode.INDEX
                    currentTopBarMode = mode
                    preferences.topBarDisplayMode = mode
                    onTopBarModeChange(mode)
                    showTopBarModeSheet = false
                }
                OptionItem("日期 (Jan 2026)", currentTopBarMode == TopBarDisplayMode.DATE, accentColor, textColor) {
                    val mode = TopBarDisplayMode.DATE
                    currentTopBarMode = mode
                    preferences.topBarDisplayMode = mode
                    onTopBarModeChange(mode)
                    showTopBarModeSheet = false
                }
            }
        }

        // 推荐模式选择
        if (showRecommendModeSheet) {
            CustomBottomSheet(
                title = "推荐模式",
                onDismiss = { showRecommendModeSheet = false },
                containerColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme),
                textColor = textColor
            ) {
                OptionItem(
                    title = "随机漫步",
                    subtitle = "真正随机抽取，已看过的照片短期内不会再次出现",
                    isSelected = currentRecommendMode == RecommendMode.RANDOM_WALK,
                    accentColor = accentColor,
                    textColor = textColor
                ) {
                    currentRecommendMode = RecommendMode.RANDOM_WALK
                    preferences.recommendMode = RecommendMode.RANDOM_WALK
                    onRecommendModeChange()  // 通知主页刷新
                    showRecommendModeSheet = false
                }
                OptionItem(
                    title = "相似推荐",
                    subtitle = "优先推荐相似照片，帮助清理连拍和重复照片",
                    isSelected = currentRecommendMode == RecommendMode.SIMILAR,
                    accentColor = accentColor,
                    textColor = textColor
                ) {
                    currentRecommendMode = RecommendMode.SIMILAR
                    preferences.recommendMode = RecommendMode.SIMILAR
                    onRecommendModeChange()  // 通知主页刷新
                    showRecommendModeSheet = false
                }
                OptionItem(
                    title = "由新到旧",
                    subtitle = "按照片时间从新往旧一批批过，适合定期清理新增照片",
                    isSelected = currentRecommendMode == RecommendMode.DATE_DESC,
                    accentColor = accentColor,
                    textColor = textColor
                ) {
                    currentRecommendMode = RecommendMode.DATE_DESC
                    preferences.recommendMode = RecommendMode.DATE_DESC
                    onRecommendModeChange()
                    showRecommendModeSheet = false
                }
                OptionItem(
                    title = "由旧到新",
                    subtitle = "按照片时间从旧往新过，先把最久没动的清完",
                    isSelected = currentRecommendMode == RecommendMode.DATE_ASC,
                    accentColor = accentColor,
                    textColor = textColor
                ) {
                    currentRecommendMode = RecommendMode.DATE_ASC
                    preferences.recommendMode = RecommendMode.DATE_ASC
                    onRecommendModeChange()
                    showRecommendModeSheet = false
                }
                OptionItem(
                    title = "由大到小",
                    subtitle = "按文件占用从大往小过，腾空间时先处理最贵的几张",
                    isSelected = currentRecommendMode == RecommendMode.SIZE_DESC,
                    accentColor = accentColor,
                    textColor = textColor
                ) {
                    currentRecommendMode = RecommendMode.SIZE_DESC
                    preferences.recommendMode = RecommendMode.SIZE_DESC
                    onRecommendModeChange()
                    showRecommendModeSheet = false
                }
                OptionItem(
                    title = "由小到大",
                    subtitle = "按文件占用从小到大过，先把零碎的清完",
                    isSelected = currentRecommendMode == RecommendMode.SIZE_ASC,
                    accentColor = accentColor,
                    textColor = textColor
                ) {
                    currentRecommendMode = RecommendMode.SIZE_ASC
                    preferences.recommendMode = RecommendMode.SIZE_ASC
                    onRecommendModeChange()
                    showRecommendModeSheet = false
                }
            }
        }
}


@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun VibrationSoundScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    showMotionBadges: Boolean,
    playMotionSound: Boolean,
    motionSoundVolume: Int,
    hapticEnabled: Boolean,
    hapticStrength: Int,
    swipeHapticsEnabled: Boolean,
    onPlayMotionSoundChange: (Boolean) -> Unit,
    onMotionSoundVolumeChange: (Int) -> Unit,
    onHapticEnabledChange: (Boolean) -> Unit,
    onHapticStrengthChange: (Int) -> Unit,
    onSwipeHapticsEnabledChange: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .settingsScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor)
            .statusBarsPadding()
            // navigationBarsPadding 移到滚动内容底部，实现沉浸式效果
    ) {
        val context = LocalContext.current
        val isDarkTheme = LocalIsDarkTheme.current
        // 顶部栏
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = {
                    HapticFeedback.lightTap(context)
                    onNavigateBack()
                },
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "振动与声音",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = LqFont.Title
                ),
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 使用 rememberSaveable 保存滚动位置
        val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // 声音区域
            SectionHeader("声音", textColor)
            
            SettingsGroup(cardColor) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live 声音开关
                    BeautifulSwitchItem(
                        icon = Icons.Outlined.Movie,
                        iconTint = Color(0xFF30D158),
                        title = "Live 声音",
                        subtitle = "播放动态照片时发出声音",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        checked = playMotionSound,
                        onCheckedChange = onPlayMotionSoundChange,
                        enabled = showMotionBadges
                    )

                    Divider(isDarkTheme)

                    // 音量滑块
                    BeautifulSliderItem(
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        iconTint = Color(0xFF64D2FF),
                        title = "Live 音量",
                        value = motionSoundVolume,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        enabled = showMotionBadges && playMotionSound,
                        accentColor = Color(0xFF64D2FF),
                        onValueChange = onMotionSoundVolumeChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // 振动区域
            SectionHeader("振动", textColor)
            
            SettingsGroup(cardColor) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 启用振动开关
                    BeautifulSwitchItem(
                        icon = Icons.Outlined.Vibration,
                        iconTint = Color(0xFFFF9F0A),
                        title = "启用振动",
                        subtitle = "触觉反馈让操作更有感觉",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        checked = hapticEnabled,
                        onCheckedChange = onHapticEnabledChange
                    )

                    Divider(isDarkTheme)

                    // 振动强度滑块
                    BeautifulSliderItem(
                        icon = Icons.Outlined.Speed,
                        iconTint = Color(0xFFFF9F0A),
                        title = "振动强度",
                        value = hapticStrength,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        enabled = hapticEnabled,
                        accentColor = Color(0xFFFF9F0A),
                        onValueChange = onHapticStrengthChange,
                        previewHaptics = true,
                        previewStep = 5,
                        onPreviewHaptic = { strength -> 
                            // 使用专门的强度预览方法，带节流和最小强度保证
                            HapticFeedback.strengthPreview(context, strength)
                        }
                    )

                    Divider(isDarkTheme)

                    // 滑动卡片振动开关
                    BeautifulSwitchItem(
                        icon = Icons.Outlined.SwipeRight,
                        iconTint = Color(0xFFFF6B35),
                        title = "滑动卡片振动",
                        subtitle = "滑动卡片时产生振动反馈",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        checked = swipeHapticsEnabled,
                        onCheckedChange = onSwipeHapticsEnabledChange,
                        enabled = hapticEnabled
                    )
                }
            }

            // 底部留出导航栏空间，实现沉浸式效果
            Spacer(modifier = Modifier.height(28.dp).navigationBarsPadding())
        }
    }
}

/**
 * 显示设置页面 - 整合每组数量和卡片显示设置
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun DisplaySettingsScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // 每组数量
    batchSize: Int,
    onBatchSizeChange: (Int) -> Unit,
    // 卡片显示
    showHdrBadges: Boolean,
    showMotionBadges: Boolean,
    showCardMetadata: Boolean,
    showCardLocation: Boolean,
    cardStyleMode: CardStyleMode,
    swipeStyle: SwipeStyle,
    onShowHdrBadgesChange: (Boolean) -> Unit,
    onShowMotionBadgesChange: (Boolean) -> Unit,
    onShowCardMetadataChange: (Boolean) -> Unit,
    onShowCardLocationChange: (Boolean) -> Unit,
    onCardStyleModeChange: (CardStyleMode) -> Unit,
    onSwipeStyleChange: (SwipeStyle) -> Unit,
    // r595：快捷操作已迁到「设置 → 整理与手势」，这三个参数连同页面里的分区一起删掉。
    /** 申请「照片位置」权限（ACCESS_MEDIA_LOCATION）；没有它系统会把 EXIF 里的 GPS 抹成 0。 */
    onRequestLocationPermission: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    // 权限可能在系统设置里被改动：每次回到前台重查一次，否则授权后页面还停在"未授予"。
    val lifecycleOwner = LocalLifecycleOwner.current
    var locationPermissionGranted by remember {
        mutableStateOf(com.tabula.v3.data.repository.CardPlaceResolver.hasLocationPermission(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationPermissionGranted =
                    com.tabula.v3.data.repository.CardPlaceResolver.hasLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    // 每组数量选择底栏
    var showBatchSizeSheet by remember { mutableStateOf(false) }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .settingsScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor)
            .statusBarsPadding()
    ) {
        // 顶部栏
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = {
                    HapticFeedback.lightTap(context)
                    onNavigateBack()
                },
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "显示设置",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = LqFont.Title
                ),
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 使用 rememberSaveable 保存滚动位置
        val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // ========== 每组数量 ==========
            SectionHeader("每组数量", textColor)
            SettingsGroup(cardColor) {
                SettingsItem(
                    icon = Icons.Outlined.Numbers,
                    iconTint = Color(0xFF30D158), // Green
                    title = "每组显示数量",
                    value = "$batchSize 张",
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        showBatchSizeSheet = true
                    }
                )
                
                // 说明
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    JustifiedNoteText(
                        text = "每次加载的照片数量，数量越多浏览越连贯，但加载时间可能更长",
                        color = secondaryTextColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== 卡片样式 ==========
            SectionHeader("卡片样式", textColor)
            SettingsGroup(cardColor) {
                CardStyleOptionItem(
                    title = "固定样式",
                    description = "所有卡片统一 3:4 比例",
                    isSelected = cardStyleMode == CardStyleMode.FIXED,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onCardStyleModeChange(CardStyleMode.FIXED)
                    }
                )
                
                Divider(isDarkTheme)
                
                CardStyleOptionItem(
                    title = "自适应样式",
                    description = "根据图片比例动态调整卡片大小",
                    isSelected = cardStyleMode == CardStyleMode.ADAPTIVE,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onCardStyleModeChange(CardStyleMode.ADAPTIVE)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== 切换样式 ==========
            SectionHeader("切换样式", textColor)
            SettingsGroup(cardColor) {
                CardStyleOptionItem(
                    title = "流转模式",
                    description = "左右滑动循环切换，卡片插入底部",
                    isSelected = swipeStyle == SwipeStyle.SHUFFLE,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onSwipeStyleChange(SwipeStyle.SHUFFLE)
                    }
                )
                
                Divider(isDarkTheme)
                
                CardStyleOptionItem(
                    title = "轻掠模式",
                    description = "右滑发牌飞出，左滑收牌飞回",
                    isSelected = swipeStyle == SwipeStyle.DRAW,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onSwipeStyleChange(SwipeStyle.DRAW)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== 标识显示 ==========
            SectionHeader("标识显示", textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.Image,
                    iconTint = LqColor.AccentBlue, // Blue
                    title = "显示 HDR 标识",
                    textColor = textColor,
                    checked = showHdrBadges,
                    onCheckedChange = {
                        HapticFeedback.lightTap(context)
                        onShowHdrBadgesChange(it)
                    }
                )

                Divider(isDarkTheme)

                SettingsSwitchItem(
                    icon = Icons.Outlined.Movie,
                    iconTint = Color(0xFF30D158), // Green
                    title = "显示 Live 照片",
                    textColor = textColor,
                    checked = showMotionBadges,
                    onCheckedChange = {
                        HapticFeedback.lightTap(context)
                        onShowMotionBadgesChange(it)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== 卡片元数据 ==========
            SectionHeader("卡片元数据", textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.Info,
                    iconTint = LqColor.secondaryText(), // Grey
                    title = "显示拍摄时间与相册",
                    textColor = textColor,
                    checked = showCardMetadata,
                    onCheckedChange = {
                        HapticFeedback.lightTap(context)
                        onShowCardMetadataChange(it)
                    }
                )

                JustifiedNoteText(
                    text = "卡片底部两行：拍摄时间 · 地点，以及所在相册 · 大小。数据全部来自本机媒体库与照片 EXIF。",
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 14.dp)
                )

                Divider(isDarkTheme)

                SettingsSwitchItem(
                    icon = Icons.Outlined.LocationOn,
                    iconTint = Color(0xFFFF9500), // Orange
                    title = "元数据里显示地点",
                    textColor = textColor,
                    checked = showCardLocation,
                    onCheckedChange = {
                        HapticFeedback.lightTap(context)
                        // 没有「照片位置」权限时照片照样能看，但 GPS 会被系统抹成 0，
                        // 打开开关也永远没有地名 —— 顺手把授权要了，避免"开了却没用"。
                        if (it && !locationPermissionGranted) onRequestLocationPermission()
                        onShowCardLocationChange(it)
                    }
                )

                // 权限缺失必须显式说明并给出入口：否则用户只会看到"照片明明有位置，就是不显示"。
                if (!locationPermissionGranted) {
                    JustifiedNoteText(
                        text = "未授予「照片位置」权限：Android 会把照片里的 GPS 抹成 0，地点永远不会显示。点此授权。",
                        color = Color(0xFFFF9500),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .padding(start = 64.dp, end = 16.dp, bottom = 8.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                HapticFeedback.lightTap(context)
                                onRequestLocationPermission()
                            }
                    )
                }

                JustifiedNoteText(
                    text = "地点由照片 EXIF 的 GPS 坐标交给系统定位服务解析得到，" +
                        "多数机型下这一步会联网，且解析结果只到城市/区县。默认关闭；" +
                        "关闭时卡片只显示时间、相册与大小，全程不联网。",
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 14.dp)
                )

                // 打开开关却一直不出地名时，"没生效"和"解析失败"在界面上长得一模一样。
                // 这行字给出最近一张照片的真实结论（读不到 GPS / 系统没给地名 / 已解析成什么）。
                val placeOutcome = com.tabula.v3.data.repository.CardPlaceResolver.lastOutcome
                val probeScope = rememberCoroutineScope()
                var probing by remember { mutableStateOf(false) }
                JustifiedNoteText(
                    text = placeOutcome ?: "还没有解析过：打开开关后滑一张卡片，或点下面的按钮立刻测一张。",
                    color = secondaryTextColor.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 4.dp)
                )
                // 手动检测：不依赖开关、也不依赖牌堆当前是哪张。
                // 开关被启动看门狗关掉、或牌堆里恰好没有带 GPS 的照片时，这里也能给出结论。
                Text(
                    text = if (probing) "正在扫描最近 30 张…" else "扫描最近 30 张照片的定位",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = if (probing) secondaryTextColor else LqColor.AccentBlue,
                    modifier = Modifier
                        .padding(start = 64.dp, end = 16.dp, bottom = 14.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !probing) {
                            probing = true
                            probeScope.launch {
                                com.tabula.v3.data.repository.CardPlaceResolver.probeRecentPhotos(context)
                                probing = false
                            }
                        }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // r595：快捷操作已上移到「设置 → 整理与手势」——它不是显示相关设置，
            // 放在「显示设置」里属于历史遗留。这里连同分区一起移走，不留空壳。

            // 底部留出导航栏空间，实现沉浸式效果
            Spacer(modifier = Modifier.height(28.dp).navigationBarsPadding())
        }
    }
    
    // 每组数量选择底栏
    if (showBatchSizeSheet) {
        CustomBottomSheet(
            title = "每组显示数量",
            onDismiss = { showBatchSizeSheet = false },
            containerColor = cardColor,
            textColor = textColor
        ) {
            listOf(5, 10, 15, 20, 30).forEach { size ->
                OptionItem("$size 张", batchSize == size, accentColor, textColor) {
                    onBatchSizeChange(size)
                    showBatchSizeSheet = false
                }
            }
        }
    }
}

/**
 * 卡片样式选项项
 */
@Composable
private fun CardStyleOptionItem(
    title: String,
    description: String,
    isSelected: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
        }
        
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "已选择",
                tint = LqColor.AccentBlue,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

/**
 * r595：标签收纳独立成页（原「实验室 → 标签收纳」）。
 *
 * 它决定的是**牌堆里怎么归类**——核心交互，不是实验功能。原先把三种收纳方式
 * 塞在「实验室」页里、头上压一句「可能不稳定」，等于让用户以为这是不成熟的东西。
 * 现在挂在「设置 → 整理与手势」，页内只留这一件事。
 */
@Composable
fun TagOrganizeScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
    tagSelectionMode: TagSelectionMode = TagSelectionMode.SWIPE_AUTO,
    tagSwitchSpeed: Float = 1.0f,
    tagsPerRow: Int = AppPreferences.DEFAULT_TAGS_PER_ROW,
    onTagSelectionModeChange: (TagSelectionMode) -> Unit = {},
    onTagSwitchSpeedChange: (Float) -> Unit = {},
    onTagsPerRowChange: (Int) -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .settingsScreenBackground(isDarkTheme, backgroundColor)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    HapticFeedback.lightTap(context)
                    onNavigateBack()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "标签收纳",
                color = textColor,
                fontSize = LqFont.Title,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            SectionHeader("收纳方式", textColor)
            SettingsGroup(cardColor) {
                CardStyleOptionItem(
                    title = "下滑自动选择",
                    description = "下滑卡片时标签自动切换，松手归类",
                    isSelected = tagSelectionMode == TagSelectionMode.SWIPE_AUTO,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onTagSelectionModeChange(TagSelectionMode.SWIPE_AUTO)
                    }
                )

                Divider(isDarkTheme)

                CardStyleOptionItem(
                    title = "固定标签点击",
                    description = "标签固定显示在底部，点击即可归类",
                    isSelected = tagSelectionMode == TagSelectionMode.FIXED_TAP,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onTagSelectionModeChange(TagSelectionMode.FIXED_TAP)
                    }
                )

                Divider(isDarkTheme)

                CardStyleOptionItem(
                    title = "弹层列表选择",
                    description = "下滑弹出图集列表，适合大量图集",
                    isSelected = tagSelectionMode == TagSelectionMode.LIST_POPUP,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onTagSelectionModeChange(TagSelectionMode.LIST_POPUP)
                    }
                )
            }

            // 只有「下滑自动选择」才用得到这两个滑块 —— 另外两种方式下它们无处生效，
            // 摆在那儿只会让人以为调了没反应。
            if (tagSelectionMode == TagSelectionMode.SWIPE_AUTO) {
                Spacer(modifier = Modifier.height(20.dp))

                SectionHeader("下滑手感", textColor)
                SettingsGroup(cardColor) {
                    TagSettingSliderItem(
                        title = "切换速度",
                        description = "数值越大，滑动时标签切换越灵敏",
                        value = tagSwitchSpeed,
                        valueRange = 0.5f..2.0f,
                        steps = 5,
                        valueText = String.format(java.util.Locale.US, "%.1fx", tagSwitchSpeed),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onValueChange = onTagSwitchSpeedChange
                    )

                    Divider(isDarkTheme)

                    TagSettingSliderItem(
                        title = "每行标签数",
                        description = "下滑归类时每行显示的标签数量",
                        value = tagsPerRow.toFloat(),
                        valueRange = 4f..10f,
                        steps = 5,
                        valueText = "${tagsPerRow}个",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onValueChange = { onTagsPerRowChange(it.roundToInt()) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp).navigationBarsPadding())
        }
    }
}

/**
 * 小组件添加引导底部弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetGuideBottomSheet(
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    val context = LocalContext.current
    val isColorOSDevice = isColorOS()
    val isDarkTheme = LocalIsDarkTheme.current
    val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
    
    // 液态玻璃模式下使用更不透明的背景
    val effectiveContainerColor = if (isLiquidGlassEnabled) {
        if (isDarkTheme) Color(0xFF1C1C1E).copy(alpha = 0.95f)
        else Color(0xFFF2F2F7).copy(alpha = 0.95f)
    } else {
        containerColor
    }
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = effectiveContainerColor,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            // 标题
            Text(
                text = "添加桌面小组件",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = textColor,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            // ColorOS 设备提示
            if (isColorOSDevice) {
                Text(
                    text = "检测到 ColorOS 系统，建议使用手动添加方式",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF9F0A),
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            // 非 ColorOS 设备显示自动添加按钮
            if (!isColorOSDevice) {
                WidgetGuideButton(
                    title = "自动添加",
                    subtitle = "请求系统添加小组件到桌面",
                    accentColor = accentColor,
                    textColor = textColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        tryRequestPinWidget(context, onDismiss)
                    }
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // 打开小组件选择器
                WidgetGuideButton(
                    title = "打开小组件列表",
                    subtitle = "跳转到系统小组件选择界面",
                    accentColor = Color(0xFF5E5CE6),
                    textColor = textColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        tryOpenWidgetPicker(context, onDismiss)
                    }
                )
                
                Spacer(modifier = Modifier.height(20.dp))
                
                Text(
                    text = "如果以上方式无效，请手动添加：",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            } else {
                Text(
                    text = "请按以下步骤手动添加：",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            
            // 步骤说明 - ColorOS 特定
            val steps = if (isColorOSDevice) {
                listOf(
                    "1. 返回桌面",
                    "2. 双指捏合 或 长按空白区域",
                    "3. 点击底部「卡片」或「小组件」",
                    "4. 搜索或滚动找到「Tabula」",
                    "5. 长按小组件拖动到桌面"
                )
            } else {
                listOf(
                    "1. 返回桌面，长按空白区域",
                    "2. 选择「小组件」或「添加工具」",
                    "3. 找到「Tabula」并添加"
                )
            }
            
            steps.forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 关闭按钮
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.15f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        HapticFeedback.lightTap(context)
                        onDismiss()
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "知道了",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = accentColor
                )
            }
        }
    }
}

/**
 * 引导按钮组件
 */
@Composable
private fun WidgetGuideButton(
    title: String,
    subtitle: String,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.15f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.6f)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * 检测是否是 ColorOS / OPPO / OnePlus / realme 设备
 */
private fun isColorOS(): Boolean {
    return try {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        manufacturer.contains("oppo") || 
        manufacturer.contains("oneplus") || 
        manufacturer.contains("realme") ||
        brand.contains("oppo") || 
        brand.contains("oneplus") || 
        brand.contains("realme")
    } catch (e: Exception) {
        false
    }
}

/**
 * 尝试通过系统 API 请求添加小组件
 */
private fun tryRequestPinWidget(context: android.content.Context, onSuccess: () -> Unit) {
    val tag = "WidgetPin"
    
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        Log.w(tag, "Android 版本低于 8.0，不支持 requestPinAppWidget")
        Toast.makeText(context, "您的系统版本不支持自动添加，请手动添加", Toast.LENGTH_LONG).show()
        return
    }
    
    // ColorOS 设备对 requestPinAppWidget 支持有问题，直接提示手动添加
    if (isColorOS()) {
        Log.w(tag, "检测到 ColorOS 设备，requestPinAppWidget 可能无效")
        Toast.makeText(context, "ColorOS 系统请使用「打开小组件列表」或手动添加", Toast.LENGTH_LONG).show()
        return
    }
    
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val widgetComponent = ComponentName(context, TabulaWidgetProvider::class.java)
    
    Log.d(tag, "检查 requestPinAppWidget 支持状态...")
    Log.d(tag, "isRequestPinAppWidgetSupported: ${appWidgetManager.isRequestPinAppWidgetSupported}")
    Log.d(tag, "设备信息: ${Build.MANUFACTURER} / ${Build.BRAND} / ${Build.MODEL}")
    
    if (appWidgetManager.isRequestPinAppWidgetSupported) {
        try {
            Log.d(tag, "调用 requestPinAppWidget...")
            val success = appWidgetManager.requestPinAppWidget(widgetComponent, null, null)
            Log.d(tag, "requestPinAppWidget 返回: $success")
            
            if (success) {
                Toast.makeText(context, "请在弹出的对话框中确认添加", Toast.LENGTH_LONG).show()
                onSuccess()
            } else {
                Toast.makeText(context, "添加请求失败，请尝试手动添加", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Log.e(tag, "requestPinAppWidget 异常: ${e.message}", e)
            Toast.makeText(context, "添加失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
    } else {
        Log.w(tag, "启动器不支持 requestPinAppWidget")
        Toast.makeText(context, "您的桌面启动器不支持自动添加，请手动添加", Toast.LENGTH_LONG).show()
    }
}

/**
 * 尝试打开系统小组件选择器
 */
private fun tryOpenWidgetPicker(context: android.content.Context, onSuccess: () -> Unit) {
    val tag = "WidgetPicker"
    
    Log.d(tag, "设备信息: ${Build.MANUFACTURER} / ${Build.BRAND} / ${Build.MODEL}")
    
    // 获取默认启动器包名
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
    }
    val defaultLauncher = context.packageManager.resolveActivity(launcherIntent, 0)?.activityInfo?.packageName
    Log.d(tag, "默认启动器: $defaultLauncher")
    
    // 构建 Intent 列表
    val intentsToTry = mutableListOf<Intent>()
    
    // 1. 根据默认启动器动态添加 Intent
    defaultLauncher?.let { launcher ->
        // 常见的小组件选择器 Activity 名称
        val widgetActivities = listOf(
            "$launcher.widget.WidgetContainerActivity",
            "$launcher.widget.WidgetPickerActivity",
            "$launcher.WidgetPicker",
            "$launcher.widget.WidgetsFullSheet",
            "com.android.launcher3.widget.WidgetsFullSheet",
            "com.android.launcher3.WidgetPicker"
        )
        widgetActivities.forEach { activityName ->
            intentsToTry.add(Intent().apply {
                setClassName(launcher, activityName)
            })
        }
    }
    
    // 2. ColorOS / OPPO 特定
    if (isColorOS()) {
        intentsToTry.addAll(listOf(
            // ColorOS 14+ 卡片中心
            Intent().apply {
                setClassName("com.heytap.cardcenter", "com.heytap.cardcenter.ui.CardCenterActivity")
            },
            Intent().apply {
                setClassName("com.heytap.cardcenter", "com.heytap.cardcenter.MainActivity")
            },
            // OPPO Launcher
            Intent().apply {
                setClassName("com.oppo.launcher", "com.oppo.launcher.widget.WidgetContainerActivity")
            },
            Intent().apply {
                setClassName("com.oppo.launcher", "com.oppo.launcher.WidgetPicker")
            },
            // com.android.launcher（ColorOS 定制）
            Intent().apply {
                setClassName("com.android.launcher", "com.android.launcher.widget.WidgetContainerActivity")
            },
            Intent().apply {
                setClassName("com.android.launcher", "com.android.launcher.widget.WidgetPickerActivity")
            },
            Intent().apply {
                setClassName("com.android.launcher", "com.android.launcher.WidgetPicker")
            },
            Intent().apply {
                setClassName("com.android.launcher", "com.oppo.launcher.widget.WidgetContainerActivity")
            }
        ))
    }
    
    // 3. 其他厂商启动器
    intentsToTry.addAll(listOf(
        // MIUI
        Intent().apply {
            setClassName("com.miui.home", "com.miui.home.launcher.widget.WidgetPickerActivity")
        },
        // 华为 EMUI / HarmonyOS
        Intent().apply {
            setClassName("com.huawei.android.launcher", "com.huawei.android.launcher.widgetmanager.WidgetManagerActivity")
        },
        // 三星 One UI
        Intent().apply {
            setClassName("com.sec.android.app.launcher", "com.android.launcher3.widget.WidgetsFullSheet")
        },
        // Pixel Launcher
        Intent().apply {
            setClassName("com.google.android.apps.nexuslauncher", "com.android.launcher3.widget.WidgetsFullSheet")
        },
        // 通用 AOSP Launcher3
        Intent().apply {
            setClassName("com.android.launcher3", "com.android.launcher3.widget.WidgetsFullSheet")
        }
    ))
    
    // 4. 尝试启动各个 Intent
    for (intent in intentsToTry) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolveInfo = context.packageManager.resolveActivity(intent, 0)
            if (resolveInfo != null) {
                Log.d(tag, "尝试启动: ${intent.component}")
                context.startActivity(intent)
                Toast.makeText(context, "请在列表中找到「Tabula」小组件", Toast.LENGTH_LONG).show()
                onSuccess()
                return
            } else {
                Log.d(tag, "无法解析: ${intent.component}")
            }
        } catch (e: Exception) {
            Log.d(tag, "Intent 失败: ${intent.component}, 错误: ${e.message}")
        }
    }
    
    // 5. 所有方式都失败，不再跳转到桌面设置，直接提示手动操作
    Log.w(tag, "无法打开小组件选择器，所有 Intent 均失败")
    Toast.makeText(
        context, 
        "无法自动打开小组件列表\n请返回桌面 → 长按空白处 → 选择小组件 → 找到 Tabula", 
        Toast.LENGTH_LONG
    ).show()
}

/**
 * 提醒设置页面 - 整合删除前确认和原图删除提醒
 */

@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun ReminderSettingsScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // 删除前确认
    showDeleteConfirm: Boolean,
    onShowDeleteConfirmChange: (Boolean) -> Unit,
    // 原图删除提醒
    sourceImageDeletionStrategy: SourceImageDeletionStrategy,
    onSourceImageDeletionStrategyChange: (SourceImageDeletionStrategy) -> Unit,
    // r362：§0.4 #10 克制版周提醒（默认关）
    weeklyReminderEnabled: Boolean,
    onWeeklyReminderEnabledChange: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .settingsScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor)
            .statusBarsPadding()
    ) {
        // 顶部栏
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = {
                    HapticFeedback.lightTap(context)
                    onNavigateBack()
                },
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "提醒设置",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = LqFont.Title
                ),
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 使用 rememberSaveable 保存滚动位置
        val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // ========== 删除前确认 ==========
            SectionHeader("删除确认", textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.Delete,
                    iconTint = Color(0xFFFF453A), // Red
                    title = "删除前确认",
                    textColor = textColor,
                    checked = showDeleteConfirm,
                    onCheckedChange = {
                        HapticFeedback.lightTap(context)
                        onShowDeleteConfirmChange(it)
                    }
                )
                
                // 说明文字
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    JustifiedNoteText(
                        text = "开启后，删除照片时会弹出确认对话框，防止误删",
                        color = secondaryTextColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== 原图删除提醒 ==========
            SectionHeader("归档提醒", textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.Collections,
                    iconTint = Color(0xFFFF9F0A), // Orange
                    title = "切换图库时提醒删除原图",
                    textColor = textColor,
                    checked = sourceImageDeletionStrategy == SourceImageDeletionStrategy.ASK_EVERY_TIME,
                    onCheckedChange = { enabled ->
                        HapticFeedback.lightTap(context)
                        val newStrategy = if (enabled) {
                            SourceImageDeletionStrategy.ASK_EVERY_TIME
                        } else {
                            SourceImageDeletionStrategy.MANUAL_IN_ALBUMS
                        }
                        onSourceImageDeletionStrategyChange(newStrategy)
                    }
                )
                
                // 说明文字
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    JustifiedNoteText(
                        text = "归档照片到图集后，切换到图库界面时弹出提醒询问是否批量删除原图。关闭则需要手动处理。",
                        color = secondaryTextColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== r362：每周重复提醒（§0.4 #10，克制版） ==========
            SectionHeader("每周重复提醒", textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.NotificationsActive,
                    iconTint = Color(0xFF64D2FF), // Light Blue
                    title = "每周重复照片提醒",
                    textColor = textColor,
                    checked = weeklyReminderEnabled,
                    onCheckedChange = { enabled ->
                        HapticFeedback.lightTap(context)
                        onWeeklyReminderEnabledChange(enabled)
                    }
                )

                // 说明文字
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    JustifiedNoteText(
                        text = "默认关闭。开启后每周最多提醒一条，且只在检测到疑似重复照片时才发；没有重复绝不打扰。通知走系统的「重复照片识别」渠道，随时可以关。",
                        color = secondaryTextColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            
            // 安全说明
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFF9F0A).copy(alpha = 0.1f))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = Color(0xFFFF9F0A),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "安全提示",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFFF9F0A)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        JustifiedNoteText(
                            text = "系统会确保照片已成功复制到图集后，才会提供删除原图的选项，避免照片丢失。",
                            color = textColor.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // 底部留出导航栏空间，实现沉浸式效果
            Spacer(modifier = Modifier.height(28.dp).navigationBarsPadding())
        }
    }
}

// ========== 辅助组件 ==========

/**
 * r595：行内徽标（「实验」）——实验室页面取消后，真正实验性的功能靠它标注。
 * 之前整页罩一句「可能不稳定、未来会改」，等于把正式功能一起劝退。
 */
@Composable
private fun SettingsBadge(
    text: String,
    isDarkTheme: Boolean,
    tint: Color = LqColor.AccentBlue
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = if (isDarkTheme) 0.22f else 0.12f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontSize = LqFont.Micro,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

/**
 * r595：设置项搜索（iOS 27 口径：顶部一个圆角搜索框，图标在左、清空在右）。
 *
 * r596：匹配口径已改为**逐行**（见 [SettingsRowSearch]），本函数只管外观。
 *
 * 底色踩过两次坑，写在这里防再踩：
 * - r595 之前取玻璃态 GlassSurface → 深色几乎全透，纯黑背景上只剩一条细边；
 * - r595 改成 `lqCardColor`（＝卡片的纯白）→ 垫在 #F2F2F7 的页面底上只差 1.07:1，
 *   用户 2026-11-17 报「浅色模式下搜索框也看不清楚」。
 * 现在：填充 `fillStrong`（浅 #E5E5EA / 深 #2C2C2E）+ 1dp `fieldBorder` 描边。
 * 只有填充不够 —— 我们对齐的那张 iOS 分组页靠系统阴影收边，我们没有阴影，
 * 必须自己画一条真能分界的描边，否则「框」在浅色下依旧是隐形的。
 */
@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // r596：填充 + 描边，两档主题都能一眼看出这是个可点的框。
            .background(LqColor.fillStrong(isDarkTheme))
            .border(1.dp, LqColor.fieldBorder(isDarkTheme), RoundedCornerShape(12.dp))
            .padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            // r596：0.8 → 0.9。填充变灰后图标不减透明度才压得住，0.8 在 #E5E5EA 上偏虚。
            tint = secondaryTextColor.copy(alpha = 0.9f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                // r596：占位文字不再打 0.7 —— 灰底上再压透明度就是「看不清楚」的另一半原因。
                // secondaryText 本档（浅 #666666 / 深 #B0B0B0）在各自填充上的对比度都过 AA。
                Text("搜索设置", color = secondaryTextColor, fontSize = LqFont.Body)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = textColor,
                    fontSize = LqFont.Body
                ),
                cursorBrush = SolidColor(LqColor.AccentBlue),
                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "清空搜索",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报
@Composable
fun SectionHeader(title: String, textColor: Color) {
    // r595（用户要求 iOS 27 风格）：分区标题按 iOS 分组列表口径 —— 13sp、常规字重、次要色，
    // 左缩 4dp（与卡片左缘只差一点，视觉上贴住自己那一组）。原来 15sp 粗体、缩进 12dp，
    // 读起来像第二个小标题，把整页切得太碎。
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Normal,
            fontSize = LqFont.Caption
        ),
        color = textColor.copy(alpha = 0.55f),
        modifier = Modifier.padding(start = 4.dp, bottom = 7.dp)
    )
}

/**
 * 设置分组容器。**结构保持「每组一块」不变**（r433 用户明确：不要连续玻璃面、不改布局）。
 *
 * r433：玻璃开/关切换加 220ms 淡入淡出 —— 此前是 if/else 硬切，开关一拨整页材质
 * 「啪」地跳一下。Crossfade 只包容器、不改任何尺寸与位置，观感过渡自然。
 */
// r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报。
// r549：`content` 出现在「玻璃 / 普通」两条互斥分支里，同一时刻只组合一个 —— 不是重复发射。
@Suppress("ComposeModifierMissing", "ContentSlotReused")
@Composable
fun SettingsGroup(
    backgroundColor: Color,
    content: @Composable () -> Unit
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    Crossfade(
        targetState = isLiquidGlass,
        animationSpec = tween(durationMillis = 220),
        label = "settingsGroupGlass"
    ) { glass ->
        if (glass) {
            // r437（用户改口：分类设置还是要有底框，参考「存储统计」的形态但补足质感）：
            // 恢复圆角 20dp 底框 + 半透明底，并补齐存储统计缺的三样 ——
            // 渐变边（上亮下暗）+ 左上高光 + 3dp 柔和阴影；另加按压鼓起与高光跟随。
            // 动画参数 1:1 取自上游 Kyant0/AndroidLiquidGlass 的 LiquidButton。
            // 实现放在独立文件 GlassGroupCard.kt，避免撑大本文件的 dex 寄存器。
            com.tabula.v3.ui.components.GlassGroupCard(
                isDark = com.tabula.v3.ui.theme.LocalIsDarkTheme.current,
                modifier = Modifier.fillMaxWidth(),
                // r595：与普通态一起收到 20dp（iOS 26/27 分组卡口径；r447 的 12dp 是 iOS 17 时代）
                cornerRadius = 20.dp
            ) {
                Column {
                    content()
                }
            }
        } else {
            // 普通模式：纯色卡片 —— 与玻璃态（无框 + 渐变底）形成明确区分
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(backgroundColor)
            ) {
                content()
            }
        }
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun SettingsItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    textColor: Color,
    secondaryTextColor: Color,
    showArrow: Boolean = true,
    onClick: () -> Unit
) {
    // r437：把按压状态上报给外层 GlassGroupCard（共享 interactionSource）
    val sharedPress = LocalGroupPressSource.current
    val fallbackPress = remember { MutableInteractionSource() }
    val pressSource = sharedPress ?: fallbackPress
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = pressSource, indication = null, onClick = onClick)
            // r595：16dp → 11dp（iOS 分组行高约 52dp，原来 64dp 太松，一屏只能放 5 行）
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标背景
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(lqGlassChipColor(iconTint))
                .then(Modifier.lqGlassChip(RoundedCornerShape(8.dp))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium
            ),
            color = textColor,
            modifier = Modifier.weight(1f)
        )
        
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor
        )
        
        if (showArrow) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun SettingsSwitchItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    textColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    /** r595：行内徽标（如「实验」）。实验室页面取消后，实验性功能靠它标注，不再整页劝退。 */
    badge: String? = null
) {
    // r437：共享卡片的按压源
    val sharedPress = LocalGroupPressSource.current
    val fallbackPress = remember { MutableInteractionSource() }
    val pressSource = sharedPress ?: fallbackPress
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 整行可点。之前只有开关那一点能响应，配合下面被压到 20dp 的触摸区，
            // 实测就是"很难打开也很难关闭"。点在开关上时由 Switch 自己消费，不会重复触发。
            .then(
                if (enabled) Modifier.clickable(interactionSource = pressSource, indication = null) { onCheckedChange(!checked) } else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(lqGlassChipColor(iconTint))
                .then(Modifier.lqGlassChip(RoundedCornerShape(8.dp))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))

        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f)
            )
            if (badge != null) {
                Spacer(modifier = Modifier.width(6.dp))
                SettingsBadge(text = badge, isDarkTheme = LocalIsDarkTheme.current)
            }
        }
        
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = lqGlassSwitchColors(TabulaColors.EyeGold),
                // 只保留视觉缩放（graphicsLayer，不改布局），去掉原先的 height(20.dp) ——
                // 那个把布局高度硬压到 20dp，把 Material 的 48dp 最小触摸区顶掉了。
                modifier = Modifier.scale(0.85f)
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun SettingsSliderItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: Int,
    textColor: Color,
    secondaryTextColor: Color,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    previewHaptics: Boolean = false,
    previewStep: Int = 5,
    onPreviewHaptic: (() -> Unit)? = null
) {
    var lastHapticValue by remember { mutableIntStateOf(value.coerceIn(0, 100)) }
    val isDarkTheme = LocalIsDarkTheme.current
    val inactiveTrackColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE0E0E0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.weight(1f)
            )

            Text(
                text = value.coerceIn(0, 100).toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryTextColor.copy(alpha = if (enabled) 1f else 0.4f)
            )
        }

        StyledSlider(
            value = value,
            enabled = enabled,
            activeColor = accentColor,
            inactiveColor = inactiveTrackColor,
            onValueChange = { newValue ->
                val clampedValue = newValue.coerceIn(0, 100)
                onValueChange(clampedValue)
                if (previewHaptics && enabled && onPreviewHaptic != null) {
                    if (kotlin.math.abs(clampedValue - lastHapticValue) >= previewStep) {
                        lastHapticValue = clampedValue
                        onPreviewHaptic()
                    }
                }
            }
        )
    }
}

/**
 * 标签设置滑块项 - 支持自定义值范围
 */
@Composable
private fun TagSettingSliderItem(
    title: String,
    description: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: String,
    textColor: Color,
    secondaryTextColor: Color,
    onValueChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val accentColor = TabulaColors.EyeGold
    val inactiveTrackColor = LqColor.controlTrack(isDarkTheme)
    
    // 记录上一次的值，只有在值真正变化时才触发振动
    var lastHapticValue by remember { mutableFloatStateOf(value) }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor.copy(alpha = 0.7f)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = accentColor
            )
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 使用自定义滑块
        RangeStyledSlider(
            value = value,
            valueRange = valueRange,
            steps = steps,
            activeColor = accentColor,
            inactiveColor = inactiveTrackColor,
            onValueChange = { newValue ->
                // 只有当值真正变化时才触发振动（避免拖动时反复触发）
                if (newValue != lastHapticValue) {
                    HapticFeedback.lightTap(context)
                    lastHapticValue = newValue
                }
                onValueChange(newValue)
            }
        )
    }
}

/**
 * 支持自定义范围的滑块
 */
@Composable
private fun RangeStyledSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    activeColor: Color,
    inactiveColor: Color,
    thumbColor: Color = Color.White,
    onValueChange: (Float) -> Unit,
    trackHeight: androidx.compose.ui.unit.Dp = 10.dp,
    thumbSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    val density = LocalDensity.current
    val minValue = valueRange.start
    val maxValue = valueRange.endInclusive
    val clampedValue = value.coerceIn(minValue, maxValue)
    val fraction = if (maxValue > minValue) {
        ((clampedValue - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    } else {
        0f
    }
    
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxOf(trackHeight, thumbSize))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val trackStartX = thumbPx / 2f
        val trackEndX = (widthPx - thumbPx / 2f).coerceAtLeast(trackStartX)
        val trackWidth = (trackEndX - trackStartX).coerceAtLeast(0f)
        val activeEndX = trackStartX + trackWidth * fraction

        fun updateFromX(x: Float) {
            val clampedX = x.coerceIn(trackStartX, trackEndX)
            val newFraction = if (trackWidth <= 0f) 0f else (clampedX - trackStartX) / trackWidth
            
            // 计算步进值
            val stepCount = steps + 1
            val stepFraction = (newFraction * stepCount).roundToInt().toFloat() / stepCount
            val newValue = minValue + (maxValue - minValue) * stepFraction.coerceIn(0f, 1f)
            onValueChange(newValue)
        }

        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(trackStartX, trackEndX, trackWidth) {
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(trackStartX, trackEndX, trackWidth) {
                    detectDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                }
        ) {
            val y = size.height / 2f
            val top = y - trackHeightPx / 2f
            val radius = trackHeightPx / 2f

            // 绘制背景轨道
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(trackStartX, top),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            // 绘制激活轨道
            if (activeEndX > trackStartX) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(trackStartX, top),
                    size = Size(activeEndX - trackStartX, trackHeightPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            // 绘制拇指
            val thumbRadius = thumbPx / 2f
            val thumbCenter = Offset(activeEndX, y)

            // 外圈边框
            drawCircle(
                color = activeColor,
                radius = thumbRadius,
                center = thumbCenter
            )
            // 内部填充
            drawCircle(
                color = thumbColor,
                radius = thumbRadius - with(density) { 2.dp.toPx() },
                center = thumbCenter
            )
        }
    }
}

@Composable
private fun StyledSlider(
    value: Int,
    enabled: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    thumbColor: Color = Color.White,
    onValueChange: (Int) -> Unit,
    trackHeight: androidx.compose.ui.unit.Dp = 10.dp,
    thumbSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    val density = LocalDensity.current
    val clampedValue = value.coerceIn(0, 100)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxOf(trackHeight, thumbSize))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val trackStartX = thumbPx / 2f
        val trackEndX = (widthPx - thumbPx / 2f).coerceAtLeast(trackStartX)
        val trackWidth = (trackEndX - trackStartX).coerceAtLeast(0f)
        val fraction = (clampedValue / 100f).coerceIn(0f, 1f)
        val activeEndX = trackStartX + trackWidth * fraction
        // r520：centerY 从未读取（滑轨绘制走 drawLine 的各自 y 换算），删除。

        val effectiveActive = if (enabled) activeColor else activeColor.copy(alpha = 0.4f)
        val effectiveInactive = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.4f)

        fun updateFromX(x: Float) {
            if (!enabled) return
            val clampedX = x.coerceIn(trackStartX, trackEndX)
            val newFraction = if (trackWidth <= 0f) 0f else (clampedX - trackStartX) / trackWidth
            val newValue = (newFraction * 100f).roundToInt().coerceIn(0, 100)
            onValueChange(newValue)
        }

        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                }
        ) {
            val y = size.height / 2f
            val top = y - trackHeightPx / 2f
            val radius = trackHeightPx / 2f

            drawRoundRect(
                color = effectiveInactive,
                topLeft = Offset(trackStartX, top),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            if (activeEndX > trackStartX) {
                drawRoundRect(
                    color = effectiveActive,
                    topLeft = Offset(trackStartX, top),
                    size = Size(activeEndX - trackStartX, trackHeightPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            val thumbRadius = thumbPx / 2f
            val thumbCenter = Offset(activeEndX, y)
            val borderColor = effectiveActive.copy(alpha = if (enabled) 1f else 0.6f)

            drawCircle(
                color = thumbColor.copy(alpha = if (enabled) 1f else 0.5f),
                radius = thumbRadius,
                center = thumbCenter
            )
            drawCircle(
                color = borderColor,
                radius = thumbRadius,
                center = thumbCenter,
                style = Stroke(width = with(density) { 2.dp.toPx() })
            )
        }
    }
}

/**
 * 玻璃风格分割线
 * 使用 GlassDivider 组件，带两端淡出效果
 */
@Composable
fun Divider(isDarkTheme: Boolean) {
    GlassDivider(
        isDarkTheme = isDarkTheme,
        startPadding = 52.dp  // 图标宽度 + 间距
    )
}

// r199：r161 普查出的零引用死符号 BeautifulSectionCard 已清除。

/**
 * 美化的开关项 - 带副标题和触觉反馈
 */
@Composable
private fun BeautifulSwitchItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    textColor: Color,
    secondaryTextColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(14.dp))
        
        // 标题和副标题
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Callout
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = LqFont.Caption
                ),
                color = secondaryTextColor.copy(alpha = if (enabled) 0.7f else 0.3f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(8.dp))
        
        // 开关 - 带触觉反馈
        Switch(
            checked = checked,
            onCheckedChange = { newValue ->
                HapticFeedback.lightTap(context)
                onCheckedChange(newValue)
            },
            enabled = enabled,
            colors = lqGlassSwitchColors(TabulaColors.EyeGold),
            modifier = Modifier
                .height(24.dp)
                .scale(0.9f)
        )
    }
}

/**
 * 美化的滑块项 - 带数值气泡
 */
@Composable
private fun BeautifulSliderItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: Int,
    textColor: Color,
    secondaryTextColor: Color,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    previewHaptics: Boolean = false,
    previewStep: Int = 5,
    onPreviewHaptic: ((Int) -> Unit)? = null  // 修改为接收当前值
) {
    // 记录上一次触发振动的值，只在首次组合时初始化
    var lastHapticValue by remember { mutableIntStateOf(value.coerceIn(0, 100)) }
    val isDarkTheme = LocalIsDarkTheme.current
    val inactiveTrackColor = LqColor.controlTrack(isDarkTheme)
    
    Column(modifier = Modifier.fillMaxWidth()) {
        // 标题行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 图标
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint.copy(alpha = if (enabled) 1f else 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(14.dp))
            
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Callout
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.weight(1f)
            )
            
            // 数值显示气泡
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (enabled) accentColor.copy(alpha = 0.15f)
                        else Color.Gray.copy(alpha = 0.1f)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${value.coerceIn(0, 100)}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = LqFont.Caption
                    ),
                    color = if (enabled) accentColor else secondaryTextColor.copy(alpha = 0.4f)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(14.dp))
        
        // 滑块
        BeautifulStyledSlider(
            value = value,
            enabled = enabled,
            activeColor = accentColor,
            inactiveColor = inactiveTrackColor,
            onValueChange = { newValue ->
                val clampedValue = newValue.coerceIn(0, 100)
                // 先触发振动预览（使用新值），然后再更新状态
                // 这样振动预览能正确反映用户即将设置的强度
                if (previewHaptics && enabled && onPreviewHaptic != null) {
                    if (kotlin.math.abs(clampedValue - lastHapticValue) >= previewStep) {
                        lastHapticValue = clampedValue
                        onPreviewHaptic(clampedValue)  // 传递当前值
                    }
                }
                onValueChange(clampedValue)
            }
        )
    }
}

/**
 * 美化的纯色滑块组件
 */
@Composable
private fun BeautifulStyledSlider(
    value: Int,
    enabled: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    thumbColor: Color = Color.White,
    onValueChange: (Int) -> Unit,
    trackHeight: Dp = 8.dp,
    thumbSize: Dp = 22.dp
) {
    val density = LocalDensity.current
    val clampedValue = value.coerceIn(0, 100)
    
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxOf(trackHeight, thumbSize))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val trackStartX = thumbPx / 2f
        val trackEndX = (widthPx - thumbPx / 2f).coerceAtLeast(trackStartX)
        val trackWidth = (trackEndX - trackStartX).coerceAtLeast(0f)
        val fraction = (clampedValue / 100f).coerceIn(0f, 1f)
        val activeEndX = trackStartX + trackWidth * fraction

        val effectiveInactive = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.4f)
        val effectiveActive = if (enabled) activeColor else activeColor.copy(alpha = 0.4f)

        fun updateFromX(x: Float) {
            if (!enabled) return
            val clampedX = x.coerceIn(trackStartX, trackEndX)
            val newFraction = if (trackWidth <= 0f) 0f else (clampedX - trackStartX) / trackWidth
            val newValue = (newFraction * 100f).roundToInt().coerceIn(0, 100)
            onValueChange(newValue)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                }
        ) {
            val y = size.height / 2f
            val top = y - trackHeightPx / 2f
            val radius = trackHeightPx / 2f

            // 绘制非活动轨道
            drawRoundRect(
                color = effectiveInactive,
                topLeft = Offset(trackStartX, top),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            // 绘制活动轨道
            if (activeEndX > trackStartX) {
                drawRoundRect(
                    color = effectiveActive,
                    topLeft = Offset(trackStartX, top),
                    size = Size(activeEndX - trackStartX, trackHeightPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            // 绘制滑块 - 带阴影效果
            val thumbRadius = thumbPx / 2f
            val thumbCenter = Offset(activeEndX, y)
            
            // 滑块阴影
            drawCircle(
                color = Color.Black.copy(alpha = if (enabled) 0.15f else 0.08f),
                radius = thumbRadius + 1.dp.toPx(),
                center = thumbCenter.copy(y = thumbCenter.y + 1.dp.toPx())
            )
            
            // 滑块本体
            drawCircle(
                color = thumbColor.copy(alpha = if (enabled) 1f else 0.6f),
                radius = thumbRadius,
                center = thumbCenter
            )
            
            // 滑块边框
            drawCircle(
                color = if (enabled) effectiveActive else Color.Gray.copy(alpha = 0.3f),
                radius = thumbRadius,
                center = thumbCenter,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

/**
 * 玻璃风格 BottomSheet（适配液态玻璃主题）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    content: @Composable () -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    
    GlassBottomSheet(
        title = title,
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor,
        isDarkTheme = isDarkTheme,
        content = content
    )
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun OptionItem(
    text: String,
    isSelected: Boolean,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 带副标题的选项项
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun OptionItem(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    val secondaryTextColor = textColor.copy(alpha = 0.6f)
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// r199：r161 普查出的零引用死符号 newestImage 已清除。
