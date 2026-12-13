// task: split-albumview-2
package com.tabula.v3.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.VideoTileFrame
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.HapticFeedback

/**
 * 照片网格项
 * 
 * 支持显示 HDR/Live 标识、长按设置封面、多选模式
 */
@OptIn(ExperimentalFoundationApi::class)
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun PhotoGridItem(
    image: ImageFile,
    // r835：按 ComposeParameterOrder 真修 —— 两个带默认值的开关原来排在无默认值的 onClick 之前
    //（老债，r833 改这个函数时行号失位暴露）。调用点全命名参数，挪位置零影响。
    onClick: (SourceRect) -> Unit,
    showHdrBadge: Boolean = false,
    showMotionBadge: Boolean = false,
    onSetCover: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongPress: () -> Unit = {},
    onToggleSelect: () -> Unit = {},
    /** r833（无障碍）：朗读用的序号与总数（0 = 不报位置）。 */
    ordinal: Int = 0,
    total: Int = 0
) {
    val context = LocalContext.current
    val imageLoader = remember { CoilSetup.getImageLoader(context) }
    val coordinatesHolder = remember { AlbumLayoutCoordinatesHolder() }
    var showCoverMenu by remember { mutableStateOf(false) }
    
    // 选中状态的动画
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.85f else 1f,
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "selectionScale"
    )

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .scale(selectionScale)
            .clip(LqRadius.shape(LqRadius.Thumbnail))
            .onGloballyPositioned { coordinates ->
                coordinatesHolder.value = coordinates
            }
            // r833（无障碍）：宫格原来只有图片、没有可读文案，TalkBack 只能念「按钮」。
            // 这里补位置朗读（与牌堆同口径：只报位置，不报文件名）；点击/长按语义由 combinedClickable 提供。
            .semantics(mergeDescendants = true) {
                // semantics {} 不是 @Composable 作用域，取文案走 context.getString。
                if (ordinal > 0) {
                    contentDescription = context.getString(R.string.gallery_tile_position, ordinal, total)
                }
            }
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                onClick = {
                    if (isSelectionMode) {
                        // 多选模式下，点击切换选中状态
                        HapticFeedback.lightTap(context)
                        onToggleSelect()
                    } else {
                        // 普通模式下，点击查看大图
                        HapticFeedback.lightTap(context)
                        val rect = coordinatesHolder.value?.takeIf { it.isAttached }?.boundsInRoot()
                        val sourceRect = if (rect != null) {
                            SourceRect(
                                x = rect.left,
                                y = rect.top,
                                width = rect.width,
                                height = rect.height,
                                cornerRadius = 4f
                            )
                        } else {
                            SourceRect()
                        }
                        onClick(sourceRect)
                    }
                },
                onLongClick = {
                    HapticFeedback.heavyTap(context)
                    if (!isSelectionMode) {
                        // 长按进入多选模式
                        onLongPress()
                    }
                    // r339：移除「多选模式长按设封面」分支——r292 起拖选处理器在多选模式
                    // 消费 down，该分支本就不可达；r334 门控不再吃 down 后它会在拖选
                    // 起手时误弹封面菜单。多选中的长按现在只属于拖选起手。
                }
            )
    ) {
        // 使用稳定的缓存键 —— 按 URI：照片与视频两张表的 `_ID` 同号是必然，
        // 共用一个缓存键会让视频拿到同号照片的缩略图。
        val cacheKey = remember(image.key) { "album_grid_${image.key}" }

        // 占位符背景色 - 在图片加载前显示，避免空白闪烁
        val isDarkTheme = LocalIsDarkTheme.current
        val placeholderColor = LqColor.fillStrong(isDarkTheme)

        // 先绘制占位符背景
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(placeholderColor)
        )

        if (image.isVideo) {
            // r193：视频混排 —— 首帧 + 居中播放角标，与系统相册页、回收站共用同一份构件。
            VideoTileFrame(image.uri, image.displayName)
        } else AsyncImage(
            model = ImageRequest.Builder(context)
                .data(image.uri)
                .size(Size(240, 240))
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.RGB_565)
                // 启用硬件位图加速（Android 8.0+）- 更快的渲染
                .allowHardware(true)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                // 禁用 crossfade 动画 - 直接显示，减少视觉延迟
                .crossfade(false)
                .build(),
            contentDescription = image.displayName,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        
        // 选中状态遮罩和勾选标记
        if (isSelectionMode) {
            // 半透明遮罩
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isSelected) Color.Black.copy(alpha = 0.3f)
                        else Color.Transparent
                    )
            )
            
            // 勾选图标
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(24.dp)
                    .shadow(2.dp, CircleShape)
                    .background(
                        color = if (isSelected) LqColor.AccentBlue else Color.White.copy(alpha = 0.9f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.gallery_tile_selected),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    // 空心圆
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.Transparent, CircleShape)
                            .clip(CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(2.dp)
                                .background(Color.White, CircleShape)
                        )
                    }
                }
            }
        }
        
        // HDR 标识 + 实况小徽标（r277 方案 B：Live 文字方签退役，改右下角同心圆）
        // r798：改用共用实现，本页那份私有副本已删（同一口径只留一处，防「改一边另一边不跟」）。
        val badgeInfo = com.tabula.v3.ui.components.rememberImageBadges(
            image = image,
            showHdr = showHdrBadge,
            showMotion = showMotionBadge
        )
        val badges = badgeInfo.textBadges
        
        if (badges.isNotEmpty() && !isSelectionMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                badges.forEach { badge ->
                    Box(
                        modifier = Modifier
                            .background(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = LqRadius.shape(LqRadius.MicroTag)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            color = Color.White,
                            fontSize = LqFont.Micro,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        
        // r396：LIVE 小圆点回到右下角，左上角留给 24dp 选择勾选圈。
        // 分处对角后不再冲突 ⇒ 撤销 r388 的 !isSelectionMode 隐藏，选择模式下照常显示。
        if (badgeInfo.isLive) {
            com.tabula.v3.ui.components.LivePhotoMiniBadge(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
            )
        }
        
        // 设置封面菜单（非多选模式）
        if (showCoverMenu && onSetCover != null && !isSelectionMode) {
            // r759：同一处「圆角叠层」毛病（照片长按菜单）。落点在照片上，所以保留深色底，
            // 只把圆角交给内部 Surface —— 四角不再露出直角那一层。
            com.tabula.v3.ui.components.LqDropdownMenu(
                expanded = showCoverMenu,
                onDismissRequest = { showCoverMenu = false },
                cornerRadius = 12.dp,
                containerColor = LqColor.cardElevated(true)
            ) {
                DropdownMenuItem(
                    text = { 
                        Text(
                            stringResource(R.string.gallery_action_set_cover),
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        ) 
                    },
                    onClick = {
                        showCoverMenu = false
                        onSetCover()
                    },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}
