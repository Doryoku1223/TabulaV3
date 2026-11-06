package com.tabula.v3.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import coil.compose.AsyncImage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liangqing.photos.hash.HashBackfillScheduler
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.data.cache.HashBackfillPolicy
import com.tabula.v3.data.cache.HashBackfillProgress
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.PairZoomPolicy
import com.tabula.v3.data.repository.DupGroup
import com.tabula.v3.data.repository.DupMember
import com.tabula.v3.data.repository.DuplicateHandledStore
import com.tabula.v3.data.repository.DuplicateInventory
import com.tabula.v3.data.repository.SimilarGroup
import com.tabula.v3.data.repository.SimilarGroupDetector
import com.tabula.v3.data.repository.SimilarPairPolicy
import com.tabula.v3.data.repository.VideoDuplicatePolicy
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.VideoTileFrame
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlin.math.abs

/**
 * r244：重复/相似清单改「上下双窗 + 共享缩放」。
 *
 * 用户 2026-11-06 报「界面太丑、顶部都是黑的」，拍板四项：
 * ① 配色跟随系统主题（浅色 = 浅灰卡片窗 + 白信息条，深色 = 深灰卡片窗）；
 * ② 两窗共用同一份 scale / pan / 缩放中心：双指缩放、单指平移、点任一窗以该点为中心放大一档，
 *    另一窗同步，方便对齐比对细节；双击回 1×；
 * ③ **1× 时上滑仍删**（绿条 + 全局撤销条），放大后单指只平移，绝不误删；
 * ④ 移除 r242 的固定框同步卷动与满宽等比，双窗固定各半高；
 *    信息条、r243 进度细条、底部三按钮、全屏大图全部保留。
 *
 * 判定仍只有引擎那一份；删除只走调用方注入的软删链路（回收站可还原、当场可撤销）。
 * 视频依旧不参与。
 */

/** 两窗共享的变换状态。放在父层，任一窗写入都会让两窗一起重绘。 */
private data class ZoomViewState(
    val scale: Float = PairZoomPolicy.MIN_SCALE,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f
)

/** r244 配色跟随系统主题，四块纯黑全部换掉。 */
private data class PairColors(
    val pageBg: Color,
    val windowBg: Color,
    val infoBg: Color,
    val infoText: Color,
    val infoSecondary: Color,
    val divider: Color,
    val topBar: Color,
    val textColor: Color,
    val secondaryText: Color,
    /** r245：底部文字胶囊的底色，与整理范围页 ScopeChip 同一套视觉。 */
    val chipBg: Color
)

@Composable
private fun rememberPairColors(): PairColors {
    val dark = LocalIsDarkTheme.current
    return remember(dark) {
        if (dark) {
            PairColors(
                pageBg = Color(0xFF1C1C1E),
                windowBg = Color(0xFF1C1C1E),
                infoBg = Color(0xFF2C2C2E),
                infoText = Color(0xFFF2F2F7),
                infoSecondary = Color(0xFFB4B2A9),
                divider = Color(0xFF3A3A3C),
                topBar = Color(0xFF1C1C1E),
                textColor = Color.White,
                secondaryText = Color(0xFF8E8E93),
                chipBg = Color(0xFF3A3A3C)
            )
        } else {
            PairColors(
                pageBg = Color(0xFFF2F2F7),
                windowBg = Color(0xFFF2F2F7),
                infoBg = Color.White,
                infoText = Color(0xFF2C2C2A),
                infoSecondary = Color(0xFF888780),
                divider = Color(0xFFE5E5EA),
                topBar = Color(0xFFF2F2F7),
                textColor = Color.Black,
                secondaryText = Color(0xFF8E8E93),
                chipBg = Color(0xFFE5E5EA)
            )
        }
    }
}

