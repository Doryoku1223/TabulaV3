@file:Suppress("MatchingDeclarationName") // r532：相关组件/常量同文件是有意结构

package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.screens.CustomBottomSheet
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
// task: filter-dialogs-largefiles-i18n
import androidx.compose.ui.res.stringResource
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont

/**
 * r278（方案五，用户拍板）：筛选 Dock + 底部面板 —— 筛选与宫格融合的正式形态。
 *
 * 旧形态是宫格上方一行维度 chip（FilterChipMenu 逐枚点开），占掉一整行高度；新形态：
 * - 宫格上方**零筛选行**，全幅无遮挡；
 * - 页面底部悬浮一枚 Dock 胶囊「⚙ 筛选 · N」（N = 生效维度个数；0 时不带数字），
 *   点开**半屏面板**：六个维度分段选项平铺、**点选即时生效**（面板后面宫格实时刷新），
 *   顶部实时「结果 N 张 · 原共 M 张」+ 重置，「完成」只负责收面板。
 *
 * 判定口径零变化：本构件只做壳，各页面把既有筛选状态映射成 [FilterSectionSpec]，
 * 选项集与原 FilterChipMenu 一一对应不增不减。
 */

/** 一个筛选维度在面板里的一行：选项平铺，点选即回调。 */
data class FilterSectionSpec(
    val label: String,
    val optionLabels: List<String>,
    /** 当前值的文案（= optionLabels 中某项；「只看 N 月」这类动态选中项也走这里）。 */
    val selectedLabel: String,
    val onSelectIndex: (Int) -> Unit
)

/**
 * r361（§0.4 #9）：精确年份筛选的唯一共享段构造 —— 四清单 + 隔离区（CollectionScreen）
 * 与手机相册浏览页（AlbumViewScreen）都调它，保证跨页一致性：同一套选项、同一套文案、
 * 同一套「不限」语义。years 由调用方用未筛选条目算好并 remember。
 *
 * 返回 null 表示这一页没有任何已知时间的条目 ⇒ 不显示年份段，
 * 与 DurationBucket「四清单没有时长列就不显示 chip」是同一条口径（数据决定显隐，不是能力缺失）。
 * 选中年份即使已不在当前数据里也补进选项，避免 Dock 出现「没有任何 chip 高亮」。
 */
@Composable
fun yearFilterSection(
    years: List<Int>,
    selectedYear: Int?,
    onSelectYear: (Int?) -> Unit
): FilterSectionSpec? {
    val all = (years + listOfNotNull(selectedYear)).distinct().sortedDescending()
    if (all.isEmpty()) return null
    // task: filter-dialogs-largefiles-i18n
    return FilterSectionSpec(
        label = stringResource(R.string.fd_year_label),
        optionLabels = listOf(stringResource(R.string.fd_all)) +
            all.map { stringResource(R.string.fd_year_value, it) },
        selectedLabel = selectedYear?.let { stringResource(R.string.fd_year_value, it) }
            ?: stringResource(R.string.fd_all)
    ) { i -> onSelectYear(if (i == 0) null else all[i - 1]) }
}

