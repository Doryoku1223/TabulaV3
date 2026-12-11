package com.tabula.v3.ui.screens

import android.Manifest
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.permission.NotificationPermissionPolicy
import androidx.compose.runtime.Immutable
import com.tabula.v3.R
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
import androidx.compose.ui.text.style.TextOverflow
import com.tabula.v3.ui.theme.LqIconTint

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
// r864：不再标 @Immutable —— 新增了 activity-result launcher（可变引用），
// 标成不可变是撒谎。它只在主函数里构造、立即用于 build，不作为 composable 参数跨组合传递，
// 所以没有跳过语义可依赖，去掉标注比留个假承诺安全。
internal class SettingsRowEnv(
    val context: android.content.Context,
    val textColor: androidx.compose.ui.graphics.Color,
    val secondaryTextColor: androidx.compose.ui.graphics.Color,
    val display: SettingsDisplayState,
    val actions: SettingsActions,
    /** 索引组的索引统计。 */
    val index: SettingsIndexState,
    /** 索引组的「推荐模式」当前值。 */
    val currentRecommendMode: RecommendMode,
    /** 索引组「已看过的照片」张数。 */
    val seenCountShown: Int,
    /** 备份组：SDK ≥ 33 才显示「通知权限」行。 */
    val notificationEntryVisible: Boolean,
    /** 备份组：当前是否已授予通知权限。 */
    val notifyGranted: Boolean,
    /** 备份组：申请通知权限用的 launcher（只能在 composable 里创建，故由调用方传入）。 */
    val fluidCloudPermission: androidx.activity.compose.ManagedActivityResultLauncher<String, Boolean>,
    /** 「关于」组的品牌强调色。 */
    val accentColor: androidx.compose.ui.graphics.Color,
    val currentTheme: ThemeMode,
    val currentTopBarMode: TopBarDisplayMode,
    val onShowThemeSheet: () -> Unit,
    val onShowTopBarModeSheet: () -> Unit,
    val onShowWidgetGuideSheet: () -> Unit,
    val onShowRecommendModeSheet: () -> Unit,
    val onShowResetSeenDialog: () -> Unit,
    val onOpenNotificationPermission: () -> Unit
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
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_theme), listOf("主题", "深色", "浅色", "跟随系统", "外观", "夜间")) {
                    SettingsItem(
                        icon = Icons.Outlined.DarkMode,
                        iconTint = LqIconTint.Indigo, // Indigo
                        title = env.context.getString(R.string.settings_row_theme),
                        value = when (currentTheme) {
                            ThemeMode.SYSTEM -> context.getString(R.string.settings_env_theme_system)
                            ThemeMode.LIGHT -> context.getString(R.string.settings_env_theme_light)
                            ThemeMode.DARK -> context.getString(R.string.settings_env_theme_dark)
                            // 旧值降级，实际由「液态玻璃」开关控制
                            ThemeMode.LIQUID_GLASS -> context.getString(R.string.settings_env_theme_system)
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            env.onShowThemeSheet()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_top_bar), listOf("顶栏", "索引", "日期", "状态栏")) {
                    SettingsItem(
                        icon = Icons.Outlined.TextFormat,
                        iconTint = LqIconTint.Orange, // Orange
                        title = env.context.getString(R.string.settings_row_top_bar),
                        value = when (currentTopBarMode) {
                            TopBarDisplayMode.INDEX -> context.getString(R.string.settings_env_top_bar_index)
                            TopBarDisplayMode.DATE -> context.getString(R.string.settings_env_top_bar_date)
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            env.onShowTopBarModeSheet()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_display), listOf("网格", "列数", "缩略图", "图片大小")) {
                    SettingsItem(
                        icon = Icons.Outlined.Tune,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = env.context.getString(R.string.settings_row_display),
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
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_liquid_glass), listOf("玻璃", "模糊", "强度", "透明", "实验")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.Science,
                        iconTint = LqIconTint.IndigoPurple, // 靛蓝紫
                        title = env.context.getString(R.string.settings_row_liquid_glass),
                        badge = context.getString(R.string.settings_env_badge_experimental),
                        textColor = textColor,
                        checked = display.liquidGlassLabEnabled,
                        onCheckedChange = { enabled ->
                            HapticFeedback.lightTap(context)
                            if (enabled && Build.VERSION.SDK_INT < 33) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_env_toast_android13_required),
                                    Toast.LENGTH_SHORT
                                ).show()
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
                            glassIntensity <= 20 -> context.getString(R.string.settings_env_glass_intensity_ultra_clear)
                            glassIntensity >= 80 -> context.getString(R.string.settings_env_glass_intensity_full_color)
                            else -> context.getString(R.string.settings_env_glass_intensity_default)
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
                                // r906：320dp + 字号 2.0 实测值那侧差 2px 就换行（值单行需 514px、
                                // 文字框 512px）。标题让出内禀宽度即可，值保持单行不再折到下一行。
                                Text(
                                    context.getString(R.string.settings_env_glass_intensity_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    "$intensityLabel · $glassIntensity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.7f),
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            StyledSlider(
                                value = glassIntensity,
                                enabled = true,
                                activeColor = LqIconTint.IndigoPurple,
                                inactiveColor = secondaryTextColor.copy(alpha = 0.25f),
                                onValueChange = onGlassIntensityChange
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    context.getString(R.string.settings_env_glass_intensity_ultra_clear),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                                Text(
                                    context.getString(R.string.settings_env_glass_intensity_full_color),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                })
                // r595：从「实验室」迁入。小组件是桌面呈现，与主题/顶部显示同类。
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_widget), listOf("小组件", "桌面", "待整理", "widget")) {
                    val appWidgetManager = AppWidgetManager.getInstance(context)
                    val widgetComponent = ComponentName(context, TabulaWidgetProvider::class.java)
                    val widgetIds = appWidgetManager.getAppWidgetIds(widgetComponent)
                    val isWidgetAdded = widgetIds.isNotEmpty()
                    SettingsItem(
                        icon = Icons.Outlined.Widgets,
                        iconTint = LqIconTint.Green, // Green
                        title = env.context.getString(R.string.settings_row_widget),
                        value = if (isWidgetAdded) {
                            context.getString(R.string.settings_env_widget_added, widgetIds.size)
                        } else {
                            context.getString(R.string.settings_env_widget_add)
                        },
                        textColor = textColor,
                        secondaryTextColor = if (isWidgetAdded) LqIconTint.Green else secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            if (isWidgetAdded) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_env_widget_added_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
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
                            text = context.getString(R.string.settings_env_widget_note),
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
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_tag_organize), listOf("标签", "下滑", "弹层", "牌堆", "收纳")) {
                    SettingsItem(
                        icon = Icons.Outlined.SwipeRight,
                        iconTint = LqIconTint.Indigo, // Indigo
                        title = env.context.getString(R.string.settings_row_tag_organize),
                        value = when (display.tagSelectionMode) {
                            TagSelectionMode.SWIPE_AUTO -> context.getString(R.string.settings_env_tag_mode_swipe_auto)
                            TagSelectionMode.FIXED_TAP -> context.getString(R.string.settings_env_tag_mode_fixed_tap)
                            TagSelectionMode.LIST_POPUP -> context.getString(R.string.settings_env_tag_mode_list_popup)
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToTagOrganize()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_quick_action), listOf("快捷", "按钮", "上一张", "下一张", "长按", "拖动")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.TouchApp,
                        iconTint = LqIconTint.Green, // Green
                        title = env.context.getString(R.string.settings_row_quick_action),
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
                                text = context.getString(R.string.settings_env_quick_action_note),
                                color = secondaryTextColor.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                })
                // r596：只有快捷按钮开着时这一行才存在。原先靠手写 Divider 兜住，
                // 现在由 SettingsRows 按可见行生成分隔线，筛走也不会留悬空线。
                if (display.quickActionEnabled) {
                    add(SettingsRowSpec(env.context.getString(R.string.settings_row_reset_button), listOf("重置", "位置", "按钮", "拖动")) {
                        SettingsItem(
                            icon = Icons.Outlined.Refresh,
                            iconTint = LqIconTint.Orange, // Orange
                            title = env.context.getString(R.string.settings_row_reset_button),
                            value = "",
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = {
                                HapticFeedback.lightTap(context)
                                actions.onResetButtonPosition()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_env_reset_button_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    })
                }
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_vibration), listOf("振动", "声音", "静音", "触感", "音效")) {
                    SettingsItem(
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        iconTint = LqIconTint.Sky, // Light Blue
                        title = env.context.getString(R.string.settings_row_vibration),
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToVibrationSound()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_album_tags), listOf("图集", "标签", "隐藏", "排除", "相册")) {
                    SettingsItem(
                        icon = Icons.Outlined.VisibilityOff,
                        iconTint = LqIconTint.Amber, // Orange-yellow
                        title = env.context.getString(R.string.settings_row_album_tags),
                        value = run {
                            val total = display.hiddenAlbumCount + display.excludedAlbumCount
                            // task: plurals
                            if (total > 0) context.resources.getQuantityString(R.plurals.settings_env_album_tags_count, total, total) else ""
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
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_statistics), listOf("统计", "累计", "整理量", "数字")) {
                    SettingsItem(
                        icon = Icons.Outlined.Analytics,
                        iconTint = LqIconTint.Purple, // Purple
                        title = env.context.getString(R.string.settings_row_statistics),
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToStatistics()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_photo_library), listOf("照片", "数量", "库", "共")) {
                    SettingsItem(
                        icon = Icons.Outlined.Image,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = env.context.getString(R.string.settings_row_photo_library),
                        value = context.resources.getQuantityString(R.plurals.settings_env_photo_library_count, display.imageCount, display.imageCount),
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
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_recycle_bin), listOf("回收站", "删除", "清除", "恢复")) {
                    SettingsItem(
                        icon = Icons.Outlined.Delete,
                        iconTint = LqIconTint.Orange, // Orange
                        title = env.context.getString(R.string.settings_row_recycle_bin),
                        value = context.resources.getQuantityString(R.plurals.settings_env_recycle_bin_count, display.trashCount, display.trashCount),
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
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_about), listOf("关于", "版本", "更新", "版本号")) {
                    SettingsItem(
                        icon = Icons.Outlined.Info,
                        iconTint = accentColor,
                        title = env.context.getString(R.string.settings_row_about),
                        value = "v${BuildConfig.VERSION_NAME}",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToAbout()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_tutorial), listOf("教程", "怎么用", "帮助", "说明")) {
                    SettingsItem(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        iconTint = LqIconTint.Green, // Green
                        title = env.context.getString(R.string.settings_row_tutorial),
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToTutorial()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_onboarding), listOf("引导", "新手", "重看", "欢迎页")) {
                    SettingsItem(
                        icon = Icons.Outlined.Replay,
                        iconTint = LqIconTint.Indigo, // Indigo
                        title = env.context.getString(R.string.settings_row_onboarding),
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToOnboarding()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_support), listOf("支持", "捐赠", "打赏", "开发者")) {
                    SettingsItem(
                        icon = Icons.Outlined.Favorite,
                        iconTint = LqIconTint.Pink, // 粉红
                        title = env.context.getString(R.string.settings_row_support),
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

internal fun buildIndexRows(env: SettingsRowEnv, query: String): List<SettingsRowSpec> {
    // 与 r862/r863 同一套路：绑回同名局部量，搬出来的 UI 一行不改。
    val context = env.context
    val textColor = env.textColor
    val secondaryTextColor = env.secondaryTextColor
    val display = env.display
    val actions = env.actions
    val accentColor = env.accentColor
    // r864：索引组与备份组各自的额外输入（权限 launcher 与两个状态值）。
    val index = env.index
    val currentRecommendMode = env.currentRecommendMode
    val seenCountShown = env.seenCountShown
    val notificationEntryVisible = env.notificationEntryVisible
    val notifyGranted = env.notifyGranted
    val fluidCloudPermission = env.fluidCloudPermission
    val openNotificationPermission = env.onOpenNotificationPermission

    return buildList {
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_local_index), listOf("索引", "文字", "场景", "识别", "OCR", "搜索")) {
                    SettingsItem(
                        icon = Icons.Outlined.TextFormat,
                        iconTint = LqIconTint.Indigo, // Indigo
                        title = env.context.getString(R.string.settings_row_local_index),
                        // r584：长文案会把标题挤出屏幕，只给百分比短格式。
                        value = when {
                            index.ocrIndexableCount <= 0 && index.visionIndexableCount <= 0 ->
                                context.getString(R.string.settings_env_index_not_built)
                            index.ocrIndexedCount >= index.ocrIndexableCount &&
                                index.visionIndexedCount >= index.visionIndexableCount &&
                                index.ocrIndexableCount > 0 ->
                                context.getString(R.string.settings_env_index_completed)
                            else -> context.getString(
                                R.string.settings_env_index_progress,
                                index.ocrIndexedCount * 100 / index.ocrIndexableCount.coerceAtLeast(1),
                                index.visionIndexedCount * 100 / index.visionIndexableCount.coerceAtLeast(1)
                            )
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToOcrIndex()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_recommend_mode), listOf("推荐", "随机", "漫步", "相似", "排序", "新到旧")) {
                    SettingsItem(
                        icon = Icons.Outlined.Shuffle,
                        iconTint = LqIconTint.Purple, // Purple
                        title = env.context.getString(R.string.settings_row_recommend_mode),
                        value = when (currentRecommendMode) {
                            RecommendMode.RANDOM_WALK -> context.getString(R.string.settings_env_recommend_random_walk)
                            RecommendMode.SIMILAR -> context.getString(R.string.settings_env_recommend_similar)
                            RecommendMode.DATE_DESC -> context.getString(R.string.settings_env_recommend_date_desc)
                            RecommendMode.DATE_ASC -> context.getString(R.string.settings_env_recommend_date_asc)
                            RecommendMode.SIZE_DESC -> context.getString(R.string.settings_env_recommend_size_desc)
                            RecommendMode.SIZE_ASC -> context.getString(R.string.settings_env_recommend_size_asc)
                        },
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            env.onShowRecommendModeSheet()
                        }
                    )
                })
                // r455/r595：与推荐模式是同一件事的两面——推荐决定怎么抽，这里决定抽过的不再抽。
                // iOS 27 口径：重置收进这一行（右侧值即入口），不再单列一条重复项。
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_seen_photos), listOf("看过", "已浏览", "重置", "冷却", "排除")) {
                    SettingsItem(
                        icon = Icons.Outlined.Refresh,
                        iconTint = LqIconTint.Green,
                        title = env.context.getString(R.string.settings_row_seen_photos),
                        value = context.getString(R.string.settings_env_seen_photos_value, seenCountShown),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        showArrow = false,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            env.onShowResetSeenDialog()
                        }
                    )
                })
    }.matching(query, "搜索与索引")
}

