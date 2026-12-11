package com.tabula.v3.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.data.preferences.SourceImageDeletionStrategy
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqIconTint

/**
 * r854（P1-02 第五块）：从 `SettingsScreen.kt` 原样搬出（纯搬移，未改逻辑）。
 * 页面 + 它自己的三个私有辅助件（`ReminderSectionSpec` / `ReminderToggleSection` /
 * `ReminderSafetyNote`）一起走；`SettingsColors` 等状态类本来就在同包 `SettingsUiState.kt`。
 * 唯一改动：内容列左右内边距叠加 `LqResponsive.wideSideGutter()`（宽屏补白，与设置主页同口径）。
 */
/**
 * 提醒设置页面 - 整合删除前确认和原图删除提醒
 */

@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing") // 页面级根组件，调用方不传 modifier（导航直调）；r854 搬文件后 detekt 的 ModifierMissing 就地压住
fun ReminderSettingsScreen(
    colors: SettingsColors,
    state: ReminderSettingsState,
    actions: ReminderSettingsActions
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .settingsScreenBackground(LocalIsDarkTheme.current, colors.background)
            .statusBarsPadding()
    ) {
        // 顶部栏
        // r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中
        LqTopBar(
            title = stringResource(R.string.reminder_title),
            textColor = colors.text,
            onBack = {
                HapticFeedback.lightTap(context)
                actions.onNavigateBack()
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

            // r607：三段「分区标题 + 开关卡 + 说明」形状一致，整块抽成 ReminderToggleSection，
            // 主函数不再内联三份卡片树（dex 寄存器 207 → 见 HANDOFF r607 段）。
            ReminderToggleSection(
                spec = REMINDER_DELETE_CONFIRM,
                checked = state.showDeleteConfirm,
                colors = colors,
                onCheckedChange = {
                    HapticFeedback.lightTap(context)
                    actions.onShowDeleteConfirmChange(it)
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            ReminderToggleSection(
                spec = REMINDER_ARCHIVE_NOTICE,
                checked = state.sourceImageDeletionStrategy == SourceImageDeletionStrategy.ASK_EVERY_TIME,
                colors = colors,
                onCheckedChange = { enabled ->
                    HapticFeedback.lightTap(context)
                    actions.onSourceImageDeletionStrategyChange(
                        if (enabled) {
                            SourceImageDeletionStrategy.ASK_EVERY_TIME
                        } else {
                            SourceImageDeletionStrategy.MANUAL_IN_ALBUMS
                        }
                    )
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            ReminderToggleSection(
                spec = REMINDER_WEEKLY,
                checked = state.weeklyReminderEnabled,
                colors = colors,
                onCheckedChange = { enabled ->
                    HapticFeedback.lightTap(context)
                    actions.onWeeklyReminderEnabledChange(enabled)
                }
            )

            Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
            
            // 安全说明
            ReminderSafetyNote(colors)

            // 底部留出导航栏空间，实现沉浸式效果
            Spacer(modifier = Modifier.height(28.dp).navigationBarsPadding())
        }
    }
}

// ========== 辅助组件 ==========

/**
 * r607：提醒设置页每段的固定文案/图标（常量，不参与重组）。
 * 文案存 @StringRes 资源 id（顶层常量取不到 Composable 的 stringResource），由 [ReminderToggleSection] 解析。
 */
private class ReminderSectionSpec(
    @StringRes val headerRes: Int,
    val icon: ImageVector,
    val iconTint: Color,
    @StringRes val switchTitleRes: Int,
    @StringRes val noteRes: Int
)

private val REMINDER_DELETE_CONFIRM = ReminderSectionSpec(
    headerRes = R.string.reminder_delete_confirm_section,
    icon = Icons.Outlined.Delete,
    iconTint = LqIconTint.Red, // Red
    switchTitleRes = R.string.reminder_delete_confirm_title,
    noteRes = R.string.reminder_delete_confirm_note
)

private val REMINDER_ARCHIVE_NOTICE = ReminderSectionSpec(
    headerRes = R.string.reminder_archive_section,
    icon = Icons.Outlined.Collections,
    iconTint = LqIconTint.Orange, // Orange
    switchTitleRes = R.string.reminder_archive_switch_title,
    noteRes = R.string.reminder_archive_note
)

// r362：每周重复提醒（§0.4 #10，克制版）
private val REMINDER_WEEKLY = ReminderSectionSpec(
    headerRes = R.string.reminder_weekly_section,
    icon = Icons.Outlined.NotificationsActive,
    iconTint = LqIconTint.Sky, // Light Blue
    switchTitleRes = R.string.reminder_weekly_switch_title,
    noteRes = R.string.reminder_weekly_note
)

/**
 * r607：提醒设置页的「分区标题 + 单开关卡片 + 说明」整块。
 *
 * 三段的形状完全一致，抽出来后主函数只保留三次调用（dex 寄存器 210 → 见 HANDOFF r607 段）；
 * 说明文字仍走 [JustifiedNoteText]（真两端对齐），间距与旧版逐像素一致。
 */
@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing") // 只在本文件内被调用，调用方不传 modifier
private fun ReminderToggleSection(
    spec: ReminderSectionSpec,
    checked: Boolean,
    colors: SettingsColors,
    onCheckedChange: (Boolean) -> Unit
) {
    SectionHeader(stringResource(spec.headerRes), colors.text)
    SettingsGroup(colors.card) {
        SettingsSwitchItem(
            icon = spec.icon,
            iconTint = spec.iconTint,
            title = stringResource(spec.switchTitleRes),
            textColor = colors.text,
            checked = checked,
            onCheckedChange = onCheckedChange
        )

        // 说明文字
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp)
        ) {
            JustifiedNoteText(
                text = stringResource(spec.noteRes),
                color = colors.secondaryText.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** r607：橙底「安全提示」块（提醒设置页底部）。 */
@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing") // 只在本文件内被调用
private fun ReminderSafetyNote(colors: SettingsColors) {
    val warn = LqIconTint.Orange
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Tile))
            .background(warn.copy(alpha = 0.1f))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = warn,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.reminder_safety_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = warn
                )
                Spacer(modifier = Modifier.height(4.dp))
                JustifiedNoteText(
                    text = stringResource(R.string.reminder_safety_note),
                    color = colors.text.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
