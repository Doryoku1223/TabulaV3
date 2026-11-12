package com.tabula.v3.ui.components

import androidx.compose.ui.graphics.Color

/**
 * r464：玻璃强度（iOS 27 N5 滑块 0..100）到各视觉通道的映射——从 ModeToggle 抽出，
 * 让「默认档 50 正好落在 r450 真机验收过的通透度」这一保证有单测钉死（r451 留白补齐）。
 *
 * 分段语义（iOS 27 N5）：0 = ultra clear，50 = 系统默认（= r450 验收过的通透度），
 * 100 = fully tinted。分段映射保证默认档两侧线性、默认档值不变。
 *
 * 全部纯函数；调用方（ModeToggle 等）只做 Compose 包装。
 */
/** 玻璃强度线性插值（t 已归一到 0..1）。 */
internal fun glassMix(start: Float, end: Float, t: Float): Float =
    start + (end - start) * t.coerceIn(0f, 1f)

/** 玻璃强度归一（0..100 → 0..1，越界 coerce）。 */
internal fun glassIntensityNormalized(raw: Int): Float = raw.coerceIn(0, 100) / 100f

/**
 * 真 backdrop 玻璃的染色 alpha。
 * 锚点（浅色）：0 → 0.03（ultra clear）、50 → 0.08（r450 默认档）、100 → 0.34（fully tinted）。
 * 深色整体 +0.02（深底下需要稍高的白度才可见）。
 */
internal fun glassTintAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    (if (intensity <= 0.5f) {
        glassMix(0.03f, 0.08f, intensity / 0.5f)
    } else {
        glassMix(0.08f, 0.34f, (intensity - 0.5f) / 0.5f)
    }) + if (isDarkTheme) 0.02f else 0f

/** r451 / iOS 27 N4 暗化边缘 alpha。 */
internal fun glassDarkEdgeAlpha(intensity: Float): Float = glassMix(0.10f, 0.34f, intensity)

/** r451 / iOS 27 N4 specular 高光边 alpha（深浅不同基线）。 */
internal fun glassBrightEdgeAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) glassMix(0.35f, 0.60f, intensity) else glassMix(0.55f, 0.85f, intensity)

/** 上缘柔光 alpha（N4 更亮高光的强度联动）。 */
internal fun glassHighlightTopAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) glassMix(0.10f, 0.28f, intensity) else glassMix(0.45f, 0.85f, intensity)

/** N11 随内容翻明暗的自适应 tint：只翻转色相，alpha 沿用调用方（强度滑块 N5）。 */
internal fun glassAdaptiveTint(baseTint: Color, contentLuma: Float?): Color {
    if (contentLuma == null) return baseTint
    return when {
        contentLuma > 0.6f -> baseTint.copy(red = 0f, green = 0f, blue = 0f)
        contentLuma < 0.3f -> baseTint.copy(red = 1f, green = 1f, blue = 1f)
        else -> baseTint
    }
}
