// task: split-gallerytiles
package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Smartphone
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.rememberAppPreferences
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqRadius

@Composable
internal fun AppAlbumCard(
    album: Album,
    coverImage: ImageFile?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    disableImageLoading: Boolean = false,  // ????????????????????
    /** 封面边长由外层栅格按「一行 3 个铺满」算出传入，与 NAS 四格同源。 */
    coverSize: androidx.compose.ui.unit.Dp = 140.dp
) {
    val context = LocalContext.current

    // ??? coverImage ? null ???? coverImageId??????? ID ???? URI ??? fallback
    val coverUri = coverImage?.uri 
        ?: album.coverImageId?.let { "content://media/external/images/media/$it".toUri() }
    
    // ????????????
    var loadFailed by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(coverSize)
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                onClick = {
                    HapticFeedback.lightTap(context)
                    onClick()
                },
                onLongClick = {
                    HapticFeedback.lightTap(context)
                    onLongClick()
                }
            )
    ) {
        // ????
        Box(
            modifier = Modifier
                .size(coverSize)
                .clip(RoundedCornerShape(LqRadius.Card))
                .background(LqColor.card(isDarkTheme))
        ) {
            if (disableImageLoading) {
                // ????????????????????????
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LqColor.fillStrong(isDarkTheme))
                )
            } else if (coverUri != null && !loadFailed) {
                // ??????? - ?????????????????????????
                val coverCacheKey = remember(album.id) { "album_thumb_${album.id}" }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverUri)
                        .size(coil.size.Size(180, 180))  // ???????????????
                        .precision(coil.size.Precision.INEXACT)
                        .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)  // ???????
                        .memoryCacheKey(coverCacheKey)
                        .diskCacheKey(coverCacheKey)
                        .allowHardware(true)
                        .crossfade(false)  // ?????????????
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { loadFailed = true }
                )
            } else {
                // 无封面时用应用图标占位（纯装饰，不参与 TalkBack 播报）。
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(R.drawable.logo)
                        .crossfade(80)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (isSelected) LqColor.SelectionVeil else Color.Transparent)
                )
                SelectionIndicator(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 标题
        Text(
            text = album.name,
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // 数量
        Text(
            text = stringResource(R.string.albums_view_photo_count, album.imageCount),
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
    }
}

/**
 * App????????????????????????
 */
@Composable
internal fun AppAlbumGridCard(
    album: Album,
    coverImage: ImageFile?,
    onClick: () -> Unit,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** 拖动抬起中：阴影只跟封面方块，不罩住下方名称/张数（r166 用户报障） */
    isDragging: Boolean = false,
    disableImageLoading: Boolean = false  // ????????????????????
) {
    val context = LocalContext.current
    
    // ??? coverImage ? null ???? coverImageId??????? ID ???? URI ??? fallback
    val coverUri = coverImage?.uri 
        ?: album.coverImageId?.let { "content://media/external/images/media/$it".toUri() }
    
    // ????????????
    var loadFailed by remember { mutableStateOf(false) }

    // 按下反馈只留触感：Material 默认水波纹画在整列（封面+名称+张数）的矩形边界上，
    // 会从圆角封面溢到下面的文字，看起来就是一块灰色矩形。
    val tileInteractionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = tileInteractionSource,
            indication = null,
            onClick = {
                HapticFeedback.lightTap(context)
                onClick()
            },
            onLongClick = {
                HapticFeedback.lightTap(context)
                onLongClick()
            }
        )
    } else {
        Modifier.clickable(
            interactionSource = tileInteractionSource,
            indication = null
        ) {
            HapticFeedback.lightTap(context)
            onClick()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.then(clickModifier)
    ) {
        // ???? - ??????????????????????????
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    // 抬起时阴影只跟封面方块的圆角。
                    // 放在外层（整列 = 封面+名称+张数）会在浅色模式画成一个罩住文字的灰色矩形框（r166）。
                    shape = RoundedCornerShape(LqRadius.Tile)
                    shadowElevation = if (isDragging) 16f else 0f
                }
                .clip(RoundedCornerShape(LqRadius.Tile))  // 3???????????
                .background(LqColor.card(isDarkTheme))
        ) {
            if (disableImageLoading) {
                // ????????????????????????
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LqColor.fillStrong(isDarkTheme))
                )
            } else if (coverUri != null && !loadFailed) {
                // ??????? - ?????????????????????????
                val coverCacheKey = remember(album.id) { "album_thumb_grid_${album.id}" }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverUri)
                        .size(coil.size.Size(150, 150))  // ????????3????????
                        .precision(coil.size.Precision.INEXACT)
                        .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)  // ???????
                        .memoryCacheKey(coverCacheKey)
                        .diskCacheKey(coverCacheKey)
                        .allowHardware(true)
                        .crossfade(false)  // ?????????????
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { loadFailed = true }
                )
            } else {
                // 无封面时用应用图标占位（纯装饰，不参与 TalkBack 播报）。
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(R.drawable.logo)
                        .crossfade(80)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (isSelected) LqColor.SelectionVeil else Color.Transparent)
                )
                SelectionIndicator(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ???? - 3????????????
        Text(
            text = album.name,
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        // 数量
        Text(
            text = stringResource(R.string.albums_view_photo_count, album.imageCount),
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
    }
}

/**
 * NAS 清单瓦片。呈现方式与 App 图集卡片统一：方块封面在上、名称/计数在下。
 * 封面用真实缩略图（手机侧 content:// 或 NAS 侧 WebDAV），没有才退回图标占位。
 */
@Composable
internal fun NasGalleryTile(
    row: com.liangqing.photos.deck.NasGalleryRow,
    onClick: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    /** r587：宽度由外层 Row 的 weight(1f) 决定（与图集瓦片同源）；圆角 12dp 与图集卡一致。 */
    modifier: Modifier = Modifier,
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null
) {
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                HapticFeedback.lightTap(context)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(LqRadius.Tile))
                .background(LqColor.fillStrong(isDarkTheme))
        ) {
            val coverLocalUri = row.coverLocalUri
            val coverNasPath = row.coverNasPath
            // r485：远端封面取不到（缓存清单里的文件已在 NAS 上删/移走 ⇒ 404）时，
            // 退回图标占位。以前这里什么都不画，瓦片是一块**空白方格**，看起来像坏了。
            var remoteFailed by remember(coverNasPath) { mutableStateOf(false) }
            val placeholder: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (row.kind) {
                            com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> Icons.Outlined.CloudDone
                            com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> Icons.Outlined.Smartphone
                            com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> Icons.AutoMirrored.Outlined.Rule
                            // r642：重复副本 —— 与「大小不同」的 Rule 区分开，用复制图标。
                            com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE -> Icons.Outlined.ContentCopy
                            com.liangqing.photos.deck.DeckListKind.QUARANTINE -> Icons.Outlined.Lock
                        },
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            when {
                coverLocalUri != null -> AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverLocalUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                coverNasPath != null && nasUrlFor != null && nasAuthHeader != null && !remoteFailed -> {
                    // r505：上次成功封面的记忆——第一帧就命中，候选链只在它失效时才逐条退让。
                    val appPrefs = rememberAppPreferences()
                    NasRowRemoteThumb(
                        nasPaths = row.nasCoverCandidates,
                        urlFor = nasUrlFor,
                        authHeader = nasAuthHeader,
                        preferredPath = appPrefs.nasCoverLastHit(row.kind.name),
                        onHit = { path -> appPrefs.recordNasCoverHit(row.kind.name, path) },
                        onFailed = { remoteFailed = true }
                    )
                }
                else -> placeholder()
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(row.kind.labelRes),
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when {
                !row.actionable -> stringResource(R.string.albums_view_nas_row_count_tripped, row.count)
                row.fromCache -> stringResource(R.string.albums_view_nas_row_count_aligning, row.count)
                else -> stringResource(R.string.albums_view_nas_row_count, row.count)
            },
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * NAS 远端封面：图片取缩略图、视频取首帧，复用隔离区/牌堆那条管线（限流 + 按字节缓存）。
 * 加载失败静默退回占位 —— 封面只是装饰，不该让这一行报错。
 */
/** r485：按扩展名判断是否值得走「抽视频首帧」那条慢路径。 */
private fun looksLikeVideo(path: String): Boolean {
    val ext = path.substringAfterLast('.', "").lowercase()
    return ext in setOf("mp4", "mov", "m4v", "3gp", "mkv", "avi", "webm", "ts", "mts")
}

@Suppress("ParameterNaming")
@Composable
internal fun NasRowRemoteThumb(
    /** r485：候选链（按时间从新到旧）。逐个试，第一个取到的就是封面。 */
    nasPaths: List<String>,
    urlFor: (String) -> String,
    authHeader: () -> String,
    /** r505：上次成功取到图的那条路径（prefs 记忆）；在候选链里时第一条就试它，冷缓存秒出图。 */
    preferredPath: String? = null,
    /** r505：封面真的取到图时回调（调用方写 prefs 记忆，永远指向最近一次可用的路径）。 */
    onHit: ((String) -> Unit)? = null,
    /** 全部候选都取不到（404 / 超限 / 解码失败）时回调，调用方退图标占位。 */
    onFailed: (() -> Unit)? = null
) {
    val key = nasPaths.joinToString("|")
    var bitmap by remember(key) { mutableStateOf<android.graphics.Bitmap?>(null) }
    // r546：NAS 地址/账号可能被用户改过；这两个 provider 每次重组都是新 lambda，
    // 不取最新的话封面会一直用旧地址去拉（改了配置也刷不出来）。
    val latestUrlFor by androidx.compose.runtime.rememberUpdatedState(urlFor)
    val latestAuthHeader by androidx.compose.runtime.rememberUpdatedState(authHeader)
    LaunchedEffect(key) {
        // r505：记忆路径优先，其余按候选链原序。
        val ordered = if (preferredPath != null && preferredPath in nasPaths) {
            listOf(preferredPath) + nasPaths.filter { it != preferredPath }
        } else nasPaths
        for (path in ordered) {
            // r481：瓦片封面排查日志——与 NasSyncViewModel 的 refreshed 日志对读，
            // 看路径变没变、加载有没有跟上。
            android.util.Log.i("LqCover", "tile load path=$path")
            // r505：超时分层——图片缩略图正常几百毫秒，6s 足够；视频抽帧那条慢路径
            // 保持 12s（r485 实测它才是会卡 20s+ 的）。以前统一 12s，串行候选链最坏
            // 12s×N，灰格几十秒就是这么来的。
            val timeoutMs = if (looksLikeVideo(path)) 12_000L else 6_000L
            val loaded = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                com.liangqing.photos.ui.loadImageThumbnail(
                    url = latestUrlFor(path),
                    authHeader = latestAuthHeader(),
                    targetPx = 160,
                    prefixOnly = false
                ) ?: if (looksLikeVideo(path)) {
                    // 只有视频才去抽首帧。图片路径取不到时若也走 MediaMetadataRetriever，
                    // 404/网络异常会卡到超时（r485 实测 20s+ 不返回，封面一直空白，
                    // 候选链根本轮不到下一张）。
                    com.liangqing.photos.ui.loadVideoFrame(
                        url = latestUrlFor(path),
                        authHeader = latestAuthHeader(),
                        targetPx = 160
                    )
                } else null
            }
            if (loaded != null) {
                onHit?.invoke(path)
                bitmap = loaded
                return@LaunchedEffect
            }
        }
        onFailed?.invoke()
    }
    val decoded = bitmap
    if (decoded != null) {
        androidx.compose.foundation.Image(
            bitmap = decoded.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
