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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.liangqing.photos.hash.HashBackfillScheduler
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.data.cache.HashBackfillPolicy
import com.tabula.v3.data.cache.HashBackfillProgress
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.PairScrollPolicy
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
import kotlin.math.roundToInt

/**
 * r242：重复/相似清单改「固定显示框 + 同步卷动」的沉浸式对比。
 *
 * 用户 2026-11-06 拍板口径（含 20:33 排版否决与后续三次修正）：
 * ① 一个**固定显示框**，尺寸与位置永不动；框内「图A + 信息A + 1px 线 + 图B + 信息B」
 *    连成一条，手指上下滑时整条同步卷动 —— **只服务竖版照片，两张横图不卷动**
 *    （由 PairScrollPolicy 的纯几何自然得出：1.5W 装得下、2.67W 装不下）。
 * ② 两张图都 100% 满宽按原始比例完整渲染，不裁切、不压缩、不拉伸。
 * ③ 每张图下面各有两行信息：文件名 / 大小·分辨率·所在文件夹（不要 GPS 地名）。
 * ④ 点按进全屏大图：左右滑切换两张、上滑删除；并排态也能上滑删 ——
 *    可卷动时必须滚到底再超滚（护栏），不可卷动时上滑直接删。绿条写明将删的文件名。
 * ⑤ 常态零手势说明；每次只软删 1 张，撤销条由 MainActivity 的全局 UndoSnackbar 提供。
 *
 * 判定仍只有引擎那一份，页面不自己算相似度；删除只走调用方注入的软删链路
 * （回收站可还原、当场可撤销），不在这里长出第二种删除语义。视频依旧不参与。
 */
