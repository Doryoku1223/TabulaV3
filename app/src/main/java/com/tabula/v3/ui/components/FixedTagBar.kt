package com.tabula.v3.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.tabula.v3.ui.theme.LqRadius
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.data.model.Album
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.components.rememberReduceMotion

/**
 * 固定标签栏组件 - 用于"固定标签点击"模式
 *
 * 功能：
 * - 显示可点击的相册标签（双行水平滚动）
 * - 点击标签直接触发归类
 * - 固定显示在"x张待整理"下方
 * - 新建按钮在第一行第一个位置
 *
 * @param albums 相册列表
 * @param onAlbumClick 点击相册标签的回调
 * @param onCreateNewAlbumClick 点击新建按钮的回调
 * @param onTagPositionChanged 标签位置变化回调，用于 Genie 动画目标点
 * @param modifier 外部修饰符
 */
@Composable
fun FixedTagBar(
    // r803（性能审计 §五）：标签栏是每张牌都会组合的叶子件 —— 集合参数吃不可变类型，
    // 父层（牌堆）重组时这一条才能被跳过。调用点在 DeckTagModeArea，一次转换。
    albums: ImmutableList<Album>,
    onAlbumClick: (Album) -> Unit,
    onCreateNewAlbumClick: () -> Unit,
    modifier: Modifier = Modifier,
    // r803：按 `ComposeParameterOrder` 排——带默认值的参数放在 modifier 之后。
    // `persistentSetOf()` 是调用表达式，lint 因此把这一项算作「有默认值」，顺序不对就报错。
    alreadyInAlbumIds: ImmutableSet<String> = persistentSetOf(),
    onTagPositionChanged: ((Int, TagPosition) -> Unit)? = null,
    /** r493（P2-3 用户拍板 A）：真 backdrop 玻璃采样层；null = 维持 AdaptiveGlass 手写版。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    val scrollState1 = rememberScrollState()
    val scrollState2 = rememberScrollState()
    val isDarkTheme = LocalIsDarkTheme.current

    // 将相册按顺序分成两行：前半部分在第一行，后半部分在第二行
    val midPoint = (albums.size + 1) / 2  // 第一行多放一个（如果是奇数）
    val row1Albums = albums.take(midPoint)
    val row2Albums = albums.drop(midPoint)

    Column(
        modifier = modifier.padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 第一行：新建按钮 + 前半部分相册
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState1)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 新建按钮 (索引 0)
            // task: i18n-tail-2
            FixedTagChip(
                text = stringResource(R.string.album_select_create_desc),
                isCreateNew = true,
                onClick = onCreateNewAlbumClick,
                onPositioned = { coordinates ->
                    onTagPositionChanged?.invoke(0, coordinates)
                },
                backdropLayer = backdropLayer
            )

            // 第一行相册标签（索引 0, 1, 2... 到 midPoint-1）
            row1Albums.forEachIndexed { index, album ->
                FixedTagChip(
                    text = album.name,
                    alreadyIn = album.id in alreadyInAlbumIds,
                    onClick = { onAlbumClick(album) },
                    onPositioned = { coordinates ->
                        onTagPositionChanged?.invoke(index + 1, coordinates)
                    },
                    backdropLayer = backdropLayer
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
        }

        // 第二行：后半部分相册（如果有的话）
        if (row2Albums.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState2)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 第二行相册标签（索引 midPoint, midPoint+1...）
                row2Albums.forEachIndexed { index, album ->
                    val originalIndex = midPoint + index
                    FixedTagChip(
                        text = album.name,
                        alreadyIn = album.id in alreadyInAlbumIds,
                        onClick = { onAlbumClick(album) },
                        onPositioned = { coordinates ->
                            onTagPositionChanged?.invoke(originalIndex + 1, coordinates)
                        },
                        backdropLayer = backdropLayer
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}

/**
 * 固定标签 Chip - 玻璃拟态风格
 *
 * 设计特点：
 * - 点击有缩放动画
 * - 半透明玻璃效果
 * - 适配深色/浅色主题
 */
@Composable
private fun FixedTagChip(
    text: String,
    isCreateNew: Boolean = false,
    alreadyIn: Boolean = false,
    onClick: () -> Unit,
    onPositioned: ((TagPosition) -> Unit)? = null,
    /** r493（P2-3 用户拍板 A）：真 backdrop 玻璃采样层；null = 维持 AdaptiveGlass 手写版。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    // 缓存上一次的位置，只在位置真正变化时才触发回调，避免不必要的重组
    var lastBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // 缩放动画
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_scale"
    )

    // r493（P2-3 用户拍板 A）：给了采样层且总闸开时走**真 backdrop 玻璃**——
    // 采样牌堆卡片录制层，标签条悬浮在卡片上方，模糊折射随卡片内容变化（iOS 27 N8）。
    // 磨砂可读底/亮暗边全走 glassDockTokens（与底部胶囊同一套 token）。
    // 没有采样层（总闸关/能力不支持）维持 AdaptiveGlass 手写版。
    val glassEnabled = com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current
    if (backdropLayer != null && glassEnabled) {
        val intensity = com.tabula.v3.ui.components.glassIntensityNormalized(
            com.tabula.v3.ui.components.LocalLiquidGlassIntensity.current
        )
        val tokens = com.tabula.v3.ui.components.glassDockTokens(intensity, isDarkTheme)
        // r881：浅色磨砂底降通透后，chip 上的字靠极性阴影分离（纯黑字配白晕）
        val chipTextShadow = com.tabula.v3.ui.components.rememberGlassTextShadow(isDarkTheme)
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            modifier = Modifier
                .scale(scale)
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
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    HapticFeedback.lightTap(context)
                    onClick()
                },
            shape = RoundedCornerShape(LqRadius.InnerBox),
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
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                val chipText = if (isDarkTheme) androidx.compose.ui.graphics.Color.White
                else androidx.compose.ui.graphics.Color.Black
                if (isCreateNew) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.Add,
                        contentDescription = null,
                        tint = chipText.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                androidx.compose.material3.Text(
                    text = text,
                    color = chipText,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    letterSpacing = 0.3.sp,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = chipTextShadow)
                )
                if (alreadyIn) {
                    Spacer(modifier = Modifier.width(3.dp))
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Check,
                        contentDescription = stringResource(R.string.album_select_already_in),
                        tint = chipText,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        return
    }


    // Glassmorphism 颜色配置
    val fillColor = if (isDarkTheme) {
        Color.Black.copy(alpha = 0.5f)
    } else {
        Color.White.copy(alpha = 0.7f)
    }

    val borderColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.15f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    val chipTextColor = if (isDarkTheme) {
        Color.White
    } else {
        Color.Black
    }

    val cornerRadius = 14.dp

    // 使用 AdaptiveGlass 组件实现玻璃效果
    AdaptiveGlass(
        modifier = Modifier
            .scale(scale)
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
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                HapticFeedback.lightTap(context)
                onClick()
            },
        shape = RoundedCornerShape(cornerRadius),
        blurRadius = 20.dp,
        tint = fillColor,
        borderBrush = glassBorderFade(borderColor),
        borderWidth = 0.5.dp,
        highlightBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkTheme) 0.08f else 0.2f),
                Color.White.copy(alpha = if (isDarkTheme) 0.02f else 0.05f)
            )
        ),
        noiseAlpha = 0f,
        backdropConfig = BackdropLiquidGlassConfig.Default.copy(cornerRadius = cornerRadius),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            if (isCreateNew) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = chipTextColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = text,
                color = chipTextColor,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                letterSpacing = 0.3.sp
            )
            // U6：该图已属此图集 → 打勾，防止重复归类
            if (alreadyIn) {
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.album_select_already_in),
                    tint = chipTextColor,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
