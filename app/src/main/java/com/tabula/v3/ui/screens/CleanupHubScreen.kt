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
    onNavigateToStatistics: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = LqColor.card(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()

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

        // r364 预留：大视频 / 截图录屏子清单（需查看器与删除接线后一并上）。
        HubCard(
            icon = Icons.Outlined.Delete,
            iconTint = Color(0xFFFF9F0A),
            title = "大视频与截图录屏",
            badge = "即将上线",
            description = "按大小找视频、按来源找截图录屏，批量清理。",
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        ) {
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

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