@Composable
fun DuplicateListScreen(
    images: List<ImageFile>,
    onBack: () -> Unit,
    onDeleteBatch: (List<ImageFile>) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val textColor = if (LocalIsDarkTheme.current) Color.White else Color.Black
    val accentColor = Color(0xFF007AFF)
    val secondaryTextColor = Color(0xFF8E8E93)
    val topBarColor = if (LocalIsDarkTheme.current) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)

    // null = 还没算完。只在「首次拿到图库」和手动重新比对时算；
    // 每删 1 张都用本地摘除，不再触发全库重新聚类。
    var groups by remember { mutableStateOf<List<SimilarGroup>?>(null) }
    var removedKeys by remember { mutableStateOf(setOf<String>()) }
    var handledKeys by remember { mutableStateOf(setOf<String>()) }
    var skippedGroupIds by remember { mutableStateOf(setOf<String>()) }
    var scanTick by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var scrollY by remember { mutableFloatStateOf(0f) }
    var hintName by remember { mutableStateOf<String?>(null) }
    var fullOpen by remember { mutableStateOf(false) }
    var fullStartIndex by remember { mutableIntStateOf(0) }

    // r243：后台补算进度（Worker 写、页面每秒读一次），顶部细条据此显示，算完自动消失。
    val backfillStore = remember { HashBackfillProgress(context) }
    val backfill by produceState(initialValue = backfillStore.snapshot(), key1 = Unit) {
        while (isActive) {
            value = backfillStore.snapshot()
            delay(1000L)
        }
    }

    // 用户拍板「算完发系统通知」：真机实测 POST_NOTIFICATIONS 默认未授权，
    // 复用 r200 NasSyncScreen 同款运行时申请；拒绝也不拦补算，Worker 里 canNotify 再判一次。
    var notifyGranted by remember { mutableStateOf(NasNotifier.canNotify(context)) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { notifyGranted = NasNotifier.canNotify(context) }

    // r243「进页增量」：新拍的照片在这里补排一次；Worker 自己核 pending，
    // 全部算完时只查一次 MediaStore 就安静返回，不会重复解码。
    LaunchedEffect(Unit) { HashBackfillScheduler.enqueueIfNeeded(context) }

    LaunchedEffect(images.isNotEmpty(), scanTick) {
        if (images.isEmpty()) return@LaunchedEffect
        groups = SimilarGroupDetector(context, ImageHashCache.getInstance(context))
            .detectSimilarGroups(images)
        removedKeys = emptySet()
        handledKeys = emptySet()
        skippedGroupIds = emptySet()
        feedback = ""
        scrollY = 0f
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

    // 换一对就把卷动归零，别让上一对的偏移量带过去。
    LaunchedEffect(current?.second?.key, current?.third?.key) { scrollY = 0f }

    fun deleteOne(victim: ImageFile, candidateKey: String) {
        onDeleteBatch(listOf(victim))
        removedKeys = removedKeys + victim.key
        handledKeys = handledKeys + candidateKey
        scrollY = 0f
        hintName = null
        feedback = "已把 1 张移入回收站 · 可在底部撤销，或到回收站还原"
    }

    fun keepBoth() {
        val candidateKey = current?.third?.key ?: return
        handledKeys = handledKeys + candidateKey
        scrollY = 0f
        feedback = "两张都保留"
    }

    fun skipGroup() {
        val groupId = current?.first ?: return
        skippedGroupIds = skippedGroupIds + groupId
        scrollY = 0f
        feedback = "已跳过这组"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // 顶栏：固定在框外，永远不随卷动移动。
        Box(
            Modifier
                .fillMaxWidth()
                .background(topBarColor)
                .padding(horizontal = 16.dp, vertical = 10.dp)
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
            if (groups != null) {
                Text(
                    text = "${pairs.size} 对",
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // r243 用户拍板的「A 顶部细条」：不占图片高度、显示真实进度、算完自动隐藏。
        // 后台在跑但还没算完时才出现；没权限/空库时 Worker 会 fail()，这里不显示。
        if (backfill.running && !HashBackfillPolicy.isComplete(backfill.done, backfill.total)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(topBarColor)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = HashBackfillPolicy.progressText(backfill.done, backfill.total),
                        color = secondaryTextColor,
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
                        .background(if (LocalIsDarkTheme.current) Color(0xFF3A3A3C) else Color(0xFFE5E5EA))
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
                val keep = current.second
                val candidate = current.third

                // ===== 固定显示框：尺寸与位置由 weight 决定，永不随内容变化 =====
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black)
                        // r242 实测修正：Box 默认不裁剪子内容，卷动时整条内容会画到框外
                        // 把顶栏盖住。裁到框内后，顶栏/底部细条才真的「框不动」。
                        .clipToBounds()
                ) {
                    val widthPx = with(density) { maxWidth.toPx() }
                    val viewportPx = with(density) { maxHeight.toPx() }
                    val hKeep = PairScrollPolicy.fullWidthHeight(
                        widthPx, keep.actualWidth, keep.actualHeight
                    )
                    val hCandidate = PairScrollPolicy.fullWidthHeight(
                        widthPx, candidate.actualWidth, candidate.actualHeight
                    )
                    val infoPx = with(density) { 40.dp.toPx() }
                    val dividerPx = with(density) { 1.dp.toPx() }
                    val contentPx = PairScrollPolicy.contentHeight(
                        hKeep, hCandidate, infoPx, dividerPx
                    )
                    val scrollable = PairScrollPolicy.needsScroll(contentPx, viewportPx)
                    val maxScroll = PairScrollPolicy.maxScroll(contentPx, viewportPx)
                    val firstBlockPx = hKeep + infoPx + dividerPx / 2f
                    val keepHeightDp = with(density) { hKeep.toDp() }
                    val candidateHeightDp = with(density) { hCandidate.toDp() }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(
                                contentPx, viewportPx, scrollable, maxScroll,
                                firstBlockPx, keep.key, candidate.key
                            ) {
                                // 手写 Initial pass：垂直主导且过半阈值才消费，
                                // 否则把事件留给图片的点击（r181 视频手势同款写法）。
                                awaitEachGesture {
                                    awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    val baseY = scrollY
                                    val startedAtBottom = scrollable && baseY <= -maxScroll + 1f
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
                                        if (scrollable) {
                                            scrollY = PairScrollPolicy.clampScroll(
                                                baseY + totalY, contentPx, viewportPx
                                            )
                                        }
                                        val armed = PairScrollPolicy.shouldDelete(
                                            scrollable, startedAtBottom, totalY, totalX
                                        )
                                        hintName = if (armed) {
                                            val idx = PairScrollPolicy.focusIndex(
                                                scrollY, firstBlockPx, viewportPx
                                            )
                                            (if (idx == 0) keep else candidate).displayName
                                        } else {
                                            null
                                        }
                                        if (abs(totalY) > 90f && abs(totalY) > abs(totalX)) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                    val armed = PairScrollPolicy.shouldDelete(
                                        scrollable, startedAtBottom, totalY, totalX
                                    )
                                    if (armed) {
                                        val idx = PairScrollPolicy.focusIndex(
                                            scrollY, firstBlockPx, viewportPx
                                        )
                                        deleteOne(
                                            if (idx == 0) keep else candidate,
                                            candidate.key
                                        )
                                    }
                                    hintName = null
                                }
                            }
                    ) {
                        // 框内唯一会动的东西：整条内容同步卷动。
                        Column(
                            Modifier
                                .fillMaxWidth()
                                // r242 实测修正：Column 在「固定框」里拿到的是有界高度约束，
                                // 第二张图的 Modifier.height() 默认服从父约束上限，会被钳成
                                // 「剩余高度」317px，看起来像一条不满宽的窄图。unbounded 测量 +
                                // 子组件 requiredHeight 才能让两张都拿到完整满宽高度，超出的
                                // 部分由固定框裁掉，靠 offset 卷动查看。
                                .wrapContentHeight(unbounded = true, align = Alignment.Top)
                                .offset { IntOffset(0, scrollY.roundToInt()) }
                        ) {
                            PhotoBlock(keep, keepHeightDp) {
                                fullStartIndex = 0
                                fullOpen = true
                            }
                            PairInfoBar(keep)
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .requiredHeight(1.dp)
                                    .background(Color(0xFF333333))
                            )
                            PhotoBlock(candidate, candidateHeightDp) {
                                fullStartIndex = 1
                                fullOpen = true
                            }
                            PairInfoBar(candidate)
                        }

                        // 只在上滑删除临界时浮出，常态零手势说明（图库查看器同款）。
                        if (hintName != null) {
                            Box(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 12.dp)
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

                // 底部细条：固定在框外，收起三个辅助动作，不占图片高度。
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(topBarColor)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomTextAction("两张都保留", accentColor) { keepBoth() }
                    Spacer(Modifier.weight(1f))
                    BottomTextAction("跳过这组", secondaryTextColor) { skipGroup() }
                    Spacer(Modifier.weight(1f))
                    BottomTextAction("重新比对", accentColor) { scanTick++ }
                }
                if (feedback.isNotEmpty()) {
                    Text(
                        text = feedback,
                        color = TabulaColors.SuccessGreen,
                        fontSize = LqFont.Caption,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(topBarColor)
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 8.dp)
                    )
                }
            }
        }
    }

    // ===== 全屏大图：左右滑切换两张、上滑删除，复用 ViewerSwipePolicy 阈值 =====
    if (fullOpen && current != null) {
        val keep = current.second
        val candidate = current.third
        FullScreenCompare(
            pages = listOf(keep, candidate),
            startIndex = fullStartIndex,
            onDismiss = { fullOpen = false },
            onDelete = { victim ->
                fullOpen = false
                deleteOne(victim, candidate.key)
            }
        )
    }
}

