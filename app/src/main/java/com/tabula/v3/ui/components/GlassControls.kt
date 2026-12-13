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
import com.tabula.v3.ui.theme.LqSurfaceTone

/**
 * 图标底块（r394 立，r433 改材质）：玻璃主题下保留 32dp 底框，但不再是「实心白片」。
 *
 * r433 用户原话：「图标还是要有玻璃材质的底框」。此前浅色 0.55 + 白边 0.75 接近实心，
 * 在玻璃分组里像一块贴上去的白塑料 ⇒ 降到 0.30 + 细边 0.48：仍是可辨的玻璃块，
 * 但能透出底下的渐变与面板高光。深色同步 0.10→0.16 / 0.18→0.26（深底上略提才看得见）。
 *
 * 共享构件，同时服务设置页图标块、AlbumChips 药丸、回收站动作条按钮 —— 三处一起对齐。
 */
@Composable
fun lqGlassChipColor(tint: Color): Color {
    if (!LocalLiquidGlassEnabled.current) return tint.copy(alpha = 0.15f)
    // r441 三稿：
    // - 白 0.30 压在白卡上 = 白上加白，底框消失
    // - 冷灰 0.10 能看见，但读成「脏灰块」（用户说的「脏」）
    // ⇒ 改用**图标同色系的极淡底**：有颜色才看得见，但 0.12 足够淡、不发脏，
    //    且和图标本身同色，观感比灰块干净。
    return tint.copy(alpha = if (LocalIsDarkTheme.current) 0.22f else 0.12f)
}

/**
 * 图标底块的细边。非玻璃主题下不加边，保持原来的纯色块观感。
 */
@Composable
fun Modifier.lqGlassChip(shape: Shape): Modifier {
    if (!LocalLiquidGlassEnabled.current) return this
    val borderColor = if (LocalIsDarkTheme.current) {
        Color.White.copy(alpha = 0.26f)
    } else {
        Color.White.copy(alpha = 0.48f)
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
            uncheckedTrackColor = LqSurfaceTone.SwitchTrackOff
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
        // r640（用户报障⑩）：浅色液态玻璃下关闭态原是「白 55% 轨道 + 白拇指 + 35% 淡边」——
        // 白上白，整个开关融进白色玻璃卡片（用户实锤「关闭情况下就看不清楚」）。
        // 改实色浅灰轨道（iOS 关闭态同款 E9E9EB，与非玻璃分支一致）+ 边框加深：
        // 灰轨道上的白拇指 = 高对比，开/关状态一眼可辨；玻璃质感由卡片本身承担。
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent.copy(alpha = 0.55f),
            checkedBorderColor = Color.White.copy(alpha = 0.85f),
            checkedIconColor = Color.White,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = LqSurfaceTone.SwitchTrackOff,
            uncheckedBorderColor = LqSurfaceTone.Stroke.copy(alpha = 0.55f),
            uncheckedIconColor = Color.Transparent
        )
    }
}

// r431：删除 r427 引入的 LocalSettingsBackdrop（staticCompositionLocalOf<LayerBackdrop?>）。
// 全库无任何 provider / 读取点，只是 POC 遗留空壳；其类型来自已移除的 Kyant0/Backdrop 依赖。
