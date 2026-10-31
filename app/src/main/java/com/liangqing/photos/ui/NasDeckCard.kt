package com.liangqing.photos.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.deck.DeckMedia
import com.liangqing.photos.deck.DeckSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 牌堆里的 NAS 卡片。
 *
 * 与 [com.tabula.v3.ui.components.ImageCard] 并列而不是改造它：那个组件吃的是本机 `ImageFile`，
 * 而 NAS 条目只有远端路径 —— 硬塞会让 `uri`/`id` 这些字段含义漂移，后面每处用到它们的地方都要重想。
 *
 * **先手机后 NAS**：手机照片照常立刻可用，NAS 卡片在这一侧按需加载缩略图（取头部先出半张、
 * 再换完整图），命中内存缓存时接近本地。加载失败的格子只显示占位图标，不阻塞整理。
 */
@Composable
fun NasDeckCard(
    item: DeckMedia,
    vm: NasSyncViewModel,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevation: Dp = 8.dp,
    /** 卡片底部的两行元数据。 */
    metadataLines: Pair<String?, String?> = null to null
) {
    val targetPx = with(LocalDensity.current) { 360.dp.toPx().toInt() }
    var frame by remember(item.key) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(item.key) { mutableStateOf(true) }

    LaunchedEffect(item.key) {
        val path = item.primaryNasPath
        if (path == null) {
            loading = false
            return@LaunchedEffect
        }
        val url = vm.urlFor(path)
        val auth = vm.authHeader()
        frame = withContext(Dispatchers.IO) {
            if (item.isVideo) {
                loadVideoFrame(url, auth, targetPx)
            } else {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = true)
            }
        }
        loading = false
        // 图片：头部先出"上半张"，稍后换完整图。只取头部会把大图显示成半张。
        if (!item.isVideo) {
            delay(200)
            withContext(Dispatchers.IO) {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = false)
            }?.let { frame = it }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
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
            .background(Color(0xFF1A1A1A)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    if (item.isVideo) Icons.Outlined.PlayCircleOutline else Icons.Outlined.Image,
                    contentDescription = null,
                    tint = Color(0xFF8E8E93)
                )
                if (loading) {
                    Text(
                        "加载中…",
                        color = Color(0xFF8E8E93),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 40.dp)
                    )
                }
            }
        }

        // 来源角标：必须一眼看出"这一张动的是 NAS"，否则会误以为删的是手机上的那张。
        Row(
            Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.CloudQueue,
                contentDescription = null,
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(11.dp)
            )
            androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
            Text(
                text = sourceLabel(item.source),
                color = Color(0xFFFFD54F),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }

        val (line1, line2) = metadataLines
        if (!line1.isNullOrEmpty() || !line2.isNullOrEmpty()) {
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                    )
                    .padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 10.dp)
            ) {
                line1?.let {
                    Text(it, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                line2?.let {
                    Text(it, color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun sourceLabel(source: DeckSource): String = when (source) {
    DeckSource.NAS_ONLY -> "NAS 独有"
    DeckSource.PHONE_ONLY -> "手机独有"
    DeckSource.SIZE_MISMATCH -> "大小不同"
    DeckSource.QUARANTINE -> "隔离区"
    DeckSource.LOCAL -> "本机"
}
