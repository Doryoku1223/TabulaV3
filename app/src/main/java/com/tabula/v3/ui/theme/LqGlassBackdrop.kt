package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r974：液态玻璃**整屏底**的三段渐层 + 右下暗部（共 7 色）。
 *
 * 为什么单独一个对象、不并进 [LqPalette]：调色板每个角色都是「页面上的面」，
 * 而这里的七个值是**一整块绘制背景的配方** —— 三段必须是同一族的连续明度，
 * 拆成三个调色板角色后每套 spec 都要同时改三个才不会断层，换不来任何页面好处。
 * 与 [LqViewerTone] / [LqSurfaceTone] 同一个理由：固定配方不进调色板。
 *
 * 取值逐位搬自 `LiquidGlass.kt` 的原字面量，换令牌后逐像素不变。
 * 注释里的历史（r391 去饱和 / r413 改明度流动 / r436 提亮末档 / r441 撤暖紫）
 * 保留在原文件 `Modifier.liquidGlassBackdrop` 上，改色前先读那一段。
 */
object LqGlassBackdrop {

    /** 深色档渐层：低饱和藏青，顶最暗、底最亮。 */
    val DarkTop = Color(0xFF0A0D14)
    val DarkMiddle = Color(0xFF121828)
    val DarkBottom = Color(0xFF191C2E)

    /** 浅色档渐层：白 → 冷灰，跨度约 13% 明度（r436 提亮末档后的值）。 */
    val LightTop = Color(0xFFFFFFFF)
    val LightMiddle = Color(0xFFE9ECF1)
    val LightBottom = Color(0xFFDDE1E8)

    /**
     * 右下暗部：与左上纯白高光形成明暗对流。
     * r441 从 #9FA3AD 换成这一档，页面底部才不再发灰。
     */
    val Shade = Color(0xFFC4C8D0)

    // ===== r975：物理玻璃（PhysicalLiquidGlass）的 5 个配方色 =====
    // 与上面七色同性质：一整块玻璃**绘制配方**的一部分，明暗同值、不进调色板。

    /** 玻璃面的中性底色（`PhysicalLiquidGlassConfig.tintColor` 的默认值）。 */
    val TintNeutral = Color(0xFFF0F0F2)

    /** iOS 系统分隔线灰（自带 alpha `0x4D` ≈ 30%）：玻璃面内壁的那条细线。 */
    val Separator = Color(0x4D3C3C43)

    /** 右下冷光：让面板两端读得出「光从左边来」。 */
    val HighlightBlue = Color(0xFFA9DBFF)

    /** 色散边（右下）：只留 7%，要在深色下才看得出。 */
    val HighlightCyan = Color(0xFF7FE3FF)

    /** 色散边（左上）：只留 6%，与 [HighlightCyan] 反向错位。 */
    val HighlightPink = Color(0xFFFF9BD1)

    /** 整屏底的三段渐层（顶 → 底）。 */
    fun stops(dark: Boolean): List<Color> =
        if (dark) listOf(DarkTop, DarkMiddle, DarkBottom)
        else listOf(LightTop, LightMiddle, LightBottom)
}
