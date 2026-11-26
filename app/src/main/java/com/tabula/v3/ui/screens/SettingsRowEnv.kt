package com.tabula.v3.ui.screens

import androidx.compose.runtime.Immutable
import com.tabula.v3.BuildConfig
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import com.tabula.v3.data.preferences.RecommendMode


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import com.tabula.v3.widget.TabulaWidgetProvider
import androidx.compose.material3.MaterialTheme
import com.tabula.v3.ui.components.JustifiedNoteText
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.components.LocalLiquidGlassIntensity
import com.tabula.v3.ui.components.LocalGlassIntensityChange
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor

/**
 * r862（P1-02 第九块）：设置页「外观与显示」「整理与手势」两组的行构造搬出 [SettingsScreen]。
 *
 * 为什么用 [SettingsRowEnv] 而不是十几个参数：每组都用同一批东西（context / 两档文字色 /
 * display 状态 / actions 回调 / 当前主题与顶栏模式 / 三个弹层开关），
 * 平铺成参数会同时踩 detekt 的 LongParameterList 和"漏传一个就编译红"。
 *
 * 为什么函数体里先绑同名局部量：这样搬出来的几百行 UI **一行都不用改** ——
 * 只把三处 `showXxxSheet = true`（写主函数 state）改成 env 的回调，
 * 其余 `textColor` / `display` / `actions` 等原样可用。改动面越小，越不容易搬出观感差异。
 */
@Immutable
internal class SettingsRowEnv(
    val context: android.content.Context,
    val textColor: androidx.compose.ui.graphics.Color,
    val secondaryTextColor: androidx.compose.ui.graphics.Color,
    val display: SettingsDisplayState,
    val actions: SettingsActions,
    /** 「关于」组的品牌强调色。 */
    val accentColor: androidx.compose.ui.graphics.Color,
    val currentTheme: ThemeMode,
    val currentTopBarMode: TopBarDisplayMode,
    val onShowThemeSheet: () -> Unit,
    val onShowTopBarModeSheet: () -> Unit,
    val onShowWidgetGuideSheet: () -> Unit
)

internal fun buildAppearanceRows(env: SettingsRowEnv, query: String): List<SettingsRowSpec> {
    // 原样绑定回同名局部量：函数体（数百行 UI）零改动，只有 state 写回改成 env 回调。
    val context = env.context
    val textColor = env.textColor
    val secondaryTextColor = env.secondaryTextColor
    val display = env.display
    val actions = env.actions
    val currentTheme = env.currentTheme
    val currentTopBarMode = env.currentTopBarMode

    return buildList {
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
                            env.onShowThemeSheet()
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
                            env.onShowTopBarModeSheet()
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
                            actions.onNavigateToDisplaySettings()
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
                        checked = display.liquidGlassLabEnabled,
                        onCheckedChange = { enabled ->
                            HapticFeedback.lightTap(context)
                            if (enabled && Build.VERSION.SDK_INT < 33) {
                                Toast.makeText(context, "需要 Android 13 及以上", Toast.LENGTH_SHORT).show()
                            } else {
                                actions.onLiquidGlassLabEnabledChange(enabled)
                            }
                        },
                        enabled = true
                    )

                    if (display.liquidGlassLabEnabled) {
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
                                env.onShowWidgetGuideSheet()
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
}

internal fun buildGestureRows(env: SettingsRowEnv, query: String): List<SettingsRowSpec> {
    // 原样绑定回同名局部量：函数体（数百行 UI）零改动，只有 state 写回改成 env 回调。
    val context = env.context
    val textColor = env.textColor
    val secondaryTextColor = env.secondaryTextColor
    val display = env.display
    val actions = env.actions
    val currentTheme = env.currentTheme
    val currentTopBarMode = env.currentTopBarMode

    return buildList {
                // r595：从「实验室」迁入。牌堆核心交互，不是实验功能。
                add(SettingsRowSpec("标签收纳", listOf("标签", "下滑", "弹层", "牌堆", "收纳")) {
                    SettingsItem(
                        icon = Icons.Outlined.SwipeRight,
                        iconTint = Color(0xFF5E5CE6), // Indigo
                        title = "标签收纳",
                        value = when (display.tagSelectionMode) {
                            TagSelectionMode.SWIPE_AUTO -> "下滑自动"
                            TagSelectionMode.FIXED_TAP -> "固定点击"
                            TagSelectionMode.LIST_POPUP -> "弹层列表"
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToTagOrganize()
                        }
                    )
                })
                add(SettingsRowSpec("快捷操作按钮", listOf("快捷", "按钮", "上一张", "下一张", "长按", "拖动")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.TouchApp,
                        iconTint = Color(0xFF30D158), // Green
                        title = "快捷操作按钮",
                        textColor = textColor,
                        checked = display.quickActionEnabled,
                        onCheckedChange = actions.onQuickActionEnabledChange
                    )

                    if (display.quickActionEnabled) {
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
                if (display.quickActionEnabled) {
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
                                actions.onResetButtonPosition()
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
                            actions.onNavigateToVibrationSound()
                        }
                    )
                })
                add(SettingsRowSpec("图集标签管理", listOf("图集", "标签", "隐藏", "排除", "相册")) {
                    SettingsItem(
                        icon = Icons.Outlined.VisibilityOff,
                        iconTint = Color(0xFFFF9500), // Orange-yellow
                        title = "图集标签管理",
                        value = run {
                            val total = display.hiddenAlbumCount + display.excludedAlbumCount
                            if (total > 0) "$total 个图集" else ""
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToHiddenAlbums()
                        }
                    )
                })
    }.matching(query, "整理与手势")
}

