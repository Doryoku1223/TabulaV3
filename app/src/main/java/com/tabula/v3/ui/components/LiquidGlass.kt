package com.tabula.v3.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqGlassBackdrop

/**
 * CompositionLocal 用于判断是否启用液态玻璃主题
 */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

/**
 * r451 / iOS 27：Liquid Glass 强度（0 = ultra clear，50 = 系统默认，100 = fully tinted）。
 * 对应 iOS 27「设置 → 外观 → Liquid Glass」的透明度滑块。
 * 只作用于控件层真玻璃（BackdropGlassSurface / ModeToggle），内容层不读它。
 */
val LocalLiquidGlassIntensity = staticCompositionLocalOf { 50 }

/** 强度滑块的写入口，由 MainActivity 提供（写 SharedPreferences + 触发重组）。 */
val LocalGlassIntensityChange = staticCompositionLocalOf<(Int) -> Unit> { {} }

/**
 * 卡片底色（r390）：玻璃开启时改成半透明白，让渐变能透上来；关闭时保持原来的纯色卡片。
 */
@Composable
fun lqCardColor(isDark: Boolean): Color =
    // r495（Q3 纸面层次，用户拍板 A）：内容层卡片**玻璃态也用实色纸面**——
    // 原玻璃态是 White 0.08/0.16 半透明，流动底会透进卡片，与「内容层不抢玻璃风头」
    // 的 Q3 语义相悖。玻璃感只保留在胶囊/顶栏/弹层（N8/N5），内容层纸面化。
    com.tabula.v3.ui.theme.LqColor.card(isDark)

/**
 * 弹层/底部面板底色（r390）：玻璃下也不能太透，否则下面照片文字全糊上来，
 * 所以用高 alpha 的半透明而不是卡片的 0.08。
 *
 * r593（用户报障「夜间模式下整理范围的时间页文字看不清，特别是小字」）：
 * 原实现对**深色也返回白底**（`White.copy(alpha = 0.72f)`），但弹层里的文字一律取
 * `LqColor.primaryText(isDark)`＝白色、小字取 `secondaryText()`＝#B0B0B0 ⇒ 深色下变成
 * **白底 + 白字/浅灰字**，月份下钻的折叠年份行（2025/2024/2023）几乎读不出来。
 * 这不是一处笔误：`lqSheetColor` 的 5 个调用点（月份下钻、图集选择、图集页弹层、
 * 设置页三个主题/顶栏弹窗、通用确认框）全部是这个组合，所以改 token 一处全绿，
 * 不去逐页调文字色（那样迟早再漏一页）。
 *
 * 深色给 #1C1C1E（与卡片同色系）0.90：弹层本身不接 backdrop 模糊（见 LqConfirmDialog 注释），
 * 太透会把背后的亮照片糊成灰饼，白字反而更糊。
 */
@Composable
fun lqSheetColor(isDark: Boolean): Color =
    sheetSurfaceColor(isDark, LocalLiquidGlassEnabled.current)

/**
 * [lqSheetColor] 的纯函数版（r593）：把「深色必须暗底」这条做成可单测的判据。
 *
 * 报障现场：深色下折叠的年份行（2025/2024/2023）是浅灰底 + 白字/#B0B0B0 小字，
 * 小字对比度最低。根因就是这里对深色也返回白底。护栏见 `SheetSurfaceColorTest`。
 */
fun sheetSurfaceColor(isDark: Boolean, glassEnabled: Boolean): Color = when {
    !glassEnabled -> com.tabula.v3.ui.theme.LqColor.card(isDark)
    // r974：深色档取深色卡片同值（#1C1C1E），只叠 0.90 的不透明度。
    isDark -> LqColor.card(true).copy(alpha = 0.90f)
    else -> Color.White.copy(alpha = 0.84f)
}

/**
 * 页面底色（r390）：液态玻璃开启时铺整屏渐变，否则保留原来的纯色底。
 *
 * 全屏页面统一走这里，避免「有的页有渐变、有的页还是白底」的半成品观感。
 */
