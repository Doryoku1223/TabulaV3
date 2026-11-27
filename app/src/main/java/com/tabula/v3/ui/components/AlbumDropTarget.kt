package com.tabula.v3.ui.components

import com.tabula.v3.ui.theme.LqColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont

/**
 * 默认每行显示的标签数量
 */
const val TAGS_PER_ROW = 7

/**
 * 标签选择器组件 - 用于下滑归类功能
 *
 * 功能：
 * - 显示可选的相册标签（多行网格布局）
 * - 根据 selectedIndex 高亮选中的标签
 * - 当选中的标签不在可见区域时自动滚动（垂直和水平）
 * - 精确回调每个标签的屏幕位置
 * - 新建按钮在第一个位置（索引0）
 * - 支持2D自由滑动选择标签
 *
 * @param albums 相册列表
 * @param selectedIndex 当前选中的标签索引（0 = 新建，1+ = 相册）
 * @param alreadyInAlbumIds 当前照片已属图集的 id 集合（U6：标签上打勾防重复归类）
 * @param onTagPositionChanged 标签位置变化回调，返回索引和对应的屏幕坐标
 * @param modifier 外部修饰符
 */
@Composable
fun AlbumDropTarget(
    // r806（性能审计 §五）：拖放目标每次拖动都会重组，集合参数吃不可变类型后父层可跳过。
    albums: ImmutableList<Album>,
    selectedIndex: Int,
    // r806：按 `ComposeParameterOrder` 排 —— `persistentSetOf()` 是调用表达式，
    // lint 因此把这一项算作「有默认值」，必须排在无默认值的参数与 modifier 之后。
    modifier: Modifier = Modifier,
    alreadyInAlbumIds: ImmutableSet<String> = persistentSetOf(),
    onTagPositionChanged: ((Int, TagPosition) -> Unit)? = null,
    tagsPerRow: Int = TAGS_PER_ROW,
    /** r493（P2-3 用户拍板 A）：真 backdrop 玻璃采样层；null = 维持 AdaptiveGlass 手写版（仅未选中 chip 生效，选中保持实色强调）。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val verticalScrollState = rememberScrollState()
    val density = LocalDensity.current
    
    // 总标签数（包括新建按钮）
    val totalTags = albums.size + 1
    // 计算总行数（使用动态的每行数量）
    val totalRows = (totalTags + tagsPerRow - 1) / tagsPerRow
    
    // 计算选中标签所在的行和列
    val selectedRow = selectedIndex / tagsPerRow
    val selectedCol = selectedIndex % tagsPerRow
    
    // 每行的水平滚动状态
    val rowScrollStates = remember { mutableStateMapOf<Int, androidx.compose.foundation.ScrollState>() }
    
    // 自动滚动到选中的标签所在行（垂直滚动）
    // 始终让选中行保持在可视区域的中间位置，使用平滑动画
    LaunchedEffect(selectedRow, totalRows) {
        // 估算每行高度（标签高度 + 间距）
        val rowHeightPx = with(density) { 44.dp.toPx() }  // 实际行高（标签36dp + 间距8dp）
        val visibleHeightPx = with(density) { 160.dp.toPx() }  // 可视区域高度
        
        // 计算选中行的中心位置
        val rowCenterPx = selectedRow * rowHeightPx + rowHeightPx / 2
        // 计算目标滚动位置：让选中行在可视区域中间
        val targetScrollY = (rowCenterPx - visibleHeightPx / 2).toInt().coerceAtLeast(0)
        
        // 使用快速但平滑的动画滚动
        verticalScrollState.animateScrollTo(
            value = targetScrollY,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    
    // 自动滚动到选中的标签所在列（水平滚动）
    LaunchedEffect(selectedIndex) {
        val rowState = rowScrollStates[selectedRow]
        if (rowState != null) {
            // 估算每个标签宽度（标签宽度 + 间距）
            val chipWidthPx = with(density) { 70.dp.toPx() }  // 平均宽度估算
            val targetScrollX = (selectedCol * chipWidthPx).toInt()
            // 滚动到让选中的标签在中间位置
            val screenWidthPx = with(density) { 360.dp.toPx() }  // 估算屏幕宽度
            val centeredScrollX = (targetScrollX - screenWidthPx / 2 + chipWidthPx / 2).toInt().coerceAtLeast(0)
            // 使用快速但平滑的动画滚动
            rowState.animateScrollTo(
                value = centeredScrollX,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // 使用 Column + Row 实现多行网格布局，支持垂直滚动
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp)  // 上下 padding，确保标签完整显示
                .heightIn(max = 160.dp)  // 最多显示约3-4行
                .verticalScroll(verticalScrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            for (rowIndex in 0 until totalRows) {
                val rowStartIndex = rowIndex * tagsPerRow
                val rowEndIndex = minOf(rowStartIndex + tagsPerRow, totalTags)
                
                // 每行独立的水平滚动状态
                val rowScrollState = remember { androidx.compose.foundation.ScrollState(0) }
                // 记录到 map 中以便自动滚动使用
                LaunchedEffect(rowIndex) {
                    rowScrollStates[rowIndex] = rowScrollState
                }
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .horizontalScroll(rowScrollState)
                        .padding(horizontal = 12.dp)
                ) {
                    for (globalIndex in rowStartIndex until rowEndIndex) {
                        val isSelected = globalIndex == selectedIndex
                        
                        if (globalIndex == 0) {
                            // 新建按钮
                            // task: i18n-tail-2
                            DropTargetChip(
                                text = stringResource(R.string.adt_new_album),
                                isSelected = isSelected,
                                isCreateNew = true,
                                onPositioned = { coordinates ->
                                    onTagPositionChanged?.invoke(globalIndex, coordinates)
                                },
                                backdropLayer = backdropLayer
                            )
                        } else {
                            // 相册标签
                            val albumIndex = globalIndex - 1
                            val album = albums.getOrNull(albumIndex)
                            if (album != null) {
                                DropTargetChip(
                                    text = album.name,
                                    isSelected = isSelected,
                                    alreadyIn = album.id in alreadyInAlbumIds,
                                    backgroundColor = album.color,
                                    textColor = album.textColor,
                                    onPositioned = { coordinates ->
                                        onTagPositionChanged?.invoke(globalIndex, coordinates)
                                    },
                                    backdropLayer = backdropLayer
                                )
                            }
                        }
                    }
                    // 末尾留白
                    Spacer(modifier = Modifier.width(12.dp))
                }
            }
        }
    }
}

/**
 * 单个标签Chip - Glassmorphism 玻璃拟态风格
 *
 * 设计特点：
 * - 高斯模糊背景 (20-30dp)
 * - 半透明填充 (白色/黑色 40%-70%)
 * - 细微边框 (0.5-1dp, 白色 20%-30% 透明度)
 * - 选中时使用对比色高亮（无缩放效果）
 *
 * @param text 标签文字
 * @param isSelected 是否选中
 * @param isCreateNew 是否是新建按钮
 * @param onPositioned 位置回调，返回标签在屏幕上的坐标
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun DropTargetChip(
    text: String,
    isSelected: Boolean,
    isCreateNew: Boolean = false,
    alreadyIn: Boolean = false,
    backgroundColor: Long? = null,  // 保留参数但不使用，保持接口兼容
    textColor: Long? = null,        // 保留参数但不使用，保持接口兼容
    onPositioned: ((TagPosition) -> Unit)? = null,
    /** r493（P2-3 用户拍板 A）：真 backdrop 玻璃采样层；null = 维持 AdaptiveGlass 手写版（仅未选中 chip 生效）。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    val isDarkTheme = LocalIsDarkTheme.current
    
    // 缓存上一次的位置，只在位置真正变化时才触发回调，避免不必要的重组
    var lastBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // r493：真玻璃总闸（glassLegibilityColor 同口径）。
    val glassEnabled = com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current
    
    // Glassmorphism 颜色配置
    // 填充颜色：选中时使用对比色（浅色模式用深色，深色模式用浅色）
    val fillColor = if (isDarkTheme) {
        if (isSelected) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.45f)
    } else {
        if (isSelected) Color.Black.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.55f)
    }
    
    // 边框颜色：选中时使用更明显的边框
    val borderColor = if (isDarkTheme) {
        if (isSelected) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.2f)
    } else {
        if (isSelected) Color.Black.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.5f)
    }
    
    // 文字颜色：选中时使用对比色
    val chipTextColor = if (isSelected) {
        if (isDarkTheme) Color.Black else Color.White
    } else {
        LqColor.primaryText(isDarkTheme)
    }
    
    // 圆角
    val cornerRadius = 14.dp
    
    // r493（P2-3 用户拍板 A）：**未选中** chip 走真 backdrop 玻璃（采样牌堆卡片录制层，
    // 模糊折射随卡片内容变化 iOS 27 N8；磨砂底/亮暗边走 glassDockTokens）。
    // **选中** chip 保持实色反底强调语义（fillColor 反色），与图库 chips 同口径。
    if (backdropLayer != null && glassEnabled && !isSelected) {
        val intensity = com.tabula.v3.ui.components.glassIntensityNormalized(
            com.tabula.v3.ui.components.LocalLiquidGlassIntensity.current
        )
        val tokens = com.tabula.v3.ui.components.glassDockTokens(intensity, isDarkTheme)
        val chipText = LqColor.primaryText(isDarkTheme)
        // r881：浅色磨砂底降通透后，chip 文字靠极性阴影分离
        val chipTextShadow = com.tabula.v3.ui.components.rememberGlassTextShadow(isDarkTheme)
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            modifier = Modifier
                .onGloballyPositioned { coordinates ->
                    val currentBounds = coordinates.boundsInRoot()
                    if (lastBounds == null || lastBounds != currentBounds) {
                        lastBounds = currentBounds
                        onPositioned?.invoke(
                            TagPosition(
                                coordinates = coordinates,
                                updatedAt = android.os.SystemClock.uptimeMillis()
                            )
                        )
                    }
                },
            shape = RoundedCornerShape(cornerRadius),
            blurRadius = tokens.blurRadiusDp.dp,
            tint = androidx.compose.ui.graphics.Color.White.copy(alpha = tokens.tintAlpha),
            legibilityColor = com.tabula.v3.ui.components.glassLegibilityColor(intensity, isDarkTheme),
            highlightBrush = com.tabula.v3.ui.components.glassHighlightBrush(tokens, isDarkTheme),
            borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = tokens.brightEdgeAlpha),
            borderWidth = 0.8.dp,
            darkEdgeColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = tokens.darkEdgeAlpha),
            darkEdgeWidth = 1.2.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                androidx.compose.material3.Text(
                    text = text,
                    color = chipText,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    // r860（普查 A-2）：chip 里是用户自定义图集名，固定槽宽下要省略号。
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = 0.3.sp,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = chipTextShadow)
                )
                if (alreadyIn) {
                    Spacer(modifier = Modifier.width(4.dp))
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Check,
                        contentDescription = stringResource(R.string.album_select_already_in),
                        tint = chipText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        return
    }

    // 使用 AdaptiveGlass 组件实现玻璃效果（自动适配液态玻璃/毛玻璃）
    AdaptiveGlass(
        modifier = Modifier
            .onGloballyPositioned { coordinates ->
                // 只在位置真正变化时才触发回调，避免不必要的状态更新
                val currentBounds = coordinates.boundsInRoot()
                if (lastBounds == null || lastBounds != currentBounds) {
                    lastBounds = currentBounds
                    onPositioned?.invoke(
                        TagPosition(
                            coordinates = coordinates,
                            updatedAt = android.os.SystemClock.uptimeMillis()
                        )
                    )
                }
            },
        shape = RoundedCornerShape(cornerRadius),
        blurRadius = 24.dp,
        tint = fillColor,
        borderBrush = glassBorderFade(borderColor),
        borderWidth = if (isSelected) 1.dp else 0.5.dp,
        highlightBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkTheme) 0.1f else 0.3f),
                Color.White.copy(alpha = if (isDarkTheme) 0.02f else 0.05f)
            )
        ),
        noiseAlpha = 0f,  // 不使用噪点
        backdropConfig = BackdropLiquidGlassConfig.Default.copy(cornerRadius = cornerRadius),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                color = chipTextColor,
                fontSize = LqFont.Body,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                // r860（普查 A-3）：与未选中态同族，选中前后省略行为必须一致。
                overflow = TextOverflow.Ellipsis,
                letterSpacing = 0.3.sp
            )
            // U6：该图已属此图集 → 打勾，防止重复归类
            if (alreadyIn) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.album_select_already_in),
                    tint = chipTextColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
