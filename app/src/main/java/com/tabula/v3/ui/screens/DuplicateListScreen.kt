package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.DupGroup
import com.tabula.v3.data.repository.DupMember
import com.tabula.v3.data.repository.DuplicateInventory
import com.tabula.v3.data.repository.SimilarGroup
import com.tabula.v3.data.repository.SimilarGroupDetector
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors

/**
 * r233：重复/相似清单（专项清理）。
 *
 * 判定**不新造**：把牌堆「相似推荐」用的 `SimilarGroupDetector`（dHash + 多维打分 + 并查集）
 * 原样摊平成一页 —— 那边负责"边整理边碰一组"，这页负责"一次看清全库有几组、占多少空间"，
 * 阈值与连边规则只有引擎那一份。
 *
 * 三条刻意的设计：
 * - **一键清理只吃"字节数与分辨率都相同"的那部分**。引擎连边最松可以到汉明 ≤14，
 *   那已经把连拍、挪一步重拍的都收进组了；让一键去删那种组等于替用户把连拍删光。
 *   其余相似组保持"一组一组自己确认"。
 * - **删除只走调用方注入的那一条软删链路**（`softDeleteToRecycleBin`）：可撤销、可还原，
 *   不在这里长出第二种删除语义。
 * - **视频不在列**：引擎自己排除视频（dHash 是图像指纹，视频没有可用指纹），这页不另算一遍。
 */
@Composable
fun DuplicateListScreen(
    images: List<ImageFile>,
    onBack: () -> Unit,
    onDeleteBatch: (List<ImageFile>) -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val cardColor = when {
        LocalLiquidGlassEnabled.current -> TabulaColors.LiquidGlass.GlassSurface
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val textColor = when {
        LocalLiquidGlassEnabled.current -> TabulaColors.LiquidGlass.TextPrimary
        isDarkTheme -> Color.White
        else -> Color.Black
    }
    val secondaryTextColor = Color(0xFF8E8E93)
    val accentColor = Color(0xFF007AFF)

    // null = 还没算完。第一次打开要为候选图现算指纹（缓存在 SharedPreferences，之后只重聚类的）。
    var groups by remember { mutableStateOf<List<SimilarGroup>?>(null) }
    var dismissedIds by remember { mutableStateOf(setOf<String>()) }
    var scanTick by remember { mutableIntStateOf(0) }
    var showBulkConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(images.size, scanTick) {
        groups = SimilarGroupDetector(context, ImageHashCache.getInstance(context))
            .detectSimilarGroups(images)
    }

    val shown = groups.orEmpty().filterNot { it.id in dismissedIds }
    val dupGroups = remember(shown) { shown.map { it.toDupGroup() } }
    val bulkPlan = remember(dupGroups) { DuplicateInventory.exactDeletePlan(dupGroups) }
    val byKey = remember(images) { images.associateBy { it.key } }

    fun deleteKeys(keys: List<String>) {
        val victims = keys.mapNotNull { key -> byKey[key] }
        if (victims.isNotEmpty()) {
            onDeleteBatch(victims)
            // 池子会随软删变短，LaunchedEffect(images.size) 于是重算；这里只把已处理的组立刻摘掉。
            dismissedIds = dismissedIds + shown.filter { g -> g.images.any { it.key in keys } }.map { it.id }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor
                )
            }
            Text(
                text = "重复照片清理",
                color = textColor,
                fontSize = LqFont.Title,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        when {
            groups == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                    Text(
                        text = "正在比对全库…",
                        color = secondaryTextColor,
                        fontSize = LqFont.Caption,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            shown.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(48.dp))
                Text(
                    text = if (groups.orEmpty().isEmpty()) "没找到相似的照片" else "该组都已处理完",
                    color = textColor,
                    fontSize = LqFont.Callout,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "判定只看 10 分钟内拍摄的同一台设备照片，视频不参与 —— " +
                        "跨月翻拍、连拍之外的重复不会出现在这里。",
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption,
                    textAlign = TextAlign.Center
                )
            }

            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    SummaryCard(
                        groupCount = shown.size,
                        itemCount = shown.sumOf { it.size },
                        bulkPlan = bulkPlan,
                        onBulk = { showBulkConfirm = true },
                        onRescan = { scanTick++ },
                        cardColor = cardColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = accentColor
                    )
                }
                items(shown, key = { it.id }) { group ->
                    GroupCard(
                        group = group,
                        cardColor = cardColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = accentColor,
                        onKeepOne = {
                            val dup = group.toDupGroup()
                            deleteKeys(DuplicateInventory.deletePlanFor(dup).map { it.key })
                        },
                        onDismissGroup = { dismissedIds = dismissedIds + group.id }
                    )
                }
            }
        }
    }

    if (showBulkConfirm) {
        TabulaDialog(
            title = "清理完全相同的重复项",
            text = DuplicateInventory.summaryLines(dupGroups, bulkPlan).joinToString("\n") +
                "\n\n移入后可在回收站还原，也可以当场点「撤销」。",
            confirmText = "移入回收站 ${bulkPlan.size} 项",
            cancelText = "取消",
            isDestructive = true,
            onConfirm = {
                showBulkConfirm = false
                deleteKeys(bulkPlan.map { it.key })
            },
            onDismiss = { showBulkConfirm = false }
        )
    }
}

