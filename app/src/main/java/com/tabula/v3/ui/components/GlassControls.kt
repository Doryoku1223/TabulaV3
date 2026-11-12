package com.tabula.v3.ui.components

import androidx.compose.foundation.border
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.kyant.backdrop.backdrops.LayerBackdrop

/**
 * 图标底块（r394）：玻璃主题下不再是「彩色淡底方块」，而是同一块小白玻璃 + 细白边，
 * 只有图标本身保留颜色 —— 这样它和设置卡片是同一套材质语言。
 */
@Composable
fun lqGlassChipColor(tint: Color): Color {
    if (!LocalLiquidGlassEnabled.current) return tint.copy(alpha = 0.15f)
    return if (LocalIsDarkTheme.current) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
}

/**
 * 图标底块的细边。非玻璃主题下不加边，保持原来的纯色块观感。
 */
@Composable
fun Modifier.lqGlassChip(shape: Shape): Modifier {
    if (!LocalLiquidGlassEnabled.current) return this
    val borderColor = if (LocalIsDarkTheme.current) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.75f)
    }
    return border(1.dp, borderColor, shape)
}

/**
 * 开关配色（r394）：干掉 iOS 那套黄/灰实心开关。
 *
 * 玻璃主题下轨道变成半透明白（开时带一层主题色的淡染），开关边框用白/灰细线，
 * 滑块始终是白色 —— 与卡片、图标块同一套「白玻璃 + 细边」语言。
 * 非玻璃主题返回原来的配色，普通外观零改动。
 */
@Composable
fun lqGlassSwitchColors(accent: Color): SwitchColors {
    if (!LocalLiquidGlassEnabled.current) {
        return SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0xFFE9E9EB)
        )
    }

    val isDark = LocalIsDarkTheme.current
    return if (isDark) {
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent.copy(alpha = 0.55f),
            checkedBorderColor = Color.White.copy(alpha = 0.45f),
            checkedIconColor = Color.White,
            uncheckedThumbColor = Color.White.copy(alpha = 0.92f),
            uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
            uncheckedBorderColor = Color.White.copy(alpha = 0.30f),
            uncheckedIconColor = Color.Transparent
        )
    } else {
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent.copy(alpha = 0.55f),
            checkedBorderColor = Color.White.copy(alpha = 0.85f),
            checkedIconColor = Color.White,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color.White.copy(alpha = 0.55f),
            uncheckedBorderColor = Color(0xFF7C8698).copy(alpha = 0.35f),
            uncheckedIconColor = Color.Transparent
        )
    }
}

/**
 * r427 POC：设置页主页的 LayerBackdrop 实例通过 CompositionLocal 下发，
 * SettingsGroup 玻璃分支有值时走 Kyant0/Backdrop 库路径（真模糊+折射）。
 */
val LocalSettingsBackdrop = androidx.compose.runtime.staticCompositionLocalOf<LayerBackdrop?> { null }