/** 满宽等比的一张照片：容器高度 = 满宽高度，Fit 保证完整显示、不裁切不拉伸。 */
@Composable
private fun PhotoBlock(image: ImageFile, heightDp: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .requiredHeight(heightDp)
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        coil.compose.AsyncImage(
            model = image.uri,
            contentDescription = image.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** 每张图下面各自的两行信息：文件名 / 大小·分辨率·所在文件夹（不做 GPS 地名）。 */
@Composable
private fun PairInfoBar(image: ImageFile) {
    val folder = image.relativePath.trimEnd('/').ifBlank {
        image.bucketDisplayName?.ifBlank { "本机" } ?: "本机"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF111111))
            .requiredHeight(40.dp)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = image.displayName,
            color = Color.White,
            fontSize = LqFont.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${DuplicateInventory.formatBytes(image.size)} · " +
                "${image.actualWidth} × ${image.actualHeight} · $folder",
            color = Color(0xFF9A9A9F),
            fontSize = LqFont.Micro,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BottomTextAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        fontSize = LqFont.Caption,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/** 点开后的全屏对比：pager 左右翻页 + 上滑删除（复用查看器阈值与绿条样式）。 */
@Composable
private fun FullScreenCompare(
    pages: List<ImageFile>,
    startIndex: Int,
    onDismiss: () -> Unit,
    onDelete: (ImageFile) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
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
                                hintName = if (
                                    totalY < -90f && abs(totalY) > abs(totalX)
                                ) {
                                    pages[pagerState.currentPage].displayName
                                } else {
                                    null
                                }
                                // 只在垂直主导且过半阈值时消费，横向滑动仍交给 pager。
                                if (hintName != null) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                            val armed = totalY < 0f &&
                                ViewerSwipePolicy.shouldAct(totalY, totalX)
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
                    color = Color.White,
                    fontSize = LqFont.Caption
                )
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                PairInfoBar(pages[pagerState.currentPage])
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
    // 分辨率一律取「旋转后」的实际宽高，与引擎判定和满宽高度计算同一份口径。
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
