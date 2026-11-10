package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.data.repository.SimilarGroupDetector
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * r363：§0.4 #6「清理中心」聚合页 v1。
 *
 * 只做**入口收拢**（§0.4 原文的可发现性诉求）：各清理专项一页可达，
 * 角标全是真实数据源（回收站张数 / 重复组数后台即时计算），不写死。
 * 大视频 / 截图录屏的子清单（需查看器+删除接线）留下一轮做完整。
 */
@Composable
fun CleanupHubScreen(
    recycleCount: Int,
    images: List<com.tabula.v3.data.model.ImageFile>,
    onNavigateBack: () -> Unit,
    onNavigateToDuplicates: () -> Unit,
    onNavigateToRecycleBin: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    /** r364：子清单批量删除走与各页同一条软删链路（softDeleteToRecycleBin）。 */
    onDeleteImages: (List<com.tabula.v3.data.model.ImageFile>) -> Unit = {},
    /** r364：软删过滤（r311 同类教训——原始 MediaStore 查询不过滤，删除会在子清单复活）。 */
    recycledKeys: Set<String> = emptySet()
) {
    val context = LocalContext.current
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = LqColor.card(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()

    // r364：子清单状态。videos 一次性加载（IO）；子列表用本地可变副本，
    // 批删后就地摘除（计数与列表一致），回收站角标由调用方状态自然更新。
    var videos by remember { mutableStateOf<List<com.tabula.v3.data.model.ImageFile>?>(null) }
    var subFiles by remember { mutableStateOf<List<com.tabula.v3.data.model.ImageFile>?>(null) }
    var subKind by remember { mutableStateOf<String?>(null) } // "big_video" | "screenshot"
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        videos = try {
            LocalImageRepository(context).loadVideos()
        } catch (_: Exception) {
            emptyList()
        }
    }
    val bigVideoFiles = videos
        ?.filter { it.size >= BIG_VIDEO_BYTES }
        ?.filterNot { it.key in recycledKeys }
        ?.sortedByDescending { it.size }
    val screenshotFiles = images.filter {
        it.bucketDisplayName?.equals("Screenshots", ignoreCase = true) == true ||
            it.displayName.startsWith("Screenshot", ignoreCase = true)
    }.filterNot { it.key in recycledKeys }

    // 重复组数：后台即时计算（dHash 缓存命中不解码；r243 补算过的照片比对是纯内存操作）。
    // 计算中显示「…」，异常归「没有」——绝不让角标比页面本身更重要。
    var duplicateGroupCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(images) {
        duplicateGroupCount = withContext(Dispatchers.Default) {
            try {
                val photos = images.filterNot { it.isVideo }
                if (photos.size < 2) 0
                else {
                    val detector = SimilarGroupDetector(context, ImageHashCache.getInstance(context))
                    detector.detectSimilarGroups(photos).size
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        // 顶部栏
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "清理中心",
                fontSize = LqFont.Title,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Text(
            text = "各清理专项收拢在这里。先清哪类，看完数字再决定。",
            fontSize = LqFont.Caption,
            color = secondaryTextColor,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        HubCard(
            icon = Icons.Outlined.Compare,
            iconTint = Color(0xFF64D2FF),
            title = "重复照片清理",
            badge = when {
                duplicateGroupCount == null -> "计算中…"
                duplicateGroupCount == 0 -> "暂未发现"
                else -> "疑似重复 ${duplicateGroupCount} 组"
            },
            description = "连拍、截图连发、微信多存的一模一样的照片。逐组对比，保留一张。",
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        ) {
            onNavigateToDuplicates()
        }

        HubCard(
            icon = Icons.Outlined.AutoDelete,
            iconTint = Color(0xFFFF453A),
            title = "回收站",
            badge = if (recycleCount > 0) "待处理 ${recycleCount} 张" else "空",
            description = "删掉的照片都在这里待 30 天，可还原、可彻底删除。",
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        ) {
            onNavigateToRecycleBin()
        }

        HubCard(
            icon = Icons.Outlined.DataUsage,
            iconTint = Color(0xFF30D158),
            title = "存储占用",
            badge = "",
            description = "照片 / 视频各占多少、约可释放多少（含回收站估算）。",
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        ) {
            onNavigateToStatistics()
        }

        // r364：大视频与截图录屏两张实卡（子清单进 CollectionScreen 形态，批量软删）。
        HubCard(
            icon = Icons.Outlined.Videocam,
            iconTint = Color(0xFFFF9F0A),
            title = "大视频",
            badge = when {
                bigVideoFiles == null -> "…"
                bigVideoFiles.isEmpty() -> "没有 ≥10MB 的视频"
                else -> "${bigVideoFiles.size} 个 ≥10MB"
            },
            description = "按大小找视频，勾选批量移入回收站。",
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        ) {
            bigVideoFiles?.let {
                subFiles = it
                subKind = "big_video"
            }
        }

        HubCard(
            icon = Icons.Outlined.Screenshot,
            iconTint = Color(0xFFBF5AF2),
            title = "截图录屏",
            badge = if (screenshotFiles.isEmpty()) "没有截图" else "共 ${screenshotFiles.size} 张",
            description = "按来源找截图与录屏，勾选批量移入回收站。",
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        ) {
            if (screenshotFiles.isNotEmpty()) {
                subFiles = screenshotFiles
                subKind = "screenshot"
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    // r364：子清单（CollectionScreen 形态，与四清单同款筛选/多选/批量条）。
    // 批删走与各页同一条软删链路；就地摘除让列表与角标一致。
    val currentSub = subFiles
    if (currentSub != null && subKind != null) {
        val isBigVideo = subKind == "big_video"
        val entries = currentSub.map { f ->
            com.liangqing.photos.ui.CollectionEntry(
                id = f.uri.toString(),
                title = f.displayName,
                subtitle = com.tabula.v3.data.repository.StorageStatsManager.formatBytesShort(f.size),
                isVideo = f.isVideo,
                sizeBytes = f.size,
                timeMillis = f.dateModified
            )
        }
        com.liangqing.photos.ui.CollectionScreen(
            title = if (isBigVideo) "大视频" else "截图录屏",
            subtitle = if (isBigVideo) "≥10MB 的视频，共 ${currentSub.size} 个" else "截图与录屏，共 ${currentSub.size} 张",
            entries = entries,
            emptyText = if (isBigVideo) "没有 ≥10MB 的视频" else "没有截图与录屏",
            onBack = { subFiles = null; subKind = null },
            onOpen = { id, _ ->
                viewerIndex = currentSub.indexOfFirst { it.uri.toString() == id }
            },
            actions = { selected ->
                BatchActionItem(
                    icon = androidx.compose.material.icons.Icons.Outlined.Delete,
                    label = "移入回收站",
                    tint = Color(0xFFFF453A),
                    onClick = {
                        val victims = currentSub.filter { it.uri.toString() in selected }
                        if (victims.isNotEmpty()) {
                            onDeleteImages(victims)
                            subFiles = currentSub.filterNot { it.uri.toString() in selected }
                        }
                    }
                )
            },
            thumbnail = { entry, thumbModifier ->
                coil.compose.AsyncImage(
                    model = entry.id,
                    contentDescription = entry.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = thumbModifier
                )
            }
        )
    }

    // 子清单查看器（本地管线）：预览用，批量删除走列表勾选。
    viewerIndex?.let { idx ->
        val viewerFiles = subFiles ?: emptyList()
        com.tabula.v3.ui.components.SwipeableViewerOverlay(
            viewerState = com.tabula.v3.ui.components.SwipeableViewerState(
                images = viewerFiles,
                initialIndex = idx.coerceIn(0, (viewerFiles.size - 1).coerceAtLeast(0))
            ),
            onDismiss = { viewerIndex = null }
        )
    }
}

/** r364：大视频判据与 #7 存储占用同口径（≥10MB）。 */
private const val BIG_VIDEO_BYTES: Long = 10L * 1024L * 1024L

@Composable
private fun HubCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    badge: String,
    description: String,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(iconTint.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = LqFont.Body, fontWeight = FontWeight.Bold, color = textColor)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                fontSize = LqFont.Caption,
                color = secondaryTextColor
            )
        }
        if (badge.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = badge, fontSize = LqFont.Caption, color = secondaryTextColor)
        }
    }
}
