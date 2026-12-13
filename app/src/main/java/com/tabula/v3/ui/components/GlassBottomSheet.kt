@file:Suppress("MatchingDeclarationName") // r532：相关组件/常量同文件是有意结构

package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius

/**
 * 玻璃风格 BottomSheet 配置
 * 
 * 关键设计：
 * - 液态玻璃模式下：使用不透明背景 + 玻璃效果叠加，确保可读性
 * - 普通模式下：使用标准 Material 样式
 */
data class GlassBottomSheetConfig(
    val cornerRadius: Int = 24,
    // r515 / D11（用户拍板）：0.92 在真机上仍透出背后照片网格与文字（r514 实拍叠读）。
    // 提到 1.0，与下方 ModalBottomSheet 的实色容器构成双保险。
    val glassBackgroundAlpha: Float = 1.0f,
    // 文字颜色
    val useAdaptiveTextColor: Boolean = true
)

/**
 * 玻璃风格 BottomSheet
 * 
 * 自动适配液态玻璃主题，确保内容可读性
 */
// r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报。
// r549：`content` 出现在「玻璃 / 普通」两条互斥分支里，同一时刻只组合一个 —— 不是重复发射。
@Suppress("ComposeModifierMissing", "ContentSlotReused")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    isDarkTheme: Boolean = false,
    config: GlassBottomSheetConfig = GlassBottomSheetConfig(),
    content: @Composable () -> Unit
) {
    val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    
    // 液态玻璃模式下使用更不透明的背景，确保可读性
    val effectiveContainerColor = if (isLiquidGlassEnabled) {
        // r975：深 #1C1C1E = card、浅 #F2F2F7 = 页面底，逐位同值，换令牌不改像素。
        if (isDarkTheme) {
            LqColor.card(true).copy(alpha = config.glassBackgroundAlpha)
        } else {
            LqColor.background(false).copy(alpha = config.glassBackgroundAlpha)
        }
    } else {
        containerColor
    }
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // r515 / D11：曾把容器给实色作「第二道保险」——但 r516 用户报「弹层顶部两条边框」：
        // 外层实色容器自带一条 M3 圆角实色边缘，与内层 Box(clip 24dp) + PhysicalLiquidGlassBox
        // 的玻璃上缘光两条错位。r517（D13 修法 A，用户确认）：液态玻璃分支**回退透明**——
        // 挡透根本修复在 glassBackgroundAlpha=1.0 的内层实底，不需要外层实色；
        // 手柄区（在 content 之外、无内层覆盖）由下方 dragHandle 的同色实底兜住。
        // 非玻璃分支维持调用方原色（普通模式本来就只有一条边）。
        containerColor = if (isLiquidGlassEnabled) Color.Transparent else containerColor,
        shape = RoundedCornerShape(topStart = config.cornerRadius.dp, topEnd = config.cornerRadius.dp),
        // r517：dragHandle slot 整个放弃——slot 在 content 之外，任何「手柄区实底 +
        // content 玻璃盒」的组合都是两个独立块，玻璃盒顶边弧线与 sheet 顶边错位 =
        // 用户报的「两条边框」。手柄条改画进 content 内部（见下方 SheetHandle），
        // 手柄与内容同处一个玻璃盒，全 sheet 只剩玻璃盒顶边一条。
        dragHandle = null
    ) {
        if (isLiquidGlassEnabled) {
            // 液态玻璃模式：使用玻璃容器
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = config.cornerRadius.dp, topEnd = config.cornerRadius.dp))
            ) {
                // 不透明背景层（确保可读性）
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(effectiveContainerColor)
                )
                
                // 玻璃效果层
                PhysicalLiquidGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = PhysicalLiquidGlassConfig.iOSCleanGlass.copy(
                        cornerRadius = config.cornerRadius.dp,
                        surfaceAlpha = 0.12f,
                        tintStrength = 0.08f,
                        topRimLightAlpha = 0.35f,
                        bottomInnerHighlightAlpha = 0f,
                        topInnerDarkAlpha = 0f
                    ),
                    contentAlignment = Alignment.TopStart
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp)
                    ) {
                        SheetHandle(isDarkTheme = isDarkTheme)
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = textColor,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                        )
                        content()
                    }
                }
            }
        } else {
            // 普通模式：标准样式
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                SheetHandle(isDarkTheme = isDarkTheme)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                )
                content()
            }
        }
    }
}

/**
 * r517（D13）：拖拽手柄条。从 ModalBottomSheet 的 dragHandle slot 挪进 content——
 * slot 版手柄与内层玻璃盒是两个独立块，两层顶边错位就是「弹层顶部两条边框」的来源。
 * 手柄进玻璃盒后与内容同容器，整张 sheet 只剩一条顶边。
 */
@Composable
private fun SheetHandle(isDarkTheme: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = if (isDarkTheme) Color.White.copy(alpha = 0.3f)
                            else Color.Black.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(LqRadius.Bar)
                )
                .padding(horizontal = 20.dp, vertical = 2.dp)
        )
    }
}

/**
 * 玻璃风格选项项
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun GlassOptionItem(
    text: String,
    isSelected: Boolean,
    accentColor: Color,
    textColor: Color,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = if (subtitle != null) 12.dp else 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = if (subtitle != null) Alignment.Top else Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isSelected) accentColor else textColor
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = stringResource(R.string.ui_selected),
                tint = accentColor,
                modifier = if (subtitle != null) Modifier.padding(top = 2.dp) else Modifier
            )
        }
    }
}

/**
 * 玻璃风格 Dialog 容器
 * 用于适配 AlertDialog 等对话框
 */
@Composable
// r529：同一 content slot 在玻璃/普通两分支渲染——lint 与 detekt 各有一条同名规则，两个都要抑制。
@Suppress("SlotReused", "ContentSlotReused")
fun GlassDialogContainer(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
    
    if (isLiquidGlassEnabled) {
        val backgroundColor = if (isDarkTheme) {
            LqColor.cardElevated(true)
        } else {
            LqColor.background(false)
        }
        
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(LqRadius.Card))
        ) {
            // 不透明背景
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(backgroundColor.copy(alpha = 0.95f))
            )
            
            // 玻璃效果
            PhysicalLiquidGlassBox(
                modifier = Modifier.fillMaxWidth(),
                config = PhysicalLiquidGlassConfig.iOSCleanGlass.copy(
                    cornerRadius = 16.dp,
                    surfaceAlpha = 0.10f,
                    tintStrength = 0.06f
                ),
                contentAlignment = Alignment.TopStart
            ) {
                content()
            }
        }
    } else {
        content()
    }
}
