package com.tabula.v3.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 「Native」设计系统的**唯一 token 源**（DESIGN.md §0 / §10.1）。
 *
 * 规矩：
 * - 颜色、圆角、间距、字号、动效、玻璃材质、氛围背景**只在这里定义一次**；
 *   页面里不许再写死十六进制、圆角数值、阴影参数。
 * - `LqColor` / `LqRadius` / `LqFont` 仍是全仓在用的对外 API，但取值**转发**到这里，
 *   所以"改一档 = 全 App 一起改"继续成立。
 * - 硬规则（来自上游）：暖白画布 + 顶部冷雾与一处暖光；内容只落在玻璃面板上；
 *   一个色相（琥珀）每屏 2–4 处；figure 用 500 字重 + 灰色小单位；圆角只有 8 / 24 / 26 / 28 / 胶囊 / 圆。
 */
object NativeDesign {

    // ===== 颜色：浅色档 =====
    val CanvasLight = Color(0xFFF6F6F4)
    val WellLight = Color(0xFFECECE9)
    val WellStrongLight = Color(0xFFE4E4E0)
    val HairlineLight = Color(0xFFDCDCD8)
    val InkLight = Color(0xFF111113)
    val Ink2Light = Color(0xFF6E6E73)
    val Ink3Light = Color(0xFFB4B4B9)
    val TintLight = Color(0xFFB4791F)
    val GlowLight = Color(0xFFF2C97A)
    val MistLight = Color(0xFFDCE5EB)
    val ClearLight = Color(0xFFF3EFE8)
    val DiscLight = Color(0xFFFFFBF0)

    // ===== 颜色：深色档 =====
    val CanvasDark = Color(0xFF0B0B0D)
    val WellDark = Color(0xFF2A2A2E)
    val WellStrongDark = Color(0xFF323236)
    val HairlineDark = Color(0xFF303034)
    val InkDark = Color(0xFFF5F5F7)
    val Ink2Dark = Color(0xFF98989F)
    val Ink3Dark = Color(0xFF4A4A50)
    val TintDark = Color(0xFFE9B45C)
    val GlowDark = Color(0xFFF3CB84)
    val MistDark = Color(0xFF141A20)

