package com.tabula.v3.ui.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Cloud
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
import com.tabula.v3.BuildConfig
import com.tabula.v3.permission.NotificationPermissionPolicy
import com.tabula.v3.ui.util.findActivity
import android.widget.Toast
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.widget.TabulaWidgetProvider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.tabula.v3.ui.components.JustifiedNoteText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.tabula.v3.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.components.LqConfirmDialog
import com.tabula.v3.ui.components.LocalLiquidGlassIntensity
import com.tabula.v3.ui.components.LocalGlassIntensityChange
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqTheme
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.theme.LqRadius

/**
 * 设置屏幕 - 极简主义设计风格
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun SettingsScreen(
    preferences: AppPreferences,
    display: SettingsDisplayState = SettingsDisplayState(),
    index: SettingsIndexState = SettingsIndexState(),
    actions: SettingsActions = SettingsActions(),
    scrollState: ScrollState? = null
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    // r454：重置确认走全 App 唯一的 LqConfirmDialog；数量随参数变化刷新，重置后立刻归零。
    var showResetSeenDialog by remember { mutableStateOf(false) }
    // r595：桌面小组件从实验室迁入根页，引导弹窗状态跟着上来。
    var showWidgetGuideSheet by remember { mutableStateOf(false) }
    // r382/r595/r613：整理进度提醒靠**普通通知**触发（r916 起不再用前台服务，见 FluidCloudService），
    // Android 13+ 没 POST_NOTIFICATIONS 会被系统丢掉，
    // 开关看着像「打开了没作用」。开启时顺手申请一次（从实验室页搬过来）。
    val fluidCloudPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                context.getString(R.string.settings_main_toast_notification_denied),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    var seenCountShown by remember(display.seenPhotosCount) { mutableIntStateOf(display.seenPhotosCount) }
    
    // 主题色配置 - 根据主题类型调整
    // 液态玻璃主题使用纯白/纯黑背景，只有卡片有玻璃效果
    // r961（P1-16 设置族）：亮档的页底灰与卡片深灰换成语义令牌 —— 取值与原来逐位相同
    // （`canvas` 浅 #F2F2F7 / `surface` 深 #1C1C1E），所以像素零变化；好处是将来换风格不用改这页。
    val backgroundColor = when {
        isDarkTheme -> Color.Black
        else -> LqTheme.color.canvas // iOS 风格背景灰
    }
    val cardColor = when {
        isLiquidGlass -> TabulaColors.LiquidGlass.GlassSurface
        isDarkTheme -> LqTheme.color.surface
        else -> Color.White
    }
    val textColor = when {
        // 液态玻璃深色档下底色是深色渐变，必须用白字，否则黑字糊在深色玻璃上。
        isLiquidGlass -> LqColor.primaryText(isDarkTheme)
        isDarkTheme -> Color.White
        else -> Color.Black
    }
    // r276/#85：深色不再自留 8E8E93 档（对黑背景 4.6:1 不达小字 AA），并入 LqColor.secondaryText —— 浅色零变化。
    val secondaryTextColor = if (isLiquidGlass) {
        if (isDarkTheme) TabulaColors.LiquidGlass.TextSecondaryDark else TabulaColors.LiquidGlass.TextSecondary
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

    // r862–r864（P1-02 第九/十/十一块）：四组设置行的构造搬到 SettingsRowEnv.kt，
    // 这里把它们的共同输入打成一个包。放在「通知权限」「已看照片」这些 state / 局部函数之后 ——
    // 它们要被 rowEnv 捕获。
    val rowEnv = SettingsRowEnv(
        context = context,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        display = display,
        actions = actions,
        index = index,
        currentRecommendMode = currentRecommendMode,
        seenCountShown = seenCountShown,
        notificationEntryVisible = notificationEntryVisible,
        notifyGranted = notifyGranted,
        fluidCloudPermission = fluidCloudPermission,
        accentColor = accentColor,
        currentTheme = currentTheme,
        currentTopBarMode = currentTopBarMode,
        onShowThemeSheet = { showThemeSheet = true },
        onShowTopBarModeSheet = { showTopBarModeSheet = true },
        onShowWidgetGuideSheet = { showWidgetGuideSheet = true },
        onShowRecommendModeSheet = { showRecommendModeSheet = true },
        onShowResetSeenDialog = { showResetSeenDialog = true },
        onOpenNotificationPermission = { openNotificationPermission() }
    )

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
            // r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中
            LqTopBar(
                title = stringResource(R.string.settings_main_title),
                textColor = textColor,
                onBack = actions.onNavigateBack
            )

            // ========== 内容滚动区 ==========
            // 使用外部传入的滚动状态（如果有），否则使用本地状态
            val effectiveScrollState = scrollState ?: rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(effectiveScrollState)
                    // r786：窄屏 16 / 常规 20 / 宽屏 24，且宽屏再补 (屏宽−640)/2 做到对称留白。
                    .padding(
                        horizontal = com.tabula.v3.ui.components.LqResponsive.contentHorizontal() +
                            com.tabula.v3.ui.components.LqResponsive.wideSideGutter()
                    )
            ) {
                Spacer(modifier = Modifier.height(12.dp))

            // ========== 搜索（r596：逐行匹配） ==========
            // r595：设置页重组（用户 2026-11-17 拍板：把实验室提出来 + 按推荐方案重排 + iOS 27 风格）。
            // 分组口径＝「你在改什么」，不按模块切；每组 3–5 行，最长的一组不超过 5 行。
            // 实验室不复存在：液态玻璃 / 标签收纳 / 整理进度提醒 / 桌面小组件各有归处，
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
            Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))

            val appearanceRows = buildAppearanceRows(rowEnv, query)

            if (appearanceRows.isNotEmpty()) {
                SectionHeader(stringResource(R.string.settings_section_appearance), textColor)
                SettingsGroup(cardColor) { SettingsRows(appearanceRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            }

            val gestureRows = buildGestureRows(rowEnv, query)

            if (gestureRows.isNotEmpty()) {
                SectionHeader(stringResource(R.string.settings_section_gesture), textColor)
                SettingsGroup(cardColor) { SettingsRows(gestureRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            }

            // ========== 3 搜索与索引 ==========
            val indexRows = buildIndexRows(rowEnv, query)

            if (indexRows.isNotEmpty()) {
                SectionHeader(stringResource(R.string.settings_section_index), textColor)
                SettingsGroup(cardColor) { SettingsRows(indexRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            }

            // ========== 4 备份与提醒 ==========
            val backupRows = buildBackupRows(rowEnv, query)

            if (backupRows.isNotEmpty()) {
                SectionHeader(stringResource(R.string.settings_section_backup), textColor)
                SettingsGroup(cardColor) { SettingsRows(backupRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            }

            // ========== 5 数据与存储 ==========
            val dataRows = buildDataRows(rowEnv, query)

            if (dataRows.isNotEmpty()) {
                SectionHeader(stringResource(R.string.settings_section_data), textColor)
                SettingsGroup(cardColor) { SettingsRows(dataRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            }

            // ========== 6 关于与帮助 ==========
            val aboutRows = buildAboutRows(rowEnv, query)

            if (aboutRows.isNotEmpty()) {
                SectionHeader(stringResource(R.string.settings_section_about), textColor)
                SettingsGroup(cardColor) { SettingsRows(aboutRows, isDarkTheme) }
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            }

            if (query.isNotBlank()) {
                // r596：逐行匹配后的结果说明。命中 0 行时必须明说「没找到」，
                // 否则用户只看到一页空白，会以为搜索坏了。
                val anyMatch = appearanceRows.isNotEmpty() || gestureRows.isNotEmpty() ||
                    indexRows.isNotEmpty() || backupRows.isNotEmpty() ||
                    dataRows.isNotEmpty() || aboutRows.isNotEmpty()
                JustifiedNoteText(
                    text = if (anyMatch) {
                        stringResource(R.string.settings_main_search_result_filtered)
                    } else {
                        stringResource(R.string.settings_main_search_result_empty)
                    },
                    color = secondaryTextColor.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }

            // r454：重置走全 App 唯一的 LqConfirmDialog（不删照片，仅清空记录）。
            if (showResetSeenDialog) {
                LqConfirmDialog(
                    title = stringResource(R.string.settings_main_reset_seen_title),
                    text = stringResource(R.string.settings_main_reset_seen_message, seenCountShown),
                    confirmText = stringResource(R.string.settings_main_reset_seen_confirm),
                    cancelText = stringResource(R.string.common_cancel),
                    onConfirm = {
                        seenCountShown = 0
                        actions.onResetSeenPhotos()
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
                    text = stringResource(R.string.settings_main_privacy_local_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.settings_main_privacy_policy_link),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        HapticFeedback.lightTap(context)
                        actions.onNavigateToPrivacyPolicy()
                    }
                )
            }

            // 底部留出导航栏空间，实现沉浸式效果
            Spacer(modifier = Modifier.height(40.dp).navigationBarsPadding())
        }
    }

    // ========== 各种底栏 (Modals) ==========
        
        // 主题选择（r865：三个底栏抽到 ThemeModeSheet.kt，这里只负责把写回动作传进去）
        if (showThemeSheet) {
            ThemeModeSheet(
                currentTheme = currentTheme,
                accentColor = accentColor,
                textColor = textColor,
                containerColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme),
                onSelect = { mode ->
                    currentTheme = mode
                    preferences.themeMode = mode
                    actions.onThemeChange(mode)
                    showThemeSheet = false
                },
                onDismiss = { showThemeSheet = false }
            )
        }

        // 顶部显示模式选择
        if (showTopBarModeSheet) {
            TopBarModeSheet(
                currentTopBarMode = currentTopBarMode,
                accentColor = accentColor,
                textColor = textColor,
                containerColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme),
                onSelect = { mode ->
                    currentTopBarMode = mode
                    preferences.topBarDisplayMode = mode
                    actions.onTopBarModeChange(mode)
                    showTopBarModeSheet = false
                },
                onDismiss = { showTopBarModeSheet = false }
            )
        }

        // 推荐模式选择
        if (showRecommendModeSheet) {
            RecommendModeSheet(
                currentRecommendMode = currentRecommendMode,
                accentColor = accentColor,
                textColor = textColor,
                containerColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme),
                onSelect = { mode ->
                    currentRecommendMode = mode
                    preferences.recommendMode = mode
                    actions.onRecommendModeChange()
                    showRecommendModeSheet = false
                },
                onDismiss = { showRecommendModeSheet = false }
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
            .clip(RoundedCornerShape(LqRadius.Tile))
            // r596：填充 + 描边，两档主题都能一眼看出这是个可点的框。
            .background(LqColor.fillStrong(isDarkTheme))
            .border(1.dp, LqColor.fieldBorder(isDarkTheme), RoundedCornerShape(LqRadius.Tile))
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
                Text(stringResource(R.string.settings_main_search_placeholder), color = secondaryTextColor, fontSize = LqFont.Body)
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
                    contentDescription = stringResource(R.string.settings_main_search_clear),
                    tint = secondaryTextColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