internal fun buildDataRows(env: SettingsRowEnv, query: String): List<SettingsRowSpec> {
    // 与 r862 同一套路：先绑回同名局部量，搬出来的 UI 一行不改（这两组只用到强调色）。
    val context = env.context
    val textColor = env.textColor
    val secondaryTextColor = env.secondaryTextColor
    val display = env.display
    val actions = env.actions
    val accentColor = env.accentColor

    return buildList {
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
                            actions.onNavigateToStatistics()
                        }
                    )
                })
                add(SettingsRowSpec("照片库", listOf("照片", "数量", "库", "共")) {
                    SettingsItem(
                        icon = Icons.Outlined.Image,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = "照片库",
                        value = "${display.imageCount} 张",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        // r661（用户要求）：这两行原来只报个数、点了没反应。
                        // 现在整行可点，分别进图库 / 回收站。
                        showArrow = true,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToGallery()
                        }
                    )
                })
                add(SettingsRowSpec("回收站", listOf("回收站", "删除", "清除", "恢复")) {
                    SettingsItem(
                        icon = Icons.Outlined.Delete,
                        iconTint = Color(0xFFFF9F0A), // Orange
                        title = "回收站",
                        value = "${display.trashCount} 项",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        // r661（用户要求）：这两行原来只报个数、点了没反应。
                        // 现在整行可点，分别进图库 / 回收站。
                        showArrow = true,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToRecycleBin()
                        }
                    )
                })
    }.matching(query, "数据与存储", "数据")
}

internal fun buildAboutRows(env: SettingsRowEnv, query: String): List<SettingsRowSpec> {
    // 与 r862 同一套路：先绑回同名局部量，搬出来的 UI 一行不改（这两组只用到强调色）。
    val context = env.context
    val textColor = env.textColor
    val secondaryTextColor = env.secondaryTextColor
    val display = env.display
    val actions = env.actions
    val accentColor = env.accentColor

    return buildList {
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
                            actions.onNavigateToAbout()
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
                            actions.onNavigateToTutorial()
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
                            actions.onNavigateToOnboarding()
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
                            actions.onNavigateToSupport()
                        }
                    )
                })
    }.matching(query, "关于与帮助", "关于")
}
