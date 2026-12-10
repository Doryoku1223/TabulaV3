package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback

/** 视觉缩放（只走 graphicsLayer，不改布局尺寸）。 */
private const val VISUAL_SCALE = 0.9f

/**
 * r956：**全 App 唯一的开关**。
 *
 * ## 为什么要有它
 *
 * 改造前有 4 处直接写 Material3 `Switch`，参数各不相同：
 *
 * | 位置 | 缩放 | 高度 | 颜色 |
 * |---|---|---|---|
 * | `SettingsComponents`（设置行） | 0.85 | — | 金 |
 * | `SettingsComponents`（另一处） | 0.9 | **24dp** | 金 |
 * | `AlbumTagManagementScreen` | 0.85 | **20dp** | 金 |
 * | `PersonalizationScreen` | 0.9 | — | **蓝（有意）** |
 *
 * 两种缩放、两种高度、两种颜色 ⇒ 同一类控件在四页长得不一样。
 *
 * ## 顺带修掉一个真缺陷
 *
 * 那两处 `height(24.dp)` / `height(20.dp)` 把 Material 的 **48dp 最小触摸区**顶掉了
 * ——40dp / 20dp 的触摸带，手指点偏一点就没反应。`:398` 那处的注释早就写过这个坑，
 * 但另一处又原样踩了一次。
 *
 * 本组件把**触摸目标锁死在 [LqSwitchTouchTarget]**（48dp），缩放走 `graphicsLayer`
 * （`Modifier.scale` 只改绘制、不改布局），所以「看起来小、点起来够大」两者兼得。
 *
 * ## 颜色是参数，不是常量
 *
 * 设置页用金（`TabulaColors.EyeGold`）、个性化页用蓝（`LqColor.AccentBlue`）——
 * 这是**有意的设计差异**（个性化页演示 iOS 18 配色），统一的是尺寸与触摸区，
 * 不是把颜色抹平成一种。
 */
@Composable
fun LqSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** 选中态轨道色。默认品牌金；个性化页传系统蓝。 */
    accent: Color = TabulaColors.EyeGold,
    /** 切换时是否给一次轻触觉（设置行的开关一直是有的，别丢）。 */
    hapticOnToggle: Boolean = false
) {
    val context = LocalContext.current
    Box(
        modifier = modifier.size(LqSwitchTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        Switch(
            checked = checked,
            onCheckedChange = if (hapticOnToggle) {
                { value ->
                    HapticFeedback.lightTap(context)
                    onCheckedChange?.invoke(value)
                    Unit
                }
            } else {
                onCheckedChange
            },
            enabled = enabled,
            colors = lqGlassSwitchColors(accent),
            modifier = Modifier.scale(VISUAL_SCALE)
        )
    }
}

/**
 * 触摸目标边长。48dp 是 Material 的最小可点击尺寸——**不要为了"看起来小一点"去改它**，
 * 要更小就用 `VISUAL_SCALE`（视觉缩放不影响这里）。
 */
val LqSwitchTouchTarget = 48.dp