    /** 浅色：72% 白叠在画布上，读作 #FBFBFA；深色：60% 的 2C2C30 叠在 #0B0B0D 上 ≈ #1E1E22。 */
    fun glass(dark: Boolean): Color =
        if (dark) Color(0xFF2C2C30).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.72f)

    /** 叠在景物上、要透出顶部天空的那一块（hero 页的第一块面板）。 */
    fun glassClear(dark: Boolean): Color =
        if (dark) Color(0xFF2C2C30).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.50f)

    /** 没有模糊能力时的兜底玻璃：把 alpha 提上去，仍比实色纸面透气。 */
    fun glassOpaque(dark: Boolean): Color =
        if (dark) Color(0xFF1E1E22) else Color(0xFFFBFBFA)

    /** 面板顶部亮边（0.5pt，95% → 25%）。深色档 18% → 4%。 */
    fun rim(dark: Boolean): Brush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.18f else 0.95f),
            Color.White.copy(alpha = if (dark) 0.04f else 0.25f)
        )
    )

    fun canvas(dark: Boolean): Color = if (dark) CanvasDark else CanvasLight
    fun well(dark: Boolean): Color = if (dark) WellDark else WellLight
    fun wellStrong(dark: Boolean): Color = if (dark) WellStrongDark else WellStrongLight
    fun hairline(dark: Boolean): Color = if (dark) HairlineDark else HairlineLight
    fun ink(dark: Boolean): Color = if (dark) InkDark else InkLight
    fun ink2(dark: Boolean): Color = if (dark) Ink2Dark else Ink2Light
    fun ink3(dark: Boolean): Color = if (dark) Ink3Dark else Ink3Light
    fun tint(dark: Boolean): Color = if (dark) TintDark else TintLight
    fun glow(dark: Boolean): Color = if (dark) GlowDark else GlowLight
    fun mist(dark: Boolean): Color = if (dark) MistDark else MistLight

    /** 危险色：全 App 唯一的第二色相，只用于删除/隔离这类不可逆动作。 */
    val DangerLight = Color(0xFFC2452D)
    val DangerDark = Color(0xFFE06A52)

    // ===== 圆角（上游硬规则：8 与 24 之间不许出现任何值）=====

    /** 8dp：色带、行内图片。 */
    val RadiusRibbon = 8.dp

    /** 24dp：瓦片、单行面板、快捷动作。 */
    val RadiusTile = 24.dp

    /** 26dp：列表面板。 */
    val RadiusPanel = 26.dp

    /** 28dp：hero / 图表面板 / 弹层。 */
    val RadiusHero = 28.dp

    /** 胶囊与圆。 */
    val RadiusFull = 9999.dp

    /** 进度条轨道。 */
    val RadiusTrack = 4.dp

    fun shape(radius: Dp): Shape = RoundedCornerShape(radius)
    fun tileShape(): Shape = RoundedCornerShape(RadiusTile)
    fun panelShape(): Shape = RoundedCornerShape(RadiusPanel)
    fun heroShape(): Shape = RoundedCornerShape(RadiusHero)
    fun capsule(): Shape = RoundedCornerShape(RadiusFull)

    // ===== 间距（pt ≈ dp，本项目一律按 dp 用）=====
    val PageMarginHero = 20.dp
    val PageMarginList = 16.dp
    val PanelGap = 14.dp
    val PanelGapTight = 12.dp
    val PanelPad = 18.dp
    val HeroToPanel = 46.dp
    val RowHeight = 54.dp
    val RowHeightTwoLine = 66.dp
    val ToolbarCircle = 44.dp
    val PrimaryButtonHeight = 50.dp
    val TabBarHeight = 62.dp

    // ===== 字号（DESIGN.md §3 原表；本项目 Body 仍用 15sp，见 §10.5 偏差 1）=====
    object Type {
        val HeroFigure: TextUnit = 96.sp
        val HeroUnit: TextUnit = 38.sp
        val PanelFigure: TextUnit = 64.sp
        val PanelUnit: TextUnit = 26.sp
        val TileFigure: TextUnit = 36.sp
        val TileUnit: TextUnit = 17.sp
        val LargeTitle: TextUnit = 34.sp
        val KeyWord: TextUnit = 26.sp
        val Statement: TextUnit = 20.sp
        val RowTitle: TextUnit = 17.sp
        val Label: TextUnit = 15.sp
        val SubLine: TextUnit = 15.sp
        val StampLabel: TextUnit = 13.sp
        val TabLabel: TextUnit = 10.sp
    }

    // ===== 动效 =====
    object Motion {
        const val PanelEnterMs = 300
        const val FigureCountUpMs = 400
        const val TabPillMs = 250
        const val PressedScale = 0.97f
        const val PressedAlpha = 0.7f
    }

    /**
     * 玻璃面板：填充 + 顶部亮边 + 系统里**唯一**那层软阴影（0 10 30 rgba(17,17,19,0.07)）。
     *
     * 用 `drawBehind` 画 0.5dp 的渐变描边，而不是 `Modifier.border` —— 后者只能单色，
     * 而"被上方光点亮"的竖渐变是这套风格的关键细节。
     */
    // ===== 氛围背景 =====

    /** 上游的三档：Quiet（列表/设置）、Scenic（hero/详情）、WarmScenic（傍晚/庆祝）。 */
    enum class Atmosphere { Quiet, Scenic, WarmScenic }

    /**
     * 画布 + 顶部冷雾 + 一处暖光。**每一屏都要有**——平底色是这个风格最常见的丢失方式。
     *
     * 实现与上游 §4 一一对应：
     * - Quiet：画布；顶部 330dp 冷雾 90% → 0；右上 (92% 宽, 85dp) 半径 250dp 的暖光 34% → 0。
     * - Scenic：顶部 580dp 冷雾 → 米白（56%）→ 画布（82%）；暖光半径取半屏宽、55% → 0，中心放 30dp 米白圆点。
     * - WarmScenic：同 Scenic，但顶部改黄昏色，暖光更大更低。
     */
    /**
     * 数值 + 单位：数字大、单位约 40% 并压在基线上，单位取 Ink 2。
     * 上游明确「figure 用 500 字重、不要 700」，所以这里不提供粗体入口。
     */
    @Composable
    fun NativeFigure(
        value: String,
        unit: String?,
        dark: Boolean,
        modifier: Modifier = Modifier,
        figureSize: TextUnit = Type.PanelFigure,
        unitSize: TextUnit = Type.PanelUnit
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = modifier,
            verticalAlignment = androidx.compose.ui.Alignment.Bottom
        ) {
            androidx.compose.material3.Text(
                text = value,
                color = ink(dark),
                fontSize = figureSize,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                letterSpacing = (-0.025f * figureSize.value).sp,
                lineHeight = figureSize * 1.05f,
                maxLines = 1
            )
            if (!unit.isNullOrEmpty()) {
                androidx.compose.material3.Text(
                    text = unit,
                    color = ink2(dark),
                    fontSize = unitSize,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    lineHeight = unitSize * 1.05f,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 3.dp, bottom = (figureSize.value * 0.06f).dp)
                )
            }
        }
    }

    /** 对比度自检用：给 token 改动跑护栏时用得到（WCAG AA 4.5:1）。 */
    fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return if (la > lb) la / lb else lb / la
    }
}

