@file:Suppress("MatchingDeclarationName") // r532：相关组件/常量同文件是有意结构

package com.tabula.v3.ui.components

import android.os.Build
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃配置
 * 
 * 此配置类用于向后兼容，实际效果由 PhysicalLiquidGlass 组件实现
 */
data class BackdropLiquidGlassConfig(
    val cornerRadius: Dp = 16.dp,
    val blurRadius: Dp = 12.dp,
    val refractionHeight: Dp = 12.dp,
    val refractionAmount: Dp = 24.dp,
    val chromaticAberration: Float = 0.3f,
    val depthEffect: Float = 0.1f,
    val contrast: Float = 0.05f,
    val whitePoint: Float = 0.02f,
    val chromaMultiplier: Float = 1.1f,
    val surfaceAlpha: Float = 0.24f,
    val surfaceColor: Color = Color.White,
    val borderAlpha: Float = 0.45f,
    val highlightAlpha: Float = 0.2f,
    // r433：高光强度覆盖（见 PhysicalLiquidGlassConfig.highlightScaleOverride）。
    val highlightScaleOverride: Float? = null
) {
    /**
     * 转换为 PhysicalLiquidGlassConfig v2
     */
    fun toPhysicalConfig(): PhysicalLiquidGlassConfig {
        return PhysicalLiquidGlassConfig(
            cornerRadius = cornerRadius,
            refractionCenter = chromaticAberration * 0.035f,
            refractionEdgePeak = chromaticAberration * 0.08f,
            dispersionEdge = chromaticAberration * 0.008f,
            edgeThickness = depthEffect + 0.1f,
            bulgeHeight = depthEffect * 0.8f,
            // r388：以前这里乘 1.8，面板被抬成一层奶白灰，渐变全被盖掉；
            // 现在原样透传，玻璃的"透"靠低 alpha + 高光层来做。
            surfaceAlpha = surfaceAlpha,
            tintColor = surfaceColor,
            tintStrength = contrast + 0.08f,
            borderAlpha = borderAlpha,
            highlightScaleOverride = highlightScaleOverride
        )
    }
    
    companion object {
        val Default = BackdropLiquidGlassConfig()
        
        val Card = BackdropLiquidGlassConfig(
            cornerRadius = 20.dp,
            blurRadius = 16.dp,
            refractionHeight = 16.dp,
            refractionAmount = 32.dp,
            surfaceAlpha = 0.26f,
            borderAlpha = 0.62f,
            highlightAlpha = 0.26f
        )
        
        val Settings = BackdropLiquidGlassConfig(
            cornerRadius = 16.dp,
            blurRadius = 12.dp,
            refractionHeight = 12.dp,
            refractionAmount = 24.dp,
            surfaceAlpha = 0.26f,
            borderAlpha = 0.62f,
            highlightAlpha = 0.24f,
            // r433：设置分组「全宽但矮」（320×113~169dp），min(w,h) 取高度 ⇒ 被判成
            // 小卡片、bloom 满额 0.52 ⇒ 中央白雾 = 用户报的「不透明方框」。
            // 显式压到 0.22（介于大面板 0.06 与小卡片 1f 之间）：保留左上光感，
            // 中央让给底面明度流动。首页卡片 / 底部胶囊不受影响。
            highlightScaleOverride = 0.22f
        )
        
        val Button = BackdropLiquidGlassConfig(
            cornerRadius = 100.dp,
            blurRadius = 16.dp,
            refractionHeight = 12.dp,
            refractionAmount = 28.dp,
            surfaceAlpha = 0.30f,
            borderAlpha = 0.50f,
            highlightAlpha = 0.22f
        )
        
        val Toggle = BackdropLiquidGlassConfig(
            cornerRadius = 100.dp,
            blurRadius = 20.dp,
            refractionHeight = 10.dp,
            refractionAmount = 24.dp,
            surfaceAlpha = 0.26f,
            borderAlpha = 0.45f,
            highlightAlpha = 0.18f
        )
        
        val Bar = BackdropLiquidGlassConfig(
            cornerRadius = 0.dp,
            blurRadius = 16.dp,
            refractionHeight = 8.dp,
            refractionAmount = 20.dp,
            surfaceAlpha = 0.24f,
            borderAlpha = 0.40f,
            highlightAlpha = 0.15f
        )
    }
}

/**
 * 检查设备是否支持液态玻璃效果
 * 
 * 需要 Android 13+ (API 33+) 支持 RuntimeShader
 */
fun isBackdropLiquidGlassSupported(): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

/**
 * 液态玻璃容器
 * 
 * 使用物理液态玻璃 (PhysicalLiquidGlass) 实现真实的光学效果
 */
@Composable
fun BackdropLiquidGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    config: BackdropLiquidGlassConfig = BackdropLiquidGlassConfig.Default,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val actualShape = shape ?: RoundedCornerShape(config.cornerRadius)
    val physicalConfig = config.toPhysicalConfig()
    
    PhysicalLiquidGlassBox(
        modifier = modifier,
        shape = actualShape,
        config = physicalConfig,
        enabled = isBackdropLiquidGlassSupported(),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃卡片
 */
@Composable
fun BackdropLiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    BackdropLiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = BackdropLiquidGlassConfig.Card,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃设置组
 */
@Composable
fun BackdropLiquidGlassSettings(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    // r393：阴影收到组件里 —— 之前只有设置主页的 SettingsGroup 手动加了 5dp 外阴影，
    // 子页面同样的面板没有，导致「主页浮起来、子页贴在背景上」两种观感混在一起。
    BackdropLiquidGlassBox(
        modifier = modifier.shadow(
            // r433：4dp → 2dp。4dp 让每块分组「浮」在渐变底上，组与组之间 28dp 的空隙
            // 被阴影进一步切开 = 用户报的「割裂」。2dp 仍有层次，但不再强调边界。
            elevation = 2.dp,
            shape = shape ?: RoundedCornerShape(16.dp),
            clip = false
        ),
        shape = shape,
        config = BackdropLiquidGlassConfig.Settings,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃按钮容器
 */
@Composable
fun BackdropLiquidGlassButton(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    BackdropLiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = BackdropLiquidGlassConfig.Button,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * 液态玻璃切换器容器
 */
@Composable
fun BackdropLiquidGlassToggle(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable BoxScope.() -> Unit
) {
    BackdropLiquidGlassBox(
        modifier = modifier,
        shape = shape,
        config = BackdropLiquidGlassConfig.Toggle,
        contentAlignment = contentAlignment,
        content = content
    )
}
