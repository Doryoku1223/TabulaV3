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
import com.tabula.v3.ui.theme.NativeDesign
import com.tabula.v3.ui.theme.nativeAtmosphere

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
 * 液态玻璃效果配置
 * 
 * 模拟 iOS 26 液态玻璃效果的视觉特征
 */
data class LiquidGlassConfig(
    val cornerRadius: Dp = 16.dp,
    val blurRadius: Dp = 20.dp,
    val tintAlpha: Float = 0.12f,
    val highlightAlpha: Float = 0.2f,
    val borderAlpha: Float = 0.25f,
    val dispersionAlpha: Float = 0.06f,
    val innerShadowAlpha: Float = 0.08f,
    val depthGlowAlpha: Float = 0.1f
) {
    companion object {
        /**
         * 默认配置 - 适用于卡片、按钮等通用组件
         */
        val Default = LiquidGlassConfig()
        
        /**
         * 顶栏/底栏配置 - 更柔和的效果
         */
        val Bar = LiquidGlassConfig(
            cornerRadius = 0.dp,
            blurRadius = 25.dp,
            tintAlpha = 0.1f,
            highlightAlpha = 0.15f,
            borderAlpha = 0.2f,
            dispersionAlpha = 0.04f
        )
        
        /**
         * 卡片配置 - 更强的效果
         */
        val Card = LiquidGlassConfig(
            cornerRadius = 20.dp,
            blurRadius = 24.dp,
            tintAlpha = 0.15f,
            highlightAlpha = 0.25f,
            borderAlpha = 0.3f,
            dispersionAlpha = 0.08f,
            depthGlowAlpha = 0.12f
        )
        
        /**
         * 设置项配置 - 圆角较小
         */
        val Settings = LiquidGlassConfig(
            cornerRadius = 16.dp,
            blurRadius = 20.dp,
            tintAlpha = 0.12f,
            highlightAlpha = 0.18f,
            borderAlpha = 0.22f,
            dispersionAlpha = 0.05f
        )
        
        /**
         * 弹窗/底栏配置 - 大圆角
         */
        val Sheet = LiquidGlassConfig(
            cornerRadius = 28.dp,
            blurRadius = 22.dp,
            tintAlpha = 0.14f,
            highlightAlpha = 0.2f,
            borderAlpha = 0.25f,
            dispersionAlpha = 0.06f
        )
    }
}

/**
 * 液态玻璃容器组件
 * 
 * 使用 AGSL RuntimeShader 实现真实的折射和色散效果（Android 13+）
 * 基于物理的光学效果：
 * - 真实的边缘折射效果（基于 SDF 距离场）
 * - 7色色散效果（红、橙、黄、绿、青、蓝、紫）
 * - 背景模糊
 * - 顶部高光（模拟光照）
 * - 渐变边框
 * 
 * @param modifier 修饰符
 * @param shape 形状
 * @param config 液态玻璃配置
 * @param contentAlignment 内容对齐方式
 * @param content 内容
 */