private fun SimilarGroup.toDupGroup() = DupGroup(
    id = id,
    members = images.map {
        DupMember(
            key = it.key,
            sizeBytes = it.size,
            // 分辨率一律取"旋转后"的实际宽高，与引擎的判定口径同一份，否则两边算出的"相同"不是一回事。
            width = it.actualWidth,
            height = it.actualHeight,
            timeMillis = it.dateModified
        )
    }
)

@Composable
private fun SummaryCard(
    groupCount: Int,
    itemCount: Int,
    bulkPlan: List<DupMember>,
    onBulk: () -> Unit,
    onRescan: () -> Unit,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .padding(14.dp)
    ) {
        Text(
            text = "$groupCount 组 · 共 $itemCount 张相似照片",
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (bulkPlan.isEmpty()) "其中没有「字节数与分辨率都相同」的项，只能逐组确认。"
            else "其中 ${bulkPlan.size} 项字节数与分辨率完全相同，约可释放 " +
                DuplicateInventory.formatBytes(bulkPlan.sumOf { it.sizeBytes }) + "。",
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // 形态沿用 App 里既有的"文字即按钮"（手机独有清单的「恢复」、四清单的条目动作），不新造控件。
            if (bulkPlan.isNotEmpty()) {
                Text(
                    text = "一键清掉这些",
                    color = TabulaColors.DangerRed,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onBulk() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            Box(Modifier.weight(1f))
            Text(
                text = "重新比对",
                color = accentColor,
                fontSize = LqFont.Caption,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onRescan() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun GroupCard(
    group: SimilarGroup,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onKeepOne: () -> Unit,
    onDismissGroup: () -> Unit
) {
    val keepKey = remember(group) { DuplicateInventory.keepOf(group.toDupGroup())?.key }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .padding(10.dp)
    ) {
        Text(
            text = "${group.size} 张相似 · ${DuplicateInventory.formatBytes(group.images.sumOf { it.size })}",
            color = secondaryTextColor,
            fontSize = LqFont.Micro
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            group.images.forEach { image ->
                Box {
                    Box(Modifier.size(58.dp).background(secondaryTextColor.copy(alpha = 0.18f))) {
                        coil.compose.AsyncImage(
                            model = image.uri,
                            contentDescription = image.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp))
                        )
                    }
                    if (image.key == keepKey) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(TabulaColors.SuccessGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                color = Color.White,
                                fontSize = LqFont.Micro,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "保留绿勾这张 · 其余 ${group.size - 1} 张进回收站",
                color = TabulaColors.DangerRed,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onKeepOne() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Box(Modifier.weight(1f))
            Text(
                text = "整组保留",
                color = accentColor,
                fontSize = LqFont.Caption,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismissGroup() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}