@Composable
fun DuplicateListScreen(
    images: List<ImageFile>,
    onBack: () -> Unit,
    onDeleteBatch: (List<ImageFile>) -> Unit,
    /** r249：回收站实时快照（张数 + 字节），空态「待释放」用。 */
    recycleCount: Int = 0,
    recycleBytes: Long = 0L,
    /** r251：视频池（与照片池分开查重——判定口径不同，见 VideoDuplicatePolicy）。 */
    videos: List<ImageFile> = emptyList()
) {
    val context = LocalContext.current
    val colors = rememberPairColors()
    val accentColor = Color(0xFF007AFF)
    // r249：清理战果累计（全 App 软删链路尾端累加，持久化）。
    val statsStore = remember { com.tabula.v3.data.repository.CleanupStatsStore(context) }
    var cumStats by remember { mutableStateOf(statsStore.load()) }

    var groups by remember { mutableStateOf<List<SimilarGroup>?>(null) }
    var removedKeys by remember { mutableStateOf(setOf<String>()) }
    var handledKeys by remember { mutableStateOf(setOf<String>()) }
    var scanTick by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    /** r245：本轮累计删了几张。用户反馈「删多张都是 1」，所以反馈里写累计数。 */
    var deletedThisSession by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf(ZoomViewState()) }
    var hintName by remember { mutableStateOf<String?>(null) }
    var fullOpen by remember { mutableStateOf(false) }
    var fullStartIndex by remember { mutableIntStateOf(0) }
    // r247：翻看游标——1× 水平滑切上/下一组（不处理当前组）。
    var cursorIndex by remember { mutableIntStateOf(0) }

    // r248（方案 A）：跳过/保留的已处理记录持久化——重开 App 不再回到队列；
    // 反悔走「已处理记录」页（单个恢复 / 全部重置）。删除不进这里（回收站过滤天然管）。
    val handledStore = remember { DuplicateHandledStore(context) }
    var handledRecords by remember { mutableStateOf(handledStore.load()) }
    var showHandled by remember { mutableStateOf(false) }
    val skipIds = remember(handledRecords) {
        handledRecords.filter { it.decision == DuplicateHandledStore.DECISION_SKIP }.map { it.id }.toSet()
    }
    val keepPairIds = remember(handledRecords) {
        handledRecords.filter { it.decision == DuplicateHandledStore.DECISION_KEEP }.map { it.id }.toSet()
    }

    fun resetZoom() {
        zoom = ZoomViewState()
        hintName = null
    }

    // r243：后台补算进度（Worker 写、页面每秒读一次），顶部细条据此显示，算完自动消失。
    val backfillStore = remember { HashBackfillProgress(context) }
    val backfill by produceState(initialValue = backfillStore.snapshot(), key1 = Unit) {
        while (isActive) {
            value = backfillStore.snapshot()
            delay(1000L)
        }
    }
    var notifyGranted by remember { mutableStateOf(NasNotifier.canNotify(context)) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { notifyGranted = NasNotifier.canNotify(context) }

    LaunchedEffect(Unit) { HashBackfillScheduler.enqueueIfNeeded(context) }

    LaunchedEffect(images.isNotEmpty(), scanTick) {
        if (images.isEmpty()) return@LaunchedEffect
        groups = SimilarGroupDetector(context, ImageHashCache.getInstance(context))
            .detectSimilarGroups(images)
        removedKeys = emptySet()
        handledKeys = emptySet()
        feedback = ""
        deletedThisSession = 0
        cursorIndex = 0
        resetZoom()
    }

    // r251：视频重复组（模式切换后展示）；被删成员即时出组，组 <2 人整组消失。
    var removedVideoKeys by remember { mutableStateOf(setOf<String>()) }
    val videoGroups by produceState(
        initialValue = emptyList<List<ImageFile>>(), key1 = videos, key2 = removedVideoKeys
    ) {
        value = withContext(Dispatchers.Default) {
            VideoDuplicatePolicy.groupVideos(videos.filterNot { it.key in removedVideoKeys })
        }
    }
    var mediaMode by remember { mutableStateOf("photo") }
    val videoSavable = videoGroups.sumOf { VideoDuplicatePolicy.savableBytes(it) }

    val byKey = remember(images) { images.associateBy { it.key } }
    val pairs = remember(groups, removedKeys, handledKeys, skipIds, keepPairIds, byKey) {
        groups.orEmpty()
            .filterNot { it.id in skipIds }
            .flatMap { group ->
                val alive = group.images.filterNot { it.key in removedKeys }
                SimilarPairPolicy.pairKeys(alive.map { it.toDupMember() })
                    .filterNot { (keepKey, candidateKey) ->
                        candidateKey in handledKeys ||
                            DuplicateHandledStore.pairId(keepKey, candidateKey) in keepPairIds
                    }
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
    // r247：翻看游标——处理掉一组后游标停在原位（下一组滑进来），越界由 clamp 兜住。
    val current = if (pairs.isEmpty()) null else pairs[cursorIndex.coerceIn(0, pairs.lastIndex)]

    // 换一对就把共享变换复位，别把上一对的放大倍数/视口带过去。
    LaunchedEffect(current?.second?.key, current?.third?.key) { resetZoom() }
    // 列表缩短（处理掉一组/重新分组）时把游标夹回界内。
    LaunchedEffect(pairs.size) {
        if (cursorIndex > pairs.lastIndex) cursorIndex = pairs.lastIndex.coerceAtLeast(0)
    }

    fun deleteOne(victim: ImageFile, candidateKey: String) {
        onDeleteBatch(listOf(victim))
        removedKeys = removedKeys + victim.key
        handledKeys = handledKeys + candidateKey
        resetZoom()
        deletedThisSession += 1
        cumStats = statsStore.addCleaned(1, victim.size)
        feedback = "已把 ${deletedThisSession} 张移入回收站 · 可在底部撤销，或到回收站还原"
    }

    fun keepBoth() {
        val keep = current?.second ?: return
        val candidateKey = current?.third?.key ?: return
        handledKeys = handledKeys + candidateKey
        // r248：持久化「两张都保留」——重开 App 这对不再回来；恢复走已处理记录页。
        handledStore.add(DuplicateHandledStore.pairId(keep.key, candidateKey), DuplicateHandledStore.DECISION_KEEP)
        handledRecords = handledStore.load()
        resetZoom()
        feedback = "两张都保留"
    }

    fun skipGroup() {
        val groupId = current?.first ?: return
        // r248：持久化「跳过这组」——重开 App 整组不再回来；恢复走已处理记录页。
        handledStore.add(groupId, DuplicateHandledStore.DECISION_SKIP)
        handledRecords = handledStore.load()
        resetZoom()
        feedback = "已跳过这组"
    }

    Box(Modifier.fillMaxSize().background(colors.pageBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(colors.topBar)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = colors.textColor
                    )
                }
                Text(
                    text = "重复照片清理",
                    color = colors.textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
                if (groups != null) {
                    Text(
                        text = "${pairs.size} 对",
                        color = colors.secondaryText,
                        fontSize = LqFont.Caption,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }

            // r251：照片/视频查重模式切换（有视频才显示；判定口径不同，各自一池）。
            if (videos.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.topBar)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("photo" to "照片重复", "video" to "视频重复").forEach { (mode, label) ->
                        Text(
                            text = label,
                            color = if (mediaMode == mode) Color.White else colors.secondaryText,
                            fontSize = LqFont.Caption,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (mediaMode == mode) accentColor else colors.chipBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { mediaMode = mode }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (mediaMode == "video" && videoSavable > 0) {
                        Text(
                            text = "可释放 ${DuplicateInventory.formatBytes(videoSavable)}",
                            color = TabulaColors.SuccessGreen,
                            fontSize = LqFont.Caption
                        )
                    }
                }
            }

            // r243 顶部细条：不占图片高度、显示真实进度、算完自动隐藏。
            if (backfill.running && !HashBackfillPolicy.isComplete(backfill.done, backfill.total)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.topBar)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = HashBackfillPolicy.progressText(backfill.done, backfill.total),
                            color = colors.secondaryText,
                            fontSize = LqFont.Caption,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        if (!notifyGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Text(
                                text = "开启通知",
                                color = accentColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                    .padding(start = 8.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.divider)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(
                                    HashBackfillPolicy.progress(backfill.done, backfill.total)
                                        .coerceAtLeast(0.001f)
                                )
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accentColor)
                        )
                    }
                }
            }

            if (mediaMode == "video" && videos.isNotEmpty()) {
                VideoDuplicateGroups(
                    groups = videoGroups,
                    colors = colors,
                    accentColor = accentColor,
                    onDelete = { victim ->
                        onDeleteBatch(listOf(victim))
                        removedVideoKeys = removedVideoKeys + victim.key
                        feedback = "已把视频移入回收站"
                    }
                )
            } else when {
                groups == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                        Text(
                            text = "正在比对全库…",
                            color = colors.secondaryText,
                            fontSize = LqFont.Caption,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }

                current == null -> EmptyState(
                    textColor = colors.textColor,
                    secondaryTextColor = colors.secondaryText,
                    accentColor = accentColor,
                    onRescan = { scanTick++ },
                    handledCount = handledRecords.size,
                    onOpenHandled = { showHandled = true },
                    cumCount = cumStats.count,
                    cumBytes = cumStats.bytes,
                    recycleCount = recycleCount,
                    recycleBytes = recycleBytes
                )

                else -> {
                    val keep = current.second
                    val candidate = current.third

                    // ===== 上下双窗：固定各半高，共享同一份变换 =====
                    // r247：1× 水平滑切上/下一组（翻看，不处理当前组）。
                    fun switchGroup(dir: Int) {
                        cursorIndex = (cursorIndex + dir).coerceIn(0, pairs.lastIndex)
                        resetZoom()
                    }
                    ZoomWindow(
                        image = keep,
                        label = "上窗",
                        modifier = Modifier.weight(1f),
                        state = zoom,
                        colors = colors,
                        accentColor = accentColor,
                        onStateChange = { zoom = it },
                        onHint = { hintName = it },
                        onDelete = { deleteOne(keep, candidate.key) },
                        onFullScreen = { fullStartIndex = 0; fullOpen = true },
                        onSwipeHorizontal = { dir -> switchGroup(dir) }
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .requiredHeight(1.dp)
                            .background(colors.divider)
                    )
                    ZoomWindow(
                        image = candidate,
                        label = "下窗",
                        modifier = Modifier.weight(1f),
                        state = zoom,
                        colors = colors,
                        accentColor = accentColor,
                        onStateChange = { zoom = it },
                        onHint = { hintName = it },
                        onDelete = { deleteOne(candidate, candidate.key) },
                        onFullScreen = { fullStartIndex = 1; fullOpen = true },
                        onSwipeHorizontal = { dir -> switchGroup(dir) }
                    )

                    // r245：反馈区固定高度 —— 绿字出现/消失不再挤压两个窗口，页面不会往上跳。
                    // r248：右侧常驻「已处理 N」入口（M>0 才显示），点开已处理记录页。
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.topBar)
                            .requiredHeight(30.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (feedback.isNotEmpty()) {
                            Text(
                                text = feedback,
                                color = TabulaColors.SuccessGreen,
                                fontSize = LqFont.Caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (handledRecords.isNotEmpty()) {
                            Text(
                                text = "已处理 ${handledRecords.size}",
                                color = accentColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { showHandled = true }
                                    .padding(horizontal = 12.dp)
                            )
                        }
                    }

                    // r246：三颗胶囊均匀分布居中（SpaceEvenly，去掉左聚+撑开位），
                    // navigationBarsPadding 让按钮离开手势条；胶囊加大（Body 字号 + 更厚内边距）。
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.topBar)
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CapsuleAction("两张都保留", accentColor, colors.chipBg) { keepBoth() }
                        CapsuleAction("跳过这组", colors.secondaryText, colors.chipBg) { skipGroup() }
                        CapsuleAction("重新比对", accentColor, colors.chipBg) { scanTick++ }
                    }
                }
            }
        }

        // 只在上滑删除临界时浮出，常态零手势说明（图库查看器同款）。
        if (hintName != null) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 96.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TabulaColors.SuccessGreen)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "松手移入回收站 · $hintName",
                    color = Color.White,
                    fontSize = LqFont.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // r247：全屏改用全 App 统一查看器（r94 起唯一的 SwipeableViewerOverlay）——
    // 缩放/左右翻页/信息面板/上滑删除的提示与动画，和图库、相册完全同一套。
    // 删除沿用软删链路并标记该组已处理（与原 FullScreenCompare 的「删完即关」一致）。
    if (fullOpen && current != null) {
        val keep = current.second
        val candidate = current.third
        val pages = listOf(keep, candidate)
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = pages,
                initialIndex = fullStartIndex.coerceIn(0, pages.lastIndex)
            ),
            onDismiss = { fullOpen = false },
            onDeleteImage = { victim ->
                fullOpen = false
                deleteOne(victim, candidate.key)
            }
        )
    }

    // r248（方案 A）：已处理记录页——单个「重新处理」+「全部重置」，跳过/保留的反悔通道。
    if (showHandled) {
        HandledRecordsDialog(
            records = handledRecords,
            groups = groups.orEmpty(),
            byKey = byKey,
            colors = colors,
            accentColor = accentColor,
            onDismiss = { showHandled = false },
            onRestore = { id ->
                handledStore.remove(id)
                handledRecords = handledStore.load()
            },
            onResetAll = {
                handledStore.clear()
                handledRecords = emptyList()
                feedback = "已重置，所有组重新出现在队列里"
            }
        )
    }
}