internal fun buildBackupRows(env: SettingsRowEnv, query: String): List<SettingsRowSpec> {
    // 与 r862/r863 同一套路：绑回同名局部量，搬出来的 UI 一行不改。
    val context = env.context
    val textColor = env.textColor
    val secondaryTextColor = env.secondaryTextColor
    val display = env.display
    val actions = env.actions
    val accentColor = env.accentColor
    // r864：索引组与备份组各自的额外输入（权限 launcher 与两个状态值）。
    val index = env.index
    val currentRecommendMode = env.currentRecommendMode
    val seenCountShown = env.seenCountShown
    val notificationEntryVisible = env.notificationEntryVisible
    val notifyGranted = env.notifyGranted
    val fluidCloudPermission = env.fluidCloudPermission
    val openNotificationPermission = env.onOpenNotificationPermission

    return buildList {
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_nas_sync), listOf("nas", "同步", "备份", "备份盘", "webdav")) {
                    SettingsItem(
                        icon = Icons.Outlined.Cloud,
                        iconTint = LqColor.AccentBlue, // Blue
                        title = env.context.getString(R.string.settings_row_nas_sync),
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToNasSync()
                        }
                    )
                })
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_reminders), listOf("提醒", "通知", "每日", "每周")) {
                    SettingsItem(
                        icon = Icons.Outlined.Notifications,
                        iconTint = LqIconTint.Orange, // Orange
                        title = env.context.getString(R.string.settings_row_reminders),
                        value = "",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            actions.onNavigateToReminderSettings()
                        }
                    )
                })
                if (notificationEntryVisible) {
                    add(SettingsRowSpec(env.context.getString(R.string.settings_row_notification_permission), listOf("权限", "通知", "状态栏")) {
                        SettingsItem(
                            icon = Icons.Outlined.NotificationsActive,
                            iconTint = if (notifyGranted) LqIconTint.Green else LqIconTint.Red,
                            title = env.context.getString(R.string.settings_row_notification_permission),
                            value = env.context.getString(NotificationPermissionPolicy.statusTextRes(notifyGranted)),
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
                // r613：原名「模拟流体云」是 OPPO 专有说法，其它系统上根本不存在这个东西，
                // 且实现固定走 MediaSession —— 小米上会被渲染成音乐播放器（带 00:00 进度条）。
                // 改名「整理进度提醒」并改为全安卓通用实现，见 FluidCloudService 顶部注释。
                add(SettingsRowSpec(env.context.getString(R.string.settings_row_progress_reminder), listOf("通知", "状态栏", "剩余", "张数", "进度", "提醒")) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.Speed,
                        iconTint = LqIconTint.Indigo, // Indigo
                        title = env.context.getString(R.string.settings_row_progress_reminder),
                        textColor = textColor,
                        checked = display.fluidCloudEnabled,
                        onCheckedChange = { enabled ->
                            actions.onFluidCloudEnabledChange(enabled)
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
                            text = context.getString(R.string.settings_env_progress_reminder_note),
                            color = secondaryTextColor.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                })
    }.matching(query, "备份与提醒", "备份")
}
