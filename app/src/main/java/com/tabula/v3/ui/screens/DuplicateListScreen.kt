package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.DupGroup
import com.tabula.v3.data.repository.DupMember
import com.tabula.v3.data.repository.DuplicateInventory
import com.tabula.v3.data.repository.SimilarGroup
import com.tabula.v3.data.repository.SimilarGroupDetector
import com.tabula.v3.data.repository.SimilarPairPolicy
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors

/**
 * r240：重复/相似清单改成「一次只比两张」。
 *
 * 用户 2026-11-06 报障：旧版一组 30 张挤成一行 58dp 小图（一行只显示 6 张、其余被裁掉），
 * 缩略图既不能点开看大图也不能选中，按钮却写「保留绿勾这张 · 其余 29 张进回收站」——
 * 等于在看不见 24 张的情况下一次删 29 张。三项拍板口径：
 * ① 两两对比（先点选要删的那张、再确认，每次只删 1 张，可放大看大图）
 * ② 顶部「一键清掉这些」整个下线
 * ③ 判定收紧到 SimilarPairPolicy（指纹 ≤6 + 同分辨率 + 禁止跨组串接）并重新识别
 *
 * 判定仍只有引擎那一份，页面不自己算相似度；删除仍只走调用方注入的软删链路
 * （回收站可还原、当场可撤销），不在这里长出第二种删除语义。视频依旧不参与。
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

    // null = 还没算完。只在「首次拿到图库」和手动重新比对时算；
    // 每删 1 张都用本地摘除，不再触发全库重新聚类（旧版 LaunchedEffect(images.size) 会重算）。
    var groups by remember { mutableStateOf<List<SimilarGroup>?>(null) }
    var removedKeys by remember { mutableStateOf(setOf<String>()) }
    var handledKeys by remember { mutableStateOf(setOf<String>()) }
    var skippedGroupIds by remember { mutableStateOf(setOf<String>()) }
    var scanTick by remember { mutableIntStateOf(0) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var zoomImage by remember { mutableStateOf<ImageFile?>(null) }
    var feedback by remember { mutableStateOf("") }

    LaunchedEffect(images.isNotEmpty(), scanTick) {
        if (images.isEmpty()) return@LaunchedEffect
        groups = SimilarGroupDetector(context, ImageHashCache.getInstance(context))
            .detectSimilarGroups(images)
        removedKeys = emptySet()
        handledKeys = emptySet()
        skippedGroupIds = emptySet()
        selectedKey = null
        feedback = ""
    }

    val byKey = remember(images) { images.associateBy { it.key } }
    // 每组以「建议保留那张」为基准，其余每张配一对；已删、已看过、已跳过的对不再出现。
    val pairs = remember(groups, removedKeys, handledKeys, skippedGroupIds, byKey) {
        groups.orEmpty()
            .filterNot { it.id in skippedGroupIds }
            .flatMap { group ->
                val alive = group.images.filterNot { it.key in removedKeys }
                SimilarPairPolicy.pairKeys(alive.map { it.toDupMember() })
                    .filterNot { (_, candidateKey) -> candidateKey in handledKeys }
                    .mapNotNull { (keepKey, candidateKey) ->
                        val keep = byKey[keepKey]
                        val candidate = byKey[candidateKey]
                        if (keep != null && candidate != null) {
                            Triple(group.id, keep, candidate)
                        } else {
                            null
                        }
                    }
            }
    }
    val current = pairs.firstOrNull()

    fun deleteSelected() {
        val victim = selectedKey?.let { byKey[it] }
        val candidateKey = current?.third?.key
        if (victim != null && candidateKey != null) {
            onDeleteBatch(listOf(victim))
            removedKeys = removedKeys + victim.key
            handledKeys = handledKeys + candidateKey
            selectedKey = null
            feedback = "已把 1 张移入回收站 · 可还原，也可当场撤销"
        }
    }

    fun keepBoth() {
        val candidateKey = current?.third?.key ?: return
        handledKeys = handledKeys + candidateKey
        selectedKey = null
        feedback = "两张都保留"
    }

    fun skipGroup() {
        val groupId = current?.first ?: return
        skippedGroupIds = skippedGroupIds + groupId
        selectedKey = null
        feedback = "已跳过这组"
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

            current == null -> EmptyState(
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                accentColor = accentColor,
                onRescan = { scanTick++ }
            )

            else -> {
                val groupId = current.first
                val keep = current.second
                val candidate = current.third

                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "还剩 ${pairs.size} 对 · 共 ${groups.orEmpty().size} 组",
                        color = textColor,
                        fontSize = LqFont.Body,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "一次只比两张。先点选要删的那张，再确认；每次只删 1 张，移入回收站可还原。",
                        color = secondaryTextColor,
                        fontSize = LqFont.Caption
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompareCard(
                            image = keep,
                            modifier = Modifier.weight(1f),
                            selected = selectedKey == keep.key,
                            onSelect = { selectedKey = keep.key },
                            onZoom = { zoomImage = keep },
                            cardColor = cardColor,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = accentColor
                        )
                        CompareCard(
                            image = candidate,
                            modifier = Modifier.weight(1f),
                            selected = selectedKey == candidate.key,
                            onSelect = { selectedKey = candidate.key },
                            onZoom = { zoomImage = candidate },
                            cardColor = cardColor,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = accentColor
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    val enabled = selectedKey != null
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (enabled) TabulaColors.DangerRed else cardColor)
                            .border(
                                width = 0.5.dp,
                                color = if (enabled) TabulaColors.DangerRed else secondaryTextColor.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { if (enabled) deleteSelected() }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (enabled) "把选中的这 1 张移入回收站" else "先点选要删除的那一张",
                            color = if (enabled) Color.White else secondaryTextColor,
                            fontSize = LqFont.Callout,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "两张都保留",
                            color = accentColor,
                            fontSize = LqFont.Caption,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { keepBoth() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "跳过这组",
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { skipGroup() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "重新比对",
                            color = accentColor,
                            fontSize = LqFont.Caption,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { scanTick++ }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    if (feedback.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = feedback,
                            color = TabulaColors.SuccessGreen,
                            fontSize = LqFont.Caption
                        )
                    }
                }
            }
        }
    }

    if (zoomImage != null) {
        Dialog(
            onDismissRequest = { zoomImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { zoomImage = null },
                contentAlignment = Alignment.Center
            ) {
                coil.compose.AsyncImage(
                    model = zoomImage!!.uri,
                    contentDescription = zoomImage!!.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private fun ImageFile.toDupMember() = DupMember(
    key = key,
    sizeBytes = size,
    // 分辨率一律取「旋转后」的实际宽高，与引擎判定口径同一份。
    width = actualWidth,
    height = actualHeight,
    timeMillis = dateModified
)

@Composable
private fun CompareCard(
    image: ImageFile,
    modifier: Modifier,
    selected: Boolean,
    onSelect: () -> Unit,
    onZoom: () -> Unit,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .border(
                width = if (selected) 2.dp else 0.5.dp,
                color = if (selected) accentColor else secondaryTextColor.copy(alpha = 0.25f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(8.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(secondaryTextColor.copy(alpha = 0.12f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onSelect() },
            contentAlignment = Alignment.Center
        ) {
            coil.compose.AsyncImage(
                model = image.uri,
                contentDescription = image.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xAA000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onZoom() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(text = "放大", color = Color.White, fontSize = LqFont.Micro)
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(TabulaColors.DangerRed)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(text = "将删除", color = Color.White, fontSize = LqFont.Micro)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = image.displayName,
            color = textColor,
            fontSize = LqFont.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = DuplicateInventory.formatBytes(image.size),
            color = secondaryTextColor,
            fontSize = LqFont.Micro
        )
        Text(
            text = "${image.actualWidth} × ${image.actualHeight}",
            color = secondaryTextColor,
            fontSize = LqFont.Micro
        )
    }
}

@Composable
private fun EmptyState(
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onRescan: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))
        Text(
            text = "没有需要比对的相似照片",
            color = textColor,
            fontSize = LqFont.Callout,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "只认画面高度一致、分辨率相同的照片；连拍和不同角度的不会再被收进来。",
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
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
