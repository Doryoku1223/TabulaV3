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

    /** 整屏底的三段渐层（顶 → 底）。 */
    fun stops(dark: Boolean): List<Color> =
        if (dark) listOf(DarkTop, DarkMiddle, DarkBottom)
        else listOf(LightTop, LightMiddle, LightBottom)
}