@Composable
fun LiquidGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    config: LiquidGlassConfig = LiquidGlassConfig.Default,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    // 将 LiquidGlassConfig 转换为 LiquidGlassConfigV2
    val v2Config = remember(config) {
        LiquidGlassConfigV2(
            cornerRadius = config.cornerRadius,
            blurRadius = config.blurRadius,
            surfaceAlpha = config.tintAlpha,
            surfaceColor = Color.White,
            highlightAlpha = config.highlightAlpha * 1.5f,  // 增强高光
            borderAlpha = config.borderAlpha * 1.5f,        // 增强边框
            dispersionWidth = 3.dp,
            dispersionAlpha = config.dispersionAlpha * 8f,  // 增强色散可见度
            innerGlowAlpha = config.innerShadowAlpha,
            depthGlowAlpha = config.depthGlowAlpha
        )
    }
    
    LiquidGlassBoxV2(
        modifier = modifier,
        shape = shape,
        config = v2Config,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 简化的液态玻璃容器，使用预设配置
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = LiquidGlassConfig.Card,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃顶栏/底栏容器
 */
@Composable
fun LiquidGlassBar(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = LiquidGlassConfig.Bar,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃设置项容器
 */
@Composable
fun LiquidGlassSettings(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = LiquidGlassConfig.Settings,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃弹窗/底栏容器
 */
@Composable
fun LiquidGlassSheet(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = LiquidGlassConfig.Sheet,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 根据当前主题自动选择玻璃效果
 */
@Composable
fun AdaptiveGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    isLiquidGlassEnabled: Boolean = LocalLiquidGlassEnabled.current,
    liquidGlassConfig: LiquidGlassConfig = LiquidGlassConfig.Default,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    if (isLiquidGlassEnabled) {
        LiquidGlassBox(
            modifier = modifier,
            shape = shape,
            config = liquidGlassConfig,
            contentAlignment = contentAlignment,
            content = content
        )
    } else {
        Box(
            modifier = modifier.then(
                if (shape != null) Modifier.clip(shape) else Modifier
            ),
            contentAlignment = contentAlignment
        ) {
            content()
        }
    }
}

/**
 * 液态玻璃主题的背景色
 */
object LiquidGlassColors {
    // 浅色背景上的玻璃
    val LightSurface = Color(0x20FFFFFF)
    val LightSurfaceVariant = Color(0x30FFFFFF)
    val LightCard = Color(0x25FFFFFF)
    
    // 深色背景上的玻璃
    val DarkSurface = Color(0x20000000)
    val DarkSurfaceVariant = Color(0x30000000)
    val DarkCard = Color(0x25000000)
    
    // 通用强调色（带透明度）
    val AccentOverlay = Color(0x15FFD54F)
}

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
    isDark -> Color(0xFF2C2C30).copy(alpha = 0.90f)
    else -> Color.White.copy(alpha = 0.84f)
}

/**
 * 页面底色（r390）：液态玻璃开启时铺整屏渐变，否则保留原来的纯色底。
 *
 * 全屏页面统一走这里，避免「有的页有渐变、有的页还是白底」的半成品观感。
 */
@Composable
@Suppress("UNUSED_PARAMETER", "UnusedParameter")
fun lqScreenBackground(isDark: Boolean, fallback: Color): Modifier =
    // r951（Native）：每一屏都必须有氛围 —— 画布 + 顶部冷雾 + 一处暖光。
    // `fallback` 保留只为签名兼容（老调用点传的是 LqColor.background），实际不再使用：
    // 平底色是这套风格最典型的丢失方式（DESIGN.md §4「Atmosphere Backdrop」）。
    Modifier.nativeAtmosphere(isDark, NativeDesign.Atmosphere.Quiet)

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
@Suppress("UNUSED_PARAMETER", "UnusedParameter")
fun Modifier.settingsScreenBackground(isDark: Boolean, fallback: Color): Modifier {
    val glass = LocalLiquidGlassEnabled.current
    val alpha by animateFloatAsState(
        targetValue = if (glass) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "settingsScreenBg"
    )
    return this
        .background(NativeDesign.canvas(isDark))
        .nativeAtmosphere(isDark, NativeDesign.Atmosphere.Quiet, alpha)
}

/**
 * 液态玻璃主题的整屏底：底层线性渐变 + 两枚径向光晕。
 *
 * 纯 Compose 绘制，不依赖 RenderEffect / AGSL，所有设备都不会黑屏。
 * 玻璃面板靠这层渐变提供可读的明暗差；普通主题不要用。
 */
fun Modifier.liquidGlassBackdrop(isDark: Boolean, alpha: Float = 1f): Modifier =
    // r951（Native）：原来的蓝紫/无彩明度流动底退役，统一改画 Native 氛围（画布 + 冷雾 + 暖光）。
    // alpha 保留给设置页的「开关淡入」用。
    this.nativeAtmosphere(isDark, NativeDesign.Atmosphere.Quiet, alpha)