/**
 * 一个可缩放窗口。两窗传入同一个 [state] 与同一个 [onStateChange]，
 * 所以任一窗里的 pinch / pan / 点击定位都会让另一窗同步。
 *
 * 手写 Initial pass（r181 经验）：垂直主导且过阈值才消费，避免与子层点击抢事件。
 */
@Composable
private fun ZoomWindow(
    image: ImageFile,
    label: String,
    modifier: Modifier,
    state: ZoomViewState,
    colors: PairColors,
    accentColor: Color,
    onStateChange: (ZoomViewState) -> Unit,
    onHint: (String?) -> Unit,
    onDelete: () -> Unit,
    onFullScreen: () -> Unit,
    /** r247：1× 水平主导滑 → -1 上一组 / +1 下一组（不处理当前组，只是翻看）。 */
    onSwipeHorizontal: (Int) -> Unit = {}
) {
    // pointerInput 的 key 只有 image.key；用 rememberUpdatedState 保证长生命周期的
    // 手势协程每次都读到最新的共享状态与回调，不会拿着首帧的旧 lambda。
    val stateRef = rememberUpdatedState(state)
    val changeRef = rememberUpdatedState(onStateChange)
    val hintRef = rememberUpdatedState(onHint)
    val deleteRef = rememberUpdatedState(onDelete)
    val swipeRef = rememberUpdatedState(onSwipeHorizontal)

    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(colors.windowBg)
            .pointerInput(image.key) {
                var lastTapAt = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    var live = stateRef.value
                    var lastDist = 0f
                    var lastCentroid: Offset? = null
                    var totalDrag = Offset.Zero
                    var moved = false
                    var pinched = false
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            val p1 = pressed[0].position
                            val p2 = pressed[1].position
                            val dist = (p1 - p2).getDistance()
                            val centroid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                            if (lastDist > 0f && dist > 0f) {
                                val nextScale = PairZoomPolicy.pinchScale(live.scale, dist / lastDist)
                                val d = lastCentroid?.let { centroid - it } ?: Offset.Zero
                                live = live.copy(
                                    scale = nextScale,
                                    panX = PairZoomPolicy.clampPan(live.panX + d.x, nextScale, w),
                                    panY = PairZoomPolicy.clampPan(live.panY + d.y, nextScale, h)
                                )
                                changeRef.value(live)
                            }
                            lastDist = dist
                            lastCentroid = centroid
                            pinched = true
                            moved = true
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            totalDrag += delta
                            if (totalDrag.getDistance() > PairZoomPolicy.TAP_SLOP_PX) moved = true
                            if (PairZoomPolicy.isZoomed(live.scale)) {
                                live = live.copy(
                                    panX = PairZoomPolicy.clampPan(live.panX + delta.x, live.scale, w),
                                    panY = PairZoomPolicy.clampPan(live.panY + delta.y, live.scale, h)
                                )
                                changeRef.value(live)
                                change.consume()
                            } else {
                                val armed = PairZoomPolicy.shouldDeleteOnSwipe(
                                    false, totalDrag.y, totalDrag.x
                                )
                                hintRef.value(if (armed) image.displayName else null)
                                // r247：1× 下水平主导过切换阈值也消费（切组手势，别让子层抢）。
                                if (abs(totalDrag.y) > 90f && abs(totalDrag.y) > abs(totalDrag.x) ||
                                    abs(totalDrag.x) > PairZoomPolicy.SWITCH_THRESHOLD_PX &&
                                    abs(totalDrag.x) > abs(totalDrag.y)
                                ) {
                                    change.consume()
                                }
                            }
                        }
                    }

                    when {
                        !pinched && !moved -> {
                            // 点一下：以该点为中心放大一档；300ms 内第二下＝复位。
                            val now = System.currentTimeMillis()
                            if (now - lastTapAt < PairZoomPolicy.DOUBLE_TAP_MS) {
                                live = ZoomViewState()
                                lastTapAt = 0L
                            } else {
                                val (cx, cy) = PairZoomPolicy.centerFromTap(
                                    down.position.x, down.position.y, w, h
                                )
                                live = live.copy(
                                    centerX = cx,
                                    centerY = cy,
                                    scale = PairZoomPolicy.tapStep(live.scale)
                                )
                                lastTapAt = now
                            }
                            changeRef.value(live)
                        }
                        !pinched && !PairZoomPolicy.isZoomed(live.scale) &&
                            PairZoomPolicy.shouldDeleteOnSwipe(false, totalDrag.y, totalDrag.x) -> {
                            deleteRef.value()
                        }
                        !pinched && !PairZoomPolicy.isZoomed(live.scale) -> {
                            // r247：非删除手势收尾时判定水平切组（删除分支先命中，互不抢）。
                            val dir = PairZoomPolicy.horizontalSwitch(
                                false, totalDrag.x, totalDrag.y
                            )
                            if (dir != 0) swipeRef.value(dir)
                        }
                    }
                    hintRef.value(null)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        coil.compose.AsyncImage(
            model = image.uri,
            contentDescription = image.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = state.scale
                    scaleY = state.scale
                    translationX = state.panX
                    translationY = state.panY
                    transformOrigin = TransformOrigin(state.centerX, state.centerY)
                }
        )

        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.infoBg.copy(alpha = 0.9f))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(text = label, color = colors.infoText, fontSize = LqFont.Micro)
        }

        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (PairZoomPolicy.isZoomed(state.scale)) {
                Text(
                    text = "${state.scale.toInt()}× · 复位",
                    color = accentColor,
                    fontSize = LqFont.Micro,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.infoBg.copy(alpha = 0.92f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onStateChange(ZoomViewState()) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Text(
                text = "全屏",
                color = accentColor,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.infoBg.copy(alpha = 0.92f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onFullScreen() }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        // r246：信息条叠在照片底部（文件名一行 + 一行标签），上方渐变阴影保证可读；
        // 文件名只显示一行（用户拍板），渐变底随之收窄。
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp)
        ) {
            Text(
                text = image.displayName,
                color = Color.White,
                fontSize = LqFont.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${image.folderLabel()}  |  ${image.actualWidth} × ${image.actualHeight}  |  " +
                    DuplicateInventory.formatBytes(image.size),
                color = Color(0xFFD1D1D6),
                fontSize = LqFont.Micro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 照片所在文件夹：优先相对路径，退回相册名，都没有就写「本机」。 */
private fun ImageFile.folderLabel(): String = relativePath.trimEnd('/').ifBlank {
    bucketDisplayName?.ifBlank { "本机" } ?: "本机"
}


/** r246：底部文字胶囊，与整理范围页 ScopeChip 同一套视觉（圆角 + 浅色底），加大到 Body 字号与厚内边距。 */
@Composable
private fun CapsuleAction(label: String, tint: Color, bg: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = tint,
        fontSize = LqFont.Body,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

/**
 * r251：视频重复组列表（v1 报告式——每组一行成员，逐个可删；不动双窗比对）。
 * 组卡：头「N 个视频 · 可释放 X」，成员行 = 首帧 + 名称/大小/时长 + 「移入回收站」。
 */
@Composable
private fun VideoDuplicateGroups(
    groups: List<List<ImageFile>>,
    colors: PairColors,
    accentColor: Color,
    onDelete: (ImageFile) -> Unit
) {
    if (groups.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "没有发现重复视频。当前口径：时长 + 分辨率 + 大小（±2%）一致的副本。",
                color = colors.secondaryText,
                fontSize = LqFont.Caption,
                textAlign = TextAlign.Center
            )
        }
        return
    }
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        groups.forEach { group ->
            val savable = VideoDuplicatePolicy.savableBytes(group)
            item(key = "vg-" + group.first().key) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.infoBg)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${group.size} 个视频 · 可释放 ${DuplicateInventory.formatBytes(savable)}",
                        color = colors.infoText,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    group.forEach { v ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VideoTileFrame(uri = v.uri, displayName = v.displayName)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp)
                            ) {
                                Text(
                                    text = v.displayName,
                                    color = colors.infoText,
                                    fontSize = LqFont.Caption,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dur = v.durationMillis ?: 0L
                                val mm = (dur / 60000L).toString()
                                val ss = ((dur % 60000L) / 1000L).toString().padStart(2, '0')
                                Text(
                                    text = "${DuplicateInventory.formatBytes(v.size)} · $mm:$ss · ${v.width}×${v.height}",
                                    color = colors.infoSecondary,
                                    fontSize = LqFont.Micro
                                )
                            }
                            Text(
                                text = "移入回收站",
                                color = Color(0xFFFF3B30),
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.chipBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onDelete(v) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    val keep = group.maxByOrNull { it.size }
                    Text(
                        text = "建议保留最大：${keep?.displayName ?: ""}",
                        color = colors.secondaryText,
                        fontSize = LqFont.Micro,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "删除走回收站，可还原。",
                        color = colors.secondaryText,
                        fontSize = LqFont.Micro
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}


/**
 * r248（方案 A）：已处理记录页——跳过/保留的组在这里反悔。
 * 每行：两张缩略图 + 决定徽标 + 时间 + 「重新处理」；页顶「全部重置」带确认；
 * 组已随照片变化消失的记录置灰（可单独清掉）。
 */
@Composable
private fun HandledRecordsDialog(
    records: List<DuplicateHandledStore.Entry>,
    groups: List<SimilarGroup>,
    byKey: Map<String, ImageFile>,
    colors: PairColors,
    accentColor: Color,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onResetAll: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }
    val timeFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.pageBg)
                .statusBarsPadding()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(colors.topBar)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = colors.textColor
                    )
                }
                Text(
                    text = "已处理记录",
                    color = colors.textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (records.isNotEmpty()) {
                    Text(
                        text = "全部重置",
                        color = accentColor,
                        fontSize = LqFont.Caption,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { confirmReset = true }
                            .padding(horizontal = 10.dp)
                    )
                }
            }

            if (records.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "没有已处理记录。",
                        color = colors.secondaryText,
                        fontSize = LqFont.Caption
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(records.asReversed(), key = { it.id }) { entry ->
                        val skipGroup = groups.firstOrNull { it.id == entry.id }
                        val pairKeys = if (entry.decision == DuplicateHandledStore.DECISION_KEEP) {
                            entry.id.removePrefix("pair:").split(">")
                        } else null
                        val thumbs = when {
                            skipGroup != null -> skipGroup.images.take(2).map { it.uri }
                            pairKeys != null && pairKeys.size == 2 ->
                                pairKeys.mapNotNull { byKey[it] }.take(2).map { it.uri }
                            else -> emptyList()
                        }
                        val resolvable = thumbs.size == 2
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.infoBg)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                thumbs.forEach { uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.windowBg)
                                    )
                                }
                                if (thumbs.isEmpty()) {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.windowBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "?",
                                            color = colors.secondaryText,
                                            fontSize = LqFont.Caption
                                        )
                                    }
                                }
                            }
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp)
                            ) {
                                Text(
                                    text = if (entry.decision == DuplicateHandledStore.DECISION_SKIP)
                                        "已跳过" else "已保留两张",
                                    color = if (resolvable) colors.infoText else colors.secondaryText,
                                    fontSize = LqFont.Caption,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (resolvable)
                                        timeFmt.format(java.util.Date(entry.atMillis)) +
                                            if (skipGroup != null) " · ${skipGroup.size} 张" else ""
                                    else "该组已随照片变化消失",
                                    color = colors.secondaryText,
                                    fontSize = LqFont.Micro
                                )
                            }
                            Text(
                                text = if (resolvable) "重新处理" else "清除记录",
                                color = accentColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.chipBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onRestore(entry.id) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmReset) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = colors.infoBg,
            title = {
                Text(text = "全部重置", color = colors.infoText, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "清空全部已处理记录？之前保留和跳过的组会重新出现在清理队列里。",
                    color = colors.infoSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onResetAll()
                }) {
                    Text(text = "重置", color = accentColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text(text = "取消", color = colors.secondaryText)
                }
            }
        )
    }
}

