package com.tabula.v3.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqSurfaceTone

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.util.VideoPoster

/**
 * 图片卡片组件
 *
 * 支持两种显示模式：
 * - Crop 模式：图片完全填充卡片，不留黑边（固定样式）
 * - Fit 模式：完整显示图片内容，可能有黑边（自适应样式）
 * 
 * 性能优化：
 * - 使用较小的目标尺寸 (1080px)，加快解码速度
 * - 禁用硬件位图避免 HDR/大图兼容性问题
 * - 使用稳定的缓存键，防止重复加载
 *
 * @param imageFile 要显示的图片
 * @param modifier 外部修饰符
 * @param cornerRadius 圆角半径
 * @param elevation 阴影高度
 * @param contentScaleMode 内容缩放模式（Crop 或 Fit）
 */
@Composable
fun ImageCard(
    imageFile: ImageFile,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevation: Dp = 8.dp,
    // r823：调用点传的是 MediaBadges.textBadges（本身就是 ImmutableList），只改签名即可。
    badges: ImmutableList<String> = persistentListOf(),
    /** r277 方案 B：实况照片 → 卡片右上角同心圆小徽标（Live 不再进文字方签）。 */
    isLive: Boolean = false,
    contentScaleMode: ContentScale = ContentScale.Crop,
    metadataLines: Pair<String?, String?> = null to null,
    /** 仅视频卡使用：顶牌由外层决定放不播放，滑走即停。 */
    videoPlaying: Boolean = false,
    onTogglePlay: (() -> Unit)? = null
) {
    val (metadataLine1, metadataLine2) = metadataLines
    val context = LocalContext.current
    val imageLoader = CoilSetup.getImageLoader(context)
    val shape = RoundedCornerShape(cornerRadius)
    
    // 性能优化：使用 720px 尺寸以加快解码速度
    // 卡片预览不需要高分辨率，720px 在手机屏幕上已经足够清晰
    // 从 1080px 降到 720px 可以：
    // 1. 减少约 55% 的内存占用
    // 2. 加快解码速度
    // 3. 减少磁盘 I/O
    val targetSize = remember(imageFile.id, imageFile.aspectRatio, imageFile.hasDimensionInfo) {
        if (!imageFile.hasDimensionInfo) {
            // 无有效尺寸信息，使用默认的 3:4 尺寸
            Size(540, 720)  // 从 810x1080 降到 540x720
        } else {
            val maxDimension = 720  // 从 1080 降到 720
            if (imageFile.aspectRatio < 1f) {
                // 竖图：高度为主
                val height = maxDimension
                val width = (height * imageFile.aspectRatio).toInt().coerceAtLeast(270)
                Size(width, height)
            } else {
                // 横图：宽度为主
                val width = maxDimension
                val height = (width / imageFile.aspectRatio).toInt().coerceAtLeast(270)
                Size(width, height)
            }
        }
    }
    
    // 使用稳定的缓存键，基于图片 ID
    val cacheKey = remember(imageFile.id) { "card_${imageFile.id}" }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(LqSurfaceTone.PhotoBackdrop),
        contentAlignment = Alignment.Center
    ) {
        // 视频与照片走两条路：Coil 解不了视频 URI，硬塞只会得到一张黑卡片。
        if (imageFile.isVideo) {
            VideoCardContent(
                imageFile = imageFile,
                contentScaleMode = contentScaleMode,
                playing = videoPlaying,
                onTogglePlay = onTogglePlay
            )
        } else {
            // 图片显示
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageFile.uri)
                    .size(targetSize)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    // 性能优化：启用硬件位图加速解码和渲染
                    // Genie 动画需要的 Bitmap 会单独加载 (allowHardware=false)
                    .allowHardware(true)
                    .crossfade(100)
                    .build(),
                contentDescription = imageFile.displayName,
                imageLoader = imageLoader,
                contentScale = contentScaleMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        // r396：LIVE 圆点已不在左上角 ⇒ 撤销 r388 的 28dp 让位，HDR 文字签回到原位。
        MediaBadgeRow(
            badges = badges.toImmutableList(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 8.dp, end = 8.dp)
        )

        // r941：320dp + 系统字号 2.0 下，卡片扣掉 24dp 外边距、0.85 宽比、14dp 左右内边距后
        // 文本宽只剩约 203dp，而「2026-11-25 21:03」按 15sp×2.0 单行就要约 202dp —— 正好卡在
        // 边界上，实测被截成「2026-11-25 2…」。这是横向物理宽度不够（外层没有固定高度、也没有
        // 把这一行裁掉的容器），不是高度挤压。所以只给**这一行**一个「随 fontScale 反向收缩、
        // 并夹在 [Micro, Body]」的字号：物理字号不再跟着翻倍，单行就装得下。
        // 1.0 档 15/1.0 夹回 15sp ⇒ 与改动前逐像素一致；2.0 档落到 11sp×2.0≈22dp。
        val metaFontScale = LocalDensity.current.fontScale
        val metadataLine1Size = (LqFont.Body.value / metaFontScale)
            .coerceIn(LqFont.Micro.value, LqFont.Body.value).sp

        // 元数据分两行：第一行「何时·何地」负责唤醒记忆，第二行「在哪个相册·多大」负责识别文件。
        // 底部压一层渐变压暗，否则浅色/雪景照片上白字会直接看不见。
        if (!metadataLine1.isNullOrEmpty() || !metadataLine2.isNullOrEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 12.dp)
            ) {
                if (!metadataLine1.isNullOrEmpty()) {
                    Text(
                        text = metadataLine1,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = metadataLine1Size
                        ),
                        color = Color.White,
                        // r859：只给单行上限、不给 overflow 时默认是 Clip —— 320dp + 字体 2.0 下
                        // 实测第二行被硬裁成「2026-09-01_13-31」（"-00 · 0 B" 直接消失、没有省略号）。
                        // NAS 牌堆的同一行早就有 Ellipsis（`NasDeckCard.kt`），这里补齐、两边一致。
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!metadataLine2.isNullOrEmpty()) {
                    Text(
                        text = metadataLine2,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = LqFont.Micro),
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // r398：LIVE 小圆点必须声明在底部渐变之后 —— Box 按声明顺序绘制，先声明会被
        // Color.Black 0.72 的渐变盖住，浅色压成深灰环、深色几乎看不见（r397 真机实证）。
        // 位置仍是 r396 的右下角：左上留给 24dp 选择勾选圈，底部文字靠左、右下角空着不压字。
        if (isLive) {
            com.tabula.v3.ui.components.LivePhotoMiniBadge(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            )
        }
    }
}