@Composable
fun lqScreenBackground(isDark: Boolean, fallback: Color): Modifier =
    if (LocalLiquidGlassEnabled.current) Modifier.liquidGlassBackdrop(isDark)
    else Modifier.background(fallback)

/**
 * 设置页族专用底色（r433）：纯色底始终铺着，玻璃渐变按 alpha 淡入/淡出。
 *
 * 为什么不用 [lqScreenBackground]：那个是 if/else 硬切，用户在实验室拨「液态玻璃主题」
 * 开关时，整页底色会从纯灰「啪」地跳成渐变。这里让渐变层 220ms 淡入，
 * 与 [SettingsGroup] 的 Crossfade 同步，开关切换才「过渡自然」。
 *
 * 布局零变化：仍是同一个背景层，只是绘制方式从「二选一」改成「叠一层」。
 */
@Composable
fun Modifier.settingsScreenBackground(isDark: Boolean, fallback: Color): Modifier {
    val glass = LocalLiquidGlassEnabled.current
    val alpha by animateFloatAsState(
        targetValue = if (glass) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "settingsScreenBg"
    )
    return this
        .background(fallback)
        .liquidGlassBackdrop(isDark, alpha)
}

/**
 * 液态玻璃主题的整屏底：底层线性渐变 + 两枚径向光晕。
 *
 * 纯 Compose 绘制，不依赖 RenderEffect / AGSL，所有设备都不会黑屏。
 * 玻璃面板靠这层渐变提供可读的明暗差；普通主题不要用。
 */
fun Modifier.liquidGlassBackdrop(isDark: Boolean, alpha: Float = 1f): Modifier = drawBehind {
    // r433：alpha 供「玻璃开/关」过渡用 —— 设置页底层始终铺纯色，渐变按 alpha 淡入，
    // 避免开关一拨底色从纯灰「啪」地跳成渐变。默认 1f，其余页面零变化。
    if (alpha <= 0.001f) return@drawBehind
    // r391：底色去饱和。之前是蓝紫渐变（#6D7FE8→#A8C0FF）+ 强光斑，
    // 玻璃面板只有 10% 白，底下的蓝紫整片透上来，观感就成了「发蓝、发花」。
    // 现在浅色用近白冷灰、只留一点点紫；深色压成低饱和藏青。
    //
    // r413（用户报「玻璃/非玻璃混杂、板块大面积不透明」拍板方案 A 修正版）：
    // 本质 = 浅色底下（近白）+ 面板白填充叠一起，玻璃的「透」无从体现。
    // 用户要求底色**保持无彩** ⇒ 改用「明度流动」：底面用白→中灰的大起伏
    // （明度差 ~10%，肉眼可见的流动），面板叠上去才有「透到底面不同区域」的可感性。
    // 左上光斑改纯白强、右下光斑改中性灰（原暖紫去掉——无彩要求）。
    // r974：三段渐层与右下暗部收进 `LqGlassBackdrop`（固定配方，不进调色板）。
    // 取值逐位不变；改色前读 `LqGlassBackdrop` 的类注释。
    // r436（用户报「底色偏灰发脏」）：浅色末档已从 CDD1D9 提到 DDE1E8。
    // ⚠️ 这是全局底色，13 个玻璃页会一起变。
    val base = LqGlassBackdrop.stops(isDark)
    drawRect(Brush.linearGradient(base), alpha = alpha)

    // 左上高光：纯白，明度流动的主光源
    drawRect(
        Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.08f else 0.9f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.18f, size.height * 0.06f),
            radius = size.maxDimension * 0.85f
        ),
        alpha = alpha
    )

    // 右下暗部：与左上白形成明暗对流（无彩，无暖紫）
    // r441（用户报「玻璃脏脏的、带点灰」）：原来 #9FA3AD @0.35 把页面底部压到 **216**，
    // 下 2/3 全在发灰。改为 #C4C8D0 @0.15 —— 保留一点明暗对流，但不再把底压脏。
    drawRect(
        Brush.radialGradient(
            colors = listOf(
                LqGlassBackdrop.Shade.copy(alpha = if (isDark) 0.10f else 0.15f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.92f, size.height * 0.92f),
            radius = size.maxDimension * 0.95f
        ),
        alpha = alpha
    )
}
