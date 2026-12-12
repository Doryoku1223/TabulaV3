// task: split-albumview-2
package com.tabula.v3.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius
import kotlinx.collections.immutable.ImmutableList

/**
 * 图集选择弹窗
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumPickerDialog(
    // r813（性能审计 §五）：图集选择弹窗的封面池是图集级（几百张），改不可变后父层可跳过。
    albums: ImmutableList<Album>,
    allImages: ImmutableList<ImageFile>,
    onAlbumSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    isDarkTheme: Boolean,
    // r814：按 `ComposeParameterOrder` 真修 —— 带默认值的 title 原来排在无默认值参数之前
    // （既有违规，被 baseline 压着；r813 改类型后行号失位暴露）。调用点全命名参数，挪末尾零影响。
    // i18n：默认参数值不能调 stringResource ⇒ 默认改 null，进函数后解析为「移动到图集」。
    title: String? = null
) {
    val context = LocalContext.current
    val dialogTitle = title ?: stringResource(R.string.gallery_action_move_to_album)
    val imageLoader = remember { CoilSetup.getImageLoader(context) }
    val backgroundColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()
    
    // 每个图集项高度约 72dp，最多显示 3.5 个（可以看到下面还有内容）
    val maxListHeight = 72.dp * 3.5f

    // r314：封面查找从逐项 find 改为一次遍历建索引。真机 500+ 图集 × 上万张图，
    // 弹窗每次重组都要跑 O(相册×图) 次比较（下滑归类时能感知的卡顿）；
    // 只需覆盖被引用到的 coverImageId，一次 filter+associateBy 搞定。
    // 封面 id 来自照片表，池子里现在混着视频，不限定就可能拿同号的视频当封面画。
    val coverImagesById = remember(albums, allImages) {
        val coverIds = albums.mapNotNull { it.coverImageId }.toSet()
        allImages.filter { !it.isVideo && it.id in coverIds }.associateBy { it.id }
    }

    // r202：下滑归类弹窗淡入 + 轻微上移，接住查看器卡片让位的那段动画。
    // 原来 Dialog 是"啪"地整块出现，与查看器的飞出过渡接不上。
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val appearProgress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "albumPickerAppear"
    )

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = appearProgress
                    translationY = (1f - appearProgress) * 48f
                }
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            // 获取导航栏高度
            val navBarInsets = WindowInsets.navigationBars
            val navBarHeight = with(LocalDensity.current) { navBarInsets.getBottom(this).toDp() }
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(backgroundColor)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { /* 阻止点击穿透 */ }
                    .padding(bottom = navBarHeight)  // 底部留出导航栏空间
            ) {
                // 顶部拖拽指示器
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp, 4.dp)
                            .background(
                                color = Color.Gray.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(LqRadius.Bar)
                            )
                    )
                }
                
                // 标题
                Text(
                    text = dialogTitle,
                    color = textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                
                if (albums.isEmpty()) {
                    // 空状态
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_picker_empty),
                            color = secondaryTextColor,
                            fontSize = LqFont.Body
                        )
                    }
                } else {
                    // 图集列表 - 最多显示约 3.5 个
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxListHeight)
                    ) {
                        items(albums.size, key = { albums[it].id }) { index ->
                            val album = albums[index]
                            val coverImage = album.coverImageId?.let { coverImagesById[it] }
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        onAlbumSelect(album.id)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 封面图片或 Emoji
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(LqRadius.Inset))
                                        .background(
                                            color = if (album.color != null) 
                                                Color(album.color).copy(alpha = 0.2f) 
                                            else LqColor.AccentBlue.copy(alpha = 0.15f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (coverImage != null) {
                                        // 显示封面图片
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(coverImage.uri)
                                                .size(coil.size.Size(144, 144))
                                                .precision(Precision.INEXACT)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = album.name,
                                            imageLoader = imageLoader,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        // 显示 Emoji 或默认图标
                                        Text(
                                            text = album.emoji ?: "📁",
                                            fontSize = LqFont.Headline
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.width(14.dp))
                                
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = album.name,
                                        color = textColor,
                                        fontSize = LqFont.Callout,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        // 「张」而不是「张照片」：这里只有总数、没有照片/视频的拆分，
                                        // 而总数现在含视频 —— 与图库瓦片同一写法。
                                        // task: plurals
                                        text = pluralStringResource(R.plurals.gallery_album_count, album.imageCount, album.imageCount),
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Caption
                                    )
                                }
                                
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = secondaryTextColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .scale(scaleX = -1f, scaleY = 1f)  // 翻转成向右箭头
                                )
                            }
                        }
                    }
                }
                
                // 取消按钮
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.gallery_action_cancel),
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
