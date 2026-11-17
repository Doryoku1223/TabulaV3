package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.StorageStatsManager
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme

/**
 * r598（对标 LibrePhotos storage hotspots）：**最大 20 张照片**浏览页。
 *
 * 纯浏览（无删除/无操作——删除走查重页或相册页的既有通路），数据=调用方传入的全量
 * 照片按 [topLargeFiles] 排序取前 20。视频不参与（与文字索引同一口径：视频不是
 * 「照片清理」的对象，且 SizeBucket 筛选历史上也只覆盖照片）。
 */
internal fun topLargeFiles(images: List<ImageFile>, count: Int = 20): List<ImageFile> =
    images.asSequence()
        .filter { !it.isVideo }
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
    images: List<ImageFile>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val top = remember(images) { topLargeFiles(images) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor
                )
            }
            Text(
                text = "最大 20 张照片",
                color = textColor,
                fontSize = LqFont.Title,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        Text(
            text = "按文件大小降序 · 不含视频。看一眼哪些照片最占地方，清理走查重页或相册页。",
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        if (top.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("没有照片", color = secondaryTextColor, fontSize = LqFont.Callout)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp, vertical = 8.dp
            )
        ) {
            items(top, key = { it.id }) { img ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(img.uri).crossfade(true).build(),
                        contentDescription = img.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(secondaryTextColor.copy(alpha = 0.12f))
                    )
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
                                StorageStatsManager.formatBytesShort(img.size)
                            ),
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption
                        )
                    }
                    // 大小单独右对齐放大号：本页的主角就是字节数
                    Text(
                        text = StorageStatsManager.formatBytesShort(img.size),
                        color = accentColor,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