/** 底部半屏筛选面板。由 [FilterDock] 打开；也可以单独使用（页面自管开关状态）。 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun FilterSheetPanel(
    // r820（性能审计 §五）：面板条目是固定几段，但父页每帧都在重组 —— 入口吃不可变。
    sections: ImmutableList<FilterSectionSpec>,
    resultLine: String?,
    onReset: (() -> Unit)?,
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    CustomBottomSheet(
        title = stringResource(R.string.fd_sheet_title),
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        if (resultLine != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    resultLine,
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor,
                    modifier = Modifier.weight(1f)
                )
                if (onReset != null) {
                    Text(
                        stringResource(R.string.fd_reset),
                        fontSize = LqFont.Caption,
                        color = LqColor.AccentBlue,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onReset
                        )
                    )
                }
            }
        }
        sections.forEach { section ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(
                    section.label,
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    section.optionLabels.forEachIndexed { index, label ->
                        val selected = label == section.selectedLabel
                        Text(
                            label,
                            fontSize = LqFont.Caption,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else textColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) LqColor.AccentBlue
                                    else LqColor.secondaryText().copy(alpha = 0.16f)
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { section.onSelectIndex(index) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.fd_done),
            fontSize = LqFont.Body,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(50))
                .background(LqColor.AccentBlue)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(vertical = 11.dp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}

/** 页面底部悬浮的筛选 Dock 胶囊 + 面板开关。放在宫格容器的 Box 里用 [Modifier.align] 定位。 */
@Composable
fun FilterDock(
    activeCount: Int,
    // r820（性能审计 §五）：面板条目是固定几段，但父页每帧都在重组 —— 入口吃不可变。
    sections: ImmutableList<FilterSectionSpec>,
    resultLine: String?,
    onReset: (() -> Unit)?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryTextColor: Color = LqColor.secondaryText(),
    // r458：传入已录制的内容层时走真 backdrop 玻璃（iOS 27 对标⑤铺开）；
    // null 时保持 AdaptiveGlass 手写版（原观感零变化）。
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    /** r483：录制层在 root 坐标系的原点。不传会被当成 (0,0)，分页页面里采样会整体错位。 */
    backdropOrigin: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero,
    /** r484：录制节点的 LayoutCoordinates —— 有它就用「相对偏移」，对入场动画免疫。 */
    backdropCoordinates: androidx.compose.ui.layout.LayoutCoordinates? = null
) {
    var open by remember { mutableStateOf(false) }
    val isDarkTheme = LocalIsDarkTheme.current
    // r487（用户报「底部筛选按钮没和卡片/图库统一」）：两枚底部胶囊共用同一份玻璃 token。
    // 以前这里把 tint 0.08/0.10、border 0.70、darkEdge 0.22、blur 14dp 全写死，
    // 也不读强度滑块 ⇒ 深浅主题/滑块一动就和首页 ModeToggle 漂移。
    val intensity = glassIntensityNormalized(LocalLiquidGlassIntensity.current)
    val tokens = glassDockTokens(intensity, isDarkTheme)
    // 兜底分支（总闸关 / 无采样层 / 不支持模糊）仍用 AdaptiveGlass 的不透明底，
    // 但 tint、亮边、上缘柔光从同一套 token 取值，观感与首页分段胶囊一致。
    val containerTint = if (isDarkTheme) {
        // r975：同一个白 28% 在 ModeToggle 里写成了十六进制字面量；`Color.White` 逐位同值，
        // 只是不再占一处字面量额度。
        Color.White.copy(alpha = 0.28f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    val highlightBrush = glassHighlightBrush(tokens, isDarkTheme)
    val borderBrush = glassBorderBrush(tokens)
    val dockText = LqColor.primaryText(isDarkTheme)
    // r881：浅色磨砂底降通透后，真玻璃分支的「筛选」二字靠极性阴影分离
    val glassTextShadow = rememberGlassTextShadow(isDarkTheme)
    val useRealBackdrop = backdropLayer != null &&
        LocalLiquidGlassEnabled.current &&
        com.tabula.v3.ui.components.liquidglass.LiquidGlassCapability.canBlur
    if (useRealBackdrop) {
        // r458：真 backdrop 玻璃（iOS 27 对标⑤）——采样背后内容，与 ModeToggle 同套参数。
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            layerOrigin = backdropOrigin,
            layerCoordinates = backdropCoordinates,
            modifier = modifier
                .shadow(
                    elevation = if (isDarkTheme) 6.dp else 12.dp,
                    shape = GlassShape.Pill,
                    spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.30f else 0.15f),
                    ambientColor = Color.Black.copy(alpha = if (isDarkTheme) 0.18f else 0.09f)
                ),
            shape = GlassShape.Pill,
            blurRadius = tokens.blurRadiusDp.dp,
            tint = Color.White.copy(alpha = tokens.tintAlpha),
            // r487 / N7：磨砂可读底 —— 真机实锤胶囊内可清晰读出背后截图文字，
            // 与「筛选」二字叠读；这层底把文字与内容分开，同时保留背后色块走向。
            legibilityColor = glassLegibilityColor(intensity, isDarkTheme),
            highlightBrush = highlightBrush,
            borderColor = Color.White.copy(alpha = tokens.brightEdgeAlpha),
            borderWidth = 0.8.dp,
            darkEdgeColor = Color.Black.copy(alpha = tokens.darkEdgeAlpha),
            darkEdgeWidth = 1.2.dp
        ) {
            Row(
                Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { open = true }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = dockText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (activeCount > 0) stringResource(R.string.fd_dock_active, activeCount) else stringResource(R.string.fd_dock),
                    fontSize = LqFont.Body,
                    color = dockText,
                    // r487：与首页 ModeToggle 选中项字重同款。
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = glassTextShadow)
                )
            }
        }
    } else {
    AdaptiveGlass(
        modifier = modifier
            .shadow(
                elevation = if (isDarkTheme) 6.dp else 12.dp,
                shape = GlassShape.Pill,
                spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.30f else 0.15f),
                ambientColor = Color.Black.copy(alpha = if (isDarkTheme) 0.18f else 0.09f)
            ),
        shape = GlassShape.Pill,
        blurRadius = if (isDarkTheme) 16.dp else 20.dp,
        tint = containerTint,
        borderBrush = borderBrush,
        borderWidth = 1.dp,
        highlightBrush = highlightBrush,
        noiseAlpha = if (isDarkTheme) 0f else 0.06f,
        backdropConfig = BackdropLiquidGlassConfig.Bar.copy(cornerRadius = 100.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { open = true }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Tune,
                contentDescription = null,
                tint = dockText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (activeCount > 0) stringResource(R.string.fd_dock_active, activeCount) else stringResource(R.string.fd_dock),
                fontSize = LqFont.Body,
                color = dockText,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
    } // r458 else（AdaptiveGlass 手写版）闭合
    if (open) {
        FilterSheetPanel(
            sections = sections,
            resultLine = resultLine,
            onReset = onReset,
            onDismiss = { open = false },
            containerColor = containerColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
    }
}