/**
 * 视频卡的内容层：封面帧 + 中央播放键，点播放才挂上解码面。
 *
 * 播放键是卡片上唯一可点的子项，滑动手势仍归外层牌堆 —— 整理视频时"看完随手划走"
 * 必须和看照片时一模一样，所以不能让整个播放面去抢触摸。
 */
@Composable

private fun VideoCardContent(
    imageFile: ImageFile,
    contentScaleMode: ContentScale,
    playing: Boolean,
    onTogglePlay: (() -> Unit)?
) {
    val context = LocalContext.current
    var poster by remember(imageFile.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(imageFile.uri) {
        poster = VideoPoster.peek(imageFile.uri) ?: VideoPoster.load(context, imageFile.uri)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val bitmap = poster
        if (bitmap != null && !playing) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = imageFile.displayName,
                contentScale = contentScaleMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (playing) {
            VideoSurface(uri = imageFile.uri, modifier = Modifier.fillMaxSize())
        }

        if (onTogglePlay != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTogglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playing) {
                        // task: ui-tail-i18n
                        stringResource(R.string.ic_pause)
                    } else {
                        stringResource(R.string.ic_play)
                    },
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }
}

/**
 * 解码面（r846：Media3 ExoPlayer，引擎与渲染面见 `VideoPlaybackState.kt` / `VideoRenderSurface.kt`）。
 *
 * 关键约束没变：视频正在播的时候，左右滑必须照样能把这张划走 —— 整理视频和整理照片是同一套手势。
 * 越界事件由共用的 `PassthroughFrame` 从最外层直接 `return false` 交回 Compose 手势识别器
 * （PlayerView 里的 SurfaceView 会自己接事件，光关 clickable 不够）。
 *
 * 卡片是 3:4、视频常是 16:9：铺满由 `RESIZE_MODE_ZOOM` 负责，旧版手写改 layoutParams 的
 * `fitCover()` 已删除（它还要等 onPrepared 后 post 一次，比例回调慢时会有"先留黑边再撑开"）。
 * `loop = true` 保持卡片的自动循环；离开组合由引擎 `release()`，下一张不会带着上一段的声音。
 */
@Composable
private fun VideoSurface(uri: Uri, modifier: Modifier = Modifier) {
    val playback = rememberVideoPlayback(url = uri.toString(), authHeader = null, loop = true)
    VideoRenderSurface(player = playback.player, modifier = modifier)
}

/**
 * 带占位符的图片卡片组件
 *
 * 当没有图片时显示占位符
 *
 * @param modifier 外部修饰符
 * @param cornerRadius 圆角半径
 * @param elevation 阴影高度
 */
@Composable
fun ImageCardPlaceholder(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevation: Dp = 4.dp
) {
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.1f),
                spotColor = Color.Black.copy(alpha = 0.15f)
            )
            .clip(shape)
            .background(LqSurfaceTone.PlaceholderLight),
        contentAlignment = Alignment.Center
    ) {
        // 空白占位符
    }
}
