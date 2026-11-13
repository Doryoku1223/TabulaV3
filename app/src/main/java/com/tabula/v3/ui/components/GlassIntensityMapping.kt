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

/**
 * r451 / iOS 27 N4 specular 高光边 alpha（深浅不同基线）。
 *
 * ⚠️ r483 下调（浅 0.55..0.85 → 0.30..0.55；深 0.35..0.60 → 0.22..0.40）：
 * 真机放大取证发现胶囊内部几乎读不出背后内容 —— 原来的亮边 + 上缘柔光把所有
 * 白都叠在「脸」上，玻璃的通透被自己的高光糊掉。iOS 的 specular 是**细窄边缘**，
 * 不是整面白雾；高光该在 border 上，不该在面色里。
 */
internal fun glassBrightEdgeAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) glassMix(0.22f, 0.40f, intensity) else glassMix(0.30f, 0.55f, intensity)

/**
 * 上缘柔光 alpha（N4 更亮高光的强度联动）。
 *
 * ⚠️ r483 大幅下调（浅 0.45..0.85 → 0.05..0.16；深 0.10..0.28 → 0.03..0.10）：
 * 原默认档 50 时浅色顶部是 **white 0.65** —— 相当于往整块玻璃脸上刷了 65% 白漆，
 * 这是「像白卡」的第二个机制原因（第一个是染色 >0.16，见 glassTintAlpha 注释）。
 * iOS 玻璃面上只有极淡的顶部提亮，厚度感交给折射与边缘。
 */
internal fun glassHighlightTopAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) glassMix(0.03f, 0.10f, intensity) else glassMix(0.05f, 0.16f, intensity)

/** N11 随内容翻明暗的自适应 tint：只翻转色相，alpha 沿用调用方（强度滑块 N5）。 */
internal fun glassAdaptiveTint(baseTint: Color, contentLuma: Float?): Color {
    if (contentLuma == null) return baseTint
    return when {
        contentLuma > 0.6f -> baseTint.copy(red = 0f, green = 0f, blue = 0f)
        contentLuma < 0.3f -> baseTint.copy(red = 1f, green = 1f, blue = 1f)
        else -> baseTint
    }
}
