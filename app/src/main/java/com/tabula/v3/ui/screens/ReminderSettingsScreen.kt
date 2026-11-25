package com.tabula.v3.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.data.preferences.SourceImageDeletionStrategy
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback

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
            title = "提醒设置",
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
 */
private class ReminderSectionSpec(
    val header: String,
    val icon: ImageVector,
    val iconTint: Color,
    val switchTitle: String,
    val note: String
)

private val REMINDER_DELETE_CONFIRM = ReminderSectionSpec(
    header = "删除确认",
    icon = Icons.Outlined.Delete,
    iconTint = Color(0xFFFF453A), // Red
    switchTitle = "删除前确认",
    note = "开启后，删除照片时会弹出确认对话框，防止误删"
)

private val REMINDER_ARCHIVE_NOTICE = ReminderSectionSpec(
    header = "归档提醒",
    icon = Icons.Outlined.Collections,
    iconTint = Color(0xFFFF9F0A), // Orange
    switchTitle = "切换图库时提醒删除原图",
    note = "归档照片到图集后，切换到图库界面时弹出提醒询问是否批量删除原图。关闭则需要手动处理。"
)

// r362：每周重复提醒（§0.4 #10，克制版）
private val REMINDER_WEEKLY = ReminderSectionSpec(
    header = "每周重复提醒",
    icon = Icons.Outlined.NotificationsActive,
    iconTint = Color(0xFF64D2FF), // Light Blue
    switchTitle = "每周重复照片提醒",
    note = "默认关闭。开启后每周最多提醒一条，且只在检测到疑似重复照片时才发；没有重复绝不打扰。通知走系统的「重复照片识别」渠道，随时可以关。"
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
    SectionHeader(spec.header, colors.text)
    SettingsGroup(colors.card) {
        SettingsSwitchItem(
            icon = spec.icon,
            iconTint = spec.iconTint,
            title = spec.switchTitle,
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
                text = spec.note,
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
    val warn = Color(0xFFFF9F0A)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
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
                    text = "安全提示",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = warn
                )
                Spacer(modifier = Modifier.height(4.dp))
                JustifiedNoteText(
                    text = "系统会确保照片已成功复制到图集后，才会提供删除原图的选项，避免照片丢失。",
                    color = colors.text.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