fun Modifier.nativeGlass(
    dark: Boolean,
    radius: Dp = NativeDesign.RadiusPanel,
    clear: Boolean = false,
    withShadow: Boolean = true
): Modifier {
    val shape = RoundedCornerShape(radius)
    var m = this
    if (withShadow) {
        m = m.shadow(
            elevation = 10.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(0xFF111113).copy(alpha = 0.07f),
            spotColor = Color(0xFF111113).copy(alpha = 0.07f)
        )
    }
    return m
        .clip(shape)
        .background(if (clear) NativeDesign.glassClear(dark) else NativeDesign.glass(dark), shape)
        .nativeRim(dark, radius)
}

/**
 * 只加一圈「被上方光点亮」的 0.5dp 渐变描边（已有底色时用）。
 * 用 drawRoundRect 而不是 `Modifier.border`：后者只能单色，而竖渐变是这套风格的关键细节。
 */
fun Modifier.nativeRim(dark: Boolean, radius: Dp = NativeDesign.RadiusPanel): Modifier =
    this.drawBehind {
        drawRoundRect(
            brush = NativeDesign.rim(dark),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx(), radius.toPx()),
            style = Stroke(width = 0.5.dp.toPx())
        )
    }

fun Modifier.nativeAtmosphere(
    dark: Boolean,
    style: NativeDesign.Atmosphere = NativeDesign.Atmosphere.Quiet,
    alpha: Float = 1f
): Modifier = this.drawBehind {
    if (alpha <= 0.001f) return@drawBehind
    val w = size.width
    val h = size.height
    val canvasColor = NativeDesign.canvas(dark)
    val glowColor = NativeDesign.glow(dark)
    val mistColor = NativeDesign.mist(dark)

    drawRect(canvasColor, alpha = alpha)

    when (style) {
        NativeDesign.Atmosphere.Quiet -> {
            val mistH = 330.dp.toPx().coerceAtMost(h)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(mistColor.copy(alpha = if (dark) 0.55f else 0.90f), Color.Transparent),
                    startY = 0f,
                    endY = mistH
                ),
                alpha = alpha
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = if (dark) 0.16f else 0.34f), Color.Transparent),
                    center = Offset(w * 0.92f, 85.dp.toPx()),
                    radius = 250.dp.toPx()
                ),
                radius = 250.dp.toPx(),
                center = Offset(w * 0.92f, 85.dp.toPx()),
                alpha = alpha
            )
        }

        NativeDesign.Atmosphere.Scenic, NativeDesign.Atmosphere.WarmScenic -> {
            val topColor = if (style == NativeDesign.Atmosphere.WarmScenic) {
                if (dark) Color(0xFF241B0E) else Color(0xFFF4E2C8)
            } else {
                mistColor
            }
            val scenicH = 580.dp.toPx().coerceAtMost(h)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        topColor.copy(alpha = if (dark) 0.55f else 0.0f),
                        if (dark) Color.Transparent else NativeDesign.ClearLight.copy(alpha = 0f),
                        canvasColor
                    ),
                    startY = 0f,
                    endY = scenicH
                ),
                alpha = alpha
            )
            // 冷雾单独一层：Scenic 从顶部往下 0% 起已经由上面那层给足，这里补左上角的冷
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, Color.Transparent),
                    startY = 0f,
                    endY = scenicH * 0.56f
                ),
                alpha = alpha * if (dark) 0.5f else 0.55f
            )
            val glowRadius = (w * 0.5f) * if (style == NativeDesign.Atmosphere.WarmScenic) 1.56f else 1f
            val glowCenter = Offset(
                x = w * if (style == NativeDesign.Atmosphere.WarmScenic) 0.5f else 0.80f,
                y = if (style == NativeDesign.Atmosphere.WarmScenic) 300.dp.toPx() else 175.dp.toPx()
            )
            val centerAlpha = when (style) {
                NativeDesign.Atmosphere.WarmScenic -> 0.85f
                else -> 0.55f
            } * if (dark) 0.5f else 1f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = centerAlpha),
                        glowColor.copy(alpha = centerAlpha * 0.3f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = glowCenter,
                alpha = alpha
            )
            if (style != NativeDesign.Atmosphere.WarmScenic) {
                // 光源中心那颗 30dp 的米白圆点（只在 Scenic 有）
                drawCircle(
                    color = NativeDesign.DiscLight.copy(alpha = if (dark) 0.10f else 0.9f),
                    radius = 15.dp.toPx(),
                    center = glowCenter,
                    alpha = alpha
                )
            }
        }
    }
}
