package com.tabula.v3.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.liangqing.photos.hash.HashBackfillScheduler
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.data.cache.HashBackfillPolicy
import com.tabula.v3.data.cache.HashBackfillProgress
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.PairZoomPolicy
import com.tabula.v3.data.repository.DupGroup
import com.tabula.v3.data.repository.DupMember
import com.tabula.v3.data.repository.DuplicateInventory
import com.tabula.v3.data.repository.SimilarGroup
import com.tabula.v3.data.repository.SimilarGroupDetector
import com.tabula.v3.data.repository.SimilarPairPolicy
import com.tabula.v3.ui.components.ViewerSwipePolicy
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import kotlinx.coroutines.delay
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
    onDeleteBatch: (List<ImageFile>) -> Unit
) {
    val context = LocalContext.current
    val colors = rememberPairColors()
    val accentColor = Color(0xFF007AFF)

    var groups by remember { mutableStateOf<List<SimilarGroup>?>(null) }
    var removedKeys by remember { mutableStateOf(setOf<String>()) }
    var handledKeys by remember { mutableStateOf(setOf<String>()) }
    var skippedGroupIds by remember { mutableStateOf(setOf<String>()) }
    var scanTick by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    /** r245：本轮累计删了几张。用户反馈「删多张都是 1」，所以反馈里写累计数。 */
    var deletedThisSession by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf(ZoomViewState()) }
    var hintName by remember { mutableStateOf<String?>(null) }
    var fullOpen by remember { mutableStateOf(false) }
    var fullStartIndex by remember { mutableIntStateOf(0) }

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
        skippedGroupIds = emptySet()
        feedback = ""
        deletedThisSession = 0
        resetZoom()
    }

    val byKey = remember(images) { images.associateBy { it.key } }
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

    // 换一对就把共享变换复位，别把上一对的放大倍数/视口带过去。
    LaunchedEffect(current?.second?.key, current?.third?.key) { resetZoom() }

    fun deleteOne(victim: ImageFile, candidateKey: String) {
        onDeleteBatch(listOf(victim))
        removedKeys = removedKeys + victim.key
        handledKeys = handledKeys + candidateKey
        resetZoom()
        deletedThisSession += 1
        feedback = "已把 ${deletedThisSession} 张移入回收站 · 可在底部撤销，或到回收站还原"
    }

    fun keepBoth() {
        val candidateKey = current?.third?.key ?: return
        handledKeys = handledKeys + candidateKey
        resetZoom()
        feedback = "两张都保留"
    }

    fun skipGroup() {
        val groupId = current?.first ?: return
        skippedGroupIds = skippedGroupIds + groupId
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

            when {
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
                    onRescan = { scanTick++ }
                )

                else -> {
                    val keep = current.second
                    val candidate = current.third

                    // ===== 上下双窗：固定各半高，共享同一份变换 =====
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
                        onFullScreen = { fullStartIndex = 0; fullOpen = true }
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
                        onFullScreen = { fullStartIndex = 1; fullOpen = true }
                    )

                    // r245：反馈区固定高度 —— 绿字出现/消失不再挤压两个窗口，页面不会往上跳。
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.topBar)
                            .requiredHeight(30.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (feedback.isNotEmpty()) {
                            Text(
                                text = feedback,
                                color = TabulaColors.SuccessGreen,
                                fontSize = LqFont.Caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp)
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

    if (fullOpen && current != null) {
        val keep = current.second
        val candidate = current.third
        FullScreenCompare(
            pages = listOf(keep, candidate),
            startIndex = fullStartIndex,
            colors = colors,
            onDismiss = { fullOpen = false },
            onDelete = { victim ->
                fullOpen = false
                deleteOne(victim, candidate.key)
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
    onFullScreen: () -> Unit
) {
    // pointerInput 的 key 只有 image.key；用 rememberUpdatedState 保证长生命周期的
    // 手势协程每次都读到最新的共享状态与回调，不会拿着首帧的旧 lambda。
    val stateRef = rememberUpdatedState(state)
    val changeRef = rememberUpdatedState(onStateChange)
    val hintRef = rememberUpdatedState(onHint)
    val deleteRef = rememberUpdatedState(onDelete)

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
                                if (abs(totalDrag.y) > 90f && abs(totalDrag.y) > abs(totalDrag.x)) {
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

/** 全屏态底部的两行信息（与双窗信息条同一套排版：文件名一行 + 一行标签）。 */
@Composable
private fun PairInfoBar(image: ImageFile, colors: PairColors) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.infoBg)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = image.displayName,
            color = colors.infoText,
            fontSize = LqFont.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${image.folderLabel()}  |  ${image.actualWidth} × ${image.actualHeight}  |  " +
                DuplicateInventory.formatBytes(image.size),
            color = colors.infoSecondary,
            fontSize = LqFont.Micro,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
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

/** 全屏大图：左右滑切换两张、上滑删除；底色跟随主题，不再是纯黑。 */
@Composable
private fun FullScreenCompare(
    pages: List<ImageFile>,
    startIndex: Int,
    colors: PairColors,
    onDismiss: () -> Unit,
    onDelete: (ImageFile) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(colors.windowBg)) {
            val pagerState = rememberPagerState(initialPage = startIndex) { pages.size }
            var hintName by remember { mutableStateOf<String?>(null) }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pages.size) {
                        awaitEachGesture {
                            awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var totalY = 0f
                            var totalX = 0f
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (!event.changes.any { it.pressed }) break
                                var dy = 0f
                                var dx = 0f
                                event.changes.forEach {
                                    dy += it.positionChange().y
                                    dx += it.positionChange().x
                                }
                                totalY += dy
                                totalX += dx
                                hintName = if (totalY < -90f && abs(totalY) > abs(totalX)) {
                                    pages[pagerState.currentPage].displayName
                                } else {
                                    null
                                }
                                if (hintName != null) event.changes.forEach { it.consume() }
                            }
                            val armed = totalY < 0f && ViewerSwipePolicy.shouldAct(totalY, totalX)
                            hintName = null
                            if (armed) onDelete(pages[pagerState.currentPage])
                        }
                    }
            ) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    coil.compose.AsyncImage(
                        model = pages[page].uri,
                        contentDescription = pages[page].displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "完成",
                    color = Color(0xFF0A84FF),
                    fontSize = LqFont.Callout,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${pagerState.currentPage + 1} / ${pages.size}",
                    color = colors.textColor,
                    fontSize = LqFont.Caption
                )
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                PairInfoBar(pages[pagerState.currentPage], colors)
            }

            if (hintName != null) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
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
    onRescan: () -> Unit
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
        }
    }
}
