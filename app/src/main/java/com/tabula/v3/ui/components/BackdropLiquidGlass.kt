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
        
        // r685：Settings/Toggle/Button 三个 preset 已随零引用的死组件（BackdropLiquidGlassSettings/
        // Toggle/Card/Button）一并退役——活 preset 只留页面上实际在用的（Default/Bar 等）。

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
