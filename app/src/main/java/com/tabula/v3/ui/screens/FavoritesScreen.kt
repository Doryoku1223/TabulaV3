package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.liangqing.photos.ui.MediaBrowser
import com.liangqing.photos.ui.MediaViewMode
import com.tabula.v3.data.model.ImageFile
import com.liangqing.photos.ui.BrowserItem
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.VideoTileFrame
import com.tabula.v3.ui.components.lqCardColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * r566（收藏夹刀二）：收藏浏览页。
 *
 * 数据 = AppPreferences.favoriteImageIds ∩ MediaStore 全量（getAllMedia，含视频、含已归类
 * —— 收藏不受「清理池排除已归类」影响，主界面 allImages 会漏）。宫格复用 MediaBrowser，
 * 查看器复用 SwipeableViewerOverlay（r565 的心形在这里同样能切换）。
 *
 * 入口：设置 → 浏览体验 → 收藏（r551 文字索引页同款挂法）。
 */
// 颜色参数只留实际用到的三枚（cardColor/accentColor 本页用不上，没进签名）。
@Composable
fun FavoritesScreen(
    backgroundColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    val favPrefs = remember(context) { AppPreferences(context) }
    var favoriteIds by remember { mutableStateOf(favPrefs.favoriteImageIds) }
    var allMedia by remember { mutableStateOf<List<ImageFile>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        loading = true
        allMedia = runCatching { LocalImageRepository(context).getAllMedia() }.getOrDefault(emptyList())
        loading = false
        // 回页时重读一次偏好：在别处（查看器）取消收藏后回来列表要跟上
        favoriteIds = favPrefs.favoriteImageIds
    }

    val favorites = remember(allMedia, favoriteIds) {
        allMedia.filter { it.id.toString() in favoriteIds }
    }
    val byId = remember(favorites) { favorites.associateBy { it.id.toString() } }
    val items = remember(favorites) {
        favorites.map { BrowserItem(id = it.id.toString(), title = it.displayName, subtitle = "", isVideo = it.isVideo) }
    }

    var viewerState by remember { mutableStateOf<SwipeableViewerState?>(null) }

    Box(modifier.fillMaxSize().background(backgroundColor)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏：返回 + 标题（与 OcrIndexScreen 同款骨架）
            androidx.compose.foundation.layout.Row(
                Modifier
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(onClick = onNavigateBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = textColor
                    )
                }
                Text(
                    text = "收藏",
                    color = textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = when {
                    loading -> "加载中…"
                    else -> "${favorites.size} 张"
                },
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(8.dp))

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("加载中…", color = secondaryTextColor, fontSize = LqFont.Callout)
                }
                favorites.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "还没有收藏的照片。\n在查看大图时点底部的 ♥ 收藏，照片会出现在这里。",
                        color = secondaryTextColor,
                        fontSize = LqFont.Callout,
                        lineHeight = LqFont.Callout * 1.4f,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                else -> MediaBrowser(
                    items = items,
                    mode = MediaViewMode.GRID,
                    selected = emptySet(),
                    onToggle = {},
                    onDeselect = {},
                    columns = 3,
                    tileColor = lqCardColor(isDarkTheme),
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    modifier = Modifier.fillMaxSize(),
                    onOpen = { id, rect ->
                        val idx = favorites.indexOfFirst { it.id.toString() == id }
                        if (idx >= 0) viewerState = SwipeableViewerState(images = favorites, initialIndex = idx, sourceRect = rect)
                    }
                ) { entry, thumbModifier ->
                    val img = byId[entry.id]
                    Box(
                        thumbModifier.background(secondaryTextColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (img == null) return@MediaBrowser
                        if (img.isVideo) {
                            VideoTileFrame(uri = img.uri, displayName = img.displayName)
                        } else {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(img.uri).crossfade(true).build(),
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                }
            }
        }

        // 查看器：心形收藏在这里同样能切换（r565 刀一接口）
        viewerState?.let { state ->
            SwipeableViewerOverlay(
                viewerState = state,
                onDismiss = { viewerState = null },
                isFavorite = { image -> image.id.toString() in favoriteIds },
                onToggleFavorite = { image ->
                    val id = image.id.toString()
                    val next = if (id in favoriteIds) favoriteIds - id else favoriteIds + id
                    favPrefs.favoriteImageIds = next
                    favoriteIds = next
                    // 收藏页里取消收藏：从查看器序列摘掉这张；删空了就关查看器
                    val remaining = state.images.filterNot { it.id.toString() == id }
                    viewerState = if (remaining.isEmpty()) null else state.copy(images = remaining)
                }
            )
        }
    }
}
