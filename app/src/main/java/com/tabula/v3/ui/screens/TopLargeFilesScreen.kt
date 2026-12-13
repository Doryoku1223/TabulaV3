package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import com.tabula.v3.ui.util.LqSizeFormat
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
// task: filter-dialogs-largefiles-i18n
import androidx.compose.ui.res.stringResource
import com.tabula.v3.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.components.LqTopBar

/**
 * r598（对标 LibrePhotos storage hotspots）：**最大 20 张照片**浏览页。
 *
 * 纯浏览（无删除/无操作——删除走查重页或相册页的既有通路），数据=调用方传入的全量
 * 照片按 [topLargeFiles] 排序取前 20。
 *
 * r871（P3-05）：新增**视频**一档。原先视频被排除的理由是"视频不是照片清理的对象"，
 * 但用户的实际痛点是手机被视频吃满 —— 而视频恰恰是单文件最贵的。两档并存，各自排各自的。
 */
internal fun topLargeFiles(images: List<ImageFile>, count: Int = 20): List<ImageFile> =
    images.asSequence()
        .filter { !it.isVideo }
        .filter { it.size > 0 }
        .sortedByDescending { it.size }
        .take(count)
        .toList()

/**
 * r871（P3-05）：最大的 N 个视频。与 [topLargeFiles] 同一口径（排除 0 字节、按大小降序、取前 N），
 * 只是把 `isVideo` 的筛选反过来 —— 两个函数不合并成带参数的一个，是为了让各自的护栏
 * 能独立钉住"视频不混进照片档"这件事（合并后参数传错就无声串档）。
 */
internal fun topLargeVideos(images: List<ImageFile>, count: Int = 20): List<ImageFile> =
    images.asSequence()
        .filter { it.isVideo }
        .filter { it.size > 0 }
        .sortedByDescending { it.size }
        .take(count)
        .toList()

@Composable
fun TopLargeFilesScreen(
    backgroundColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // r819：同上（调用点本来就是 mediaForAlbums，已是 ImmutableList）。
    images: ImmutableList<ImageFile>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    // r871：照片 / 视频两档。默认照片（与旧行为一致，老用户进来看到的就是原来那张表）。
    var showVideos by remember { mutableStateOf(false) }
    val list = remember(images, showVideos) {
        if (showVideos) topLargeVideos(images) else topLargeFiles(images)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        // r601：统一 LqTopBar（原 52dp + 左对齐，比其它页矮 4dp）
        LqTopBar(
            title = if (showVideos) stringResource(R.string.tlf_title_videos) else stringResource(R.string.tlf_title_photos),
            textColor = textColor,
            onBack = onNavigateBack
        )

        Text(
            text = if (showVideos) {
                stringResource(R.string.tlf_subtitle_videos)
            } else {
                stringResource(R.string.tlf_subtitle_photos)
            },
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            modifier = Modifier.padding(
                horizontal = 20.dp + com.tabula.v3.ui.components.LqResponsive.wideSideGutter(),
                vertical = 6.dp
            )
        )

        // r871：两档切换。用两枚文字胶囊而不是 TabRow —— 本页只有一组二元选择，
        // Tab 的下划线与整宽分割在这张"清单页"上显得过重。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp + com.tabula.v3.ui.components.LqResponsive.wideSideGutter(),
                    vertical = 4.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for ((label, video) in listOf(
                stringResource(R.string.tlf_tab_photos) to false,
                stringResource(R.string.tlf_tab_videos) to true
            )) {
                KindChip(
                    text = label,
                    selected = showVideos == video,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    isDarkTheme = isDarkTheme,
                    onClick = { showVideos = video }
                )
            }
        }

        if (list.isEmpty()) {
            // task: empty-state-unify —— 空列表占位统一到共享 EmptyStateView（图标圆底 + 粗体标题）。
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = if (showVideos) Icons.Outlined.Movie else Icons.Outlined.Image,
                    title = if (showVideos) {
                        stringResource(R.string.tlf_empty_videos)
                    } else {
                        stringResource(R.string.tlf_empty_photos)
                    }
                )
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp + com.tabula.v3.ui.components.LqResponsive.wideSideGutter(),
                vertical = 8.dp
            )
        ) {
            items(list, key = { it.id }) { img ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (img.isVideo) {
                        // 视频不加载首帧：Coil 的视频解码在部分机型上要额外解码器，
                        // 加载失败会留一个灰块，看起来像坏数据。这里用「胶片格 + 播放箭头」，
                        // 读者一眼知道是视频，不需要看到某一帧。
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(LqRadius.shape(LqRadius.Inset))
                                .background(secondaryTextColor.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.tlf_cd_video),
                                tint = secondaryTextColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(img.uri).crossfade(true).build(),
                            contentDescription = img.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(LqRadius.shape(LqRadius.Inset))
                                .background(secondaryTextColor.copy(alpha = 0.12f))
                        )
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = img.displayName,
                            color = textColor,
                            fontSize = LqFont.Body,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        // r583 同款坑：DATE_TAKEN 部分机型被 repo ×1000 爆 58846 年，
                        // 过 normalizeMillis 纠偏闸（与 memoriesOf 同源）
                        val cal = java.util.Calendar.getInstance().apply {
                            timeInMillis = com.tabula.v3.ui.screens.GalleryGrouping.normalizeMillis(
                                img.dateTaken ?: img.dateModified
                            )
                        }
                        Text(
                            text = "%04d-%02d-%02d · %s".format(
                                cal.get(java.util.Calendar.YEAR),
                                cal.get(java.util.Calendar.MONTH) + 1,
                                cal.get(java.util.Calendar.DAY_OF_MONTH),
                                LqSizeFormat.of(img.size)
                            ),
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption
                        )
                    }
                    // 大小单独右对齐放大号：本页的主角就是字节数
                    Text(
                        text = LqSizeFormat.of(img.size),
                        color = accentColor,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * r871：二选一的文字胶囊（照片 / 视频）。
 *
 * 选中态用强调色描边 + 淡底，未选中只留文字 —— 与设置页的 `SettingsRowSpec` chip 同一视觉语言，
 * 但这里不经过 `SettingsRowSpec`（那是搜索结果过滤用的，带搜索词，语义不同）。
 */
@Composable
private fun KindChip(
    text: String,
    selected: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f) else Color.Transparent
    val border = if (selected) accentColor else secondaryTextColor.copy(alpha = 0.35f)
    Text(
        text = text,
        color = if (selected) textColor else secondaryTextColor,
        fontSize = LqFont.Caption,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}
