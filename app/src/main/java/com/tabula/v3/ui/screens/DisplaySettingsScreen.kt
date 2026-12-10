package com.tabula.v3.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tabula.v3.R
import com.tabula.v3.data.preferences.CardStyleMode
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqIconTint

/**
 * r852（P1-02 第二块）：从 `SettingsScreen.kt` 原样搬出（纯搬移，未改逻辑）。
 * 唯一改动：内容列左右内边距叠加 `LqResponsive.wideSideGutter()`（宽屏补白，与设置主页同口径）。
 */

/**
 * 显示设置页面 - 整合每组数量和卡片显示设置
 */
@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报；r852 搬文件后就地压住 detekt 的 ModifierMissing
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
        // r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中
        LqTopBar(
            title = stringResource(R.string.display_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onNavigateBack()
            }
        )

        // 使用 rememberSaveable 保存滚动位置
        val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp + LqResponsive.wideSideGutter())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // ========== 每组数量 ==========
            SectionHeader(stringResource(R.string.display_batch_section), textColor)
            SettingsGroup(cardColor) {
                SettingsItem(
                    icon = Icons.Outlined.Numbers,
                    iconTint = LqIconTint.Green, // Green
                    title = stringResource(R.string.display_batch_size_title),
                    // task: plurals
                    value = pluralStringResource(R.plurals.display_batch_size_value, batchSize, batchSize),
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
                        text = stringResource(R.string.display_batch_size_note),
                        color = secondaryTextColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ========== 卡片样式 ==========
            SectionHeader(stringResource(R.string.display_card_style_section), textColor)
            SettingsGroup(cardColor) {
                CardStyleOptionItem(
                    title = stringResource(R.string.display_card_style_fixed_title),
                    description = stringResource(R.string.display_card_style_fixed_desc),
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
                    title = stringResource(R.string.display_card_style_adaptive_title),
                    description = stringResource(R.string.display_card_style_adaptive_desc),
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
            SectionHeader(stringResource(R.string.display_swipe_style_section), textColor)
            SettingsGroup(cardColor) {
                CardStyleOptionItem(
                    title = stringResource(R.string.display_swipe_style_shuffle_title),
                    description = stringResource(R.string.display_swipe_style_shuffle_desc),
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
                    title = stringResource(R.string.display_swipe_style_draw_title),
                    description = stringResource(R.string.display_swipe_style_draw_desc),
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
            SectionHeader(stringResource(R.string.display_badge_section), textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.Image,
                    iconTint = LqColor.AccentBlue, // Blue
                    title = stringResource(R.string.display_badge_hdr),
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
                    iconTint = LqIconTint.Green, // Green
                    title = stringResource(R.string.display_badge_live),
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
            SectionHeader(stringResource(R.string.display_meta_section), textColor)
            SettingsGroup(cardColor) {
                SettingsSwitchItem(
                    icon = Icons.Outlined.Info,
                    iconTint = LqColor.secondaryText(), // Grey
                    title = stringResource(R.string.display_meta_show_title),
                    textColor = textColor,
                    checked = showCardMetadata,
                    onCheckedChange = {
                        HapticFeedback.lightTap(context)
                        onShowCardMetadataChange(it)
                    }
                )

                JustifiedNoteText(
                    text = stringResource(R.string.display_meta_show_note),
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 14.dp)
                )

                Divider(isDarkTheme)

                SettingsSwitchItem(
                    icon = Icons.Outlined.LocationOn,
                    iconTint = LqIconTint.Amber, // Orange
                    title = stringResource(R.string.display_meta_location_title),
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
                        text = stringResource(R.string.display_meta_location_denied),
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
                    text = stringResource(R.string.display_meta_location_note),
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 14.dp)
                )

                // r614（用户报障⑥）：「扫描最近 30 张照片的定位」整块删除——当时为测试
                // app 加的诊断入口（lastOutcome 状态行 + probeRecentPhotos 手动探测），
                // 用户拍板功能稳定后不再需要。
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
            title = stringResource(R.string.display_batch_size_title),
            onDismiss = { showBatchSizeSheet = false },
            containerColor = cardColor,
            textColor = textColor
        ) {
            listOf(5, 10, 15, 20, 30).forEach { size ->
                OptionItem(pluralStringResource(R.plurals.display_batch_size_value, size, size), batchSize == size, accentColor, textColor) {
                    onBatchSizeChange(size)
                    showBatchSizeSheet = false
                }
            }
        }
    }
}
