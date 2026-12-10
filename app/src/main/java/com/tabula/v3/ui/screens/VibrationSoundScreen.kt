package com.tabula.v3.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqIconTint

/**
 * r852（P1-02 第二块）：从 `SettingsScreen.kt` 原样搬出（纯搬移，未改逻辑）。
 * 唯一改动：内容列左右内边距叠加 `LqResponsive.wideSideGutter()`（宽屏补白，与设置主页同口径）。
 */

@Composable
@Suppress("UnusedParameter", "ModifierMissing", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面；r852 搬文件后 detekt 的 ModifierMissing 也要就地压住（不再靠 baseline）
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
        // r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中
        LqTopBar(
            title = stringResource(R.string.vibration_title),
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

            // 声音区域
            SectionHeader(stringResource(R.string.vibration_sound_section), textColor)
            
            SettingsGroup(cardColor) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live 声音开关
                    BeautifulSwitchItem(
                        icon = Icons.Outlined.Movie,
                        iconTint = LqIconTint.Green,
                        title = stringResource(R.string.vibration_live_sound_title),
                        subtitle = stringResource(R.string.vibration_live_sound_desc),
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
                        iconTint = LqIconTint.Sky,
                        title = stringResource(R.string.vibration_live_volume_title),
                        value = motionSoundVolume,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        enabled = showMotionBadges && playMotionSound,
                        accentColor = LqIconTint.Sky,
                        onValueChange = onMotionSoundVolumeChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))

            // 振动区域
            SectionHeader(stringResource(R.string.vibration_haptics_section), textColor)
            
            SettingsGroup(cardColor) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 启用振动开关
                    BeautifulSwitchItem(
                        icon = Icons.Outlined.Vibration,
                        iconTint = LqIconTint.Orange,
                        title = stringResource(R.string.vibration_enable_title),
                        subtitle = stringResource(R.string.vibration_enable_desc),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        checked = hapticEnabled,
                        onCheckedChange = onHapticEnabledChange
                    )

                    Divider(isDarkTheme)

                    // 振动强度滑块
                    BeautifulSliderItem(
                        icon = Icons.Outlined.Speed,
                        iconTint = LqIconTint.Orange,
                        title = stringResource(R.string.vibration_strength_title),
                        value = hapticStrength,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        enabled = hapticEnabled,
                        accentColor = LqIconTint.Orange,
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
                        iconTint = LqIconTint.Coral,
                        title = stringResource(R.string.vibration_swipe_title),
                        subtitle = stringResource(R.string.vibration_swipe_desc),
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