private fun ImageFile.toDupMember() = DupMember(
    key = key,
    sizeBytes = size,
    width = actualWidth,
    height = actualHeight,
    timeMillis = dateModified
)

@Composable
private fun EmptyState(
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onRescan: () -> Unit,
    handledCount: Int = 0,
    onOpenHandled: () -> Unit = {},
    cumCount: Long = 0L,
    cumBytes: Long = 0L,
    recycleCount: Int = 0,
    recycleBytes: Long = 0L
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "没有需要对比的照片了",
                color = textColor,
                fontSize = LqFont.Title,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "画面高度一致的照片才会成对出现；被压缩或转存过的副本，" +
                    "要等图像指纹算好后才能认出来。",
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "重新比对",
                color = accentColor,
                fontSize = LqFont.Callout,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onRescan
                )
            )
            if (handledCount > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "已处理 ${handledCount} 组 · 查看 / 恢复",
                    color = accentColor,
                    fontSize = LqFont.Caption,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenHandled
                    )
                )
            }
            // r249：清理战果——累计（全 App 软删链路）与回收站现存待释放，两行如实。
            Spacer(Modifier.height(14.dp))
            Text(
                text = "累计清理 ${cumCount} 张 · ${DuplicateInventory.formatBytes(cumBytes)}",
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
            Text(
                text = "回收站现存 ${recycleCount} 张 · 待释放 ${DuplicateInventory.formatBytes(recycleBytes)}",
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }
    }
}
