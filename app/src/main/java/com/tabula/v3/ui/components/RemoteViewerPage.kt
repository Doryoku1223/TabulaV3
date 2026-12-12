// task: viewer-split
package com.tabula.v3.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.components.MediaInfo
import com.tabula.v3.ui.components.MediaInfoPill
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqViewerTone
import kotlinx.coroutines.launch

/**
 * 统一查看器的远端页面：翻页、信息面板、视频控制栏与本地页一致。
 *
 * 图片三级加载：网格位图立刻顶上 → 文件头/整图缩略（1600，ARGB_8888）→ 原图硬封顶降采样（最长边 <= 3072）。
 * 预览帧复用网格已解出的位图；1600 两级按独立 targetPx 走 ThumbCache（与网格 RGB_565 小图不撞键），
 * 第三级 loadOriginalBitmap 用 sampleSizeForCap 把内存钉在 3072 量级（≈28MB），高分辨率原图不近全尺寸解码。
 * 远端页暂不支持双指缩放（手势移植是查看器统一的下一子步）。
 */
// task: viewer-split —— 从 SwipeableViewerOverlay.kt 原样搬出（含 3 个 pointerInput / graphicsLayer）。
// 形参顺序是历史顺序（ComposableParamOrder），旧文件里走 baseline；搬移后就地豁免。
@Suppress("ComposableParamOrder", "ParameterNaming")
@Composable
internal fun RemoteViewerPage(
    entry: RemoteViewerEntry,
    info: MediaInfo?,
    infoExpanded: Boolean,
    onToggleInfo: () -> Unit,
    onRequestFullscreen: () -> Unit,
    controlsReady: Boolean,
    sheetHeight: androidx.compose.ui.unit.Dp,
    onDismiss: () -> Unit,
    onZoomChanged: (Float) -> Unit = {},
    /** 加载出真实宽高比后回调（位图首帧 / Coil 成功 / 视频 prepare），Overlay 用它撑开 Pager 页面。 */
    onAspectResolved: (Float) -> Unit = {},
    /** r675：底部操作行高度；视频控制栏上移让开它。 */
    videoActionsInset: androidx.compose.ui.unit.Dp = 0.dp
) {
    val scope = rememberCoroutineScope()
    val isVideo = entry.isViewerVideo()
    var frame by remember(entry.key) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(entry.key) { mutableStateOf(false) }
    var failed by remember(entry.key) { mutableStateOf(false) }
    // 点「重试」时自增，触发重新拉图。
    var attempt by remember(entry.key) { mutableIntStateOf(0) }

    // 双指缩放 + 单指拖动：与本地页同一套手感（AnimatedStatus 与 clamp 逻辑同源）。
    val animatedScale = remember(entry.key) { Animatable(1f) }
    val animatedOffsetX = remember(entry.key) { Animatable(0f) }
    val animatedOffsetY = remember(entry.key) { Animatable(0f) }
    var zoomSize by remember(entry.key) { mutableStateOf(Size.Zero) }
    val currentScale = animatedScale.value
    val currentOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)

    val latestOnZoomChanged by androidx.compose.runtime.rememberUpdatedState(onZoomChanged)
    LaunchedEffect(currentScale) { latestOnZoomChanged(currentScale) }

    // r752：与本地页共用同一套钳制与归位（此前四份逐字相同的实现）
    fun clampRemote(offset: Offset, scale: Float, size: Size): Offset =
        ViewerZoomPolicy.clampOffset(offset, scale, size)

    fun animateRemoteToOriginal() {
        with(ViewerZoomPolicy) {
            scope.animateToOriginal(animatedScale, animatedOffsetX, animatedOffsetY)
        }
    }

    // 宽高比只报一次：拿到任何真实位图（预览/缩略/整图）的尺寸都够撑开页面。
    var aspectReported by remember(entry.key) { mutableStateOf(false) }
    fun reportAspect(b: Bitmap?) {
        if (!aspectReported && b != null && b.width > 0 && b.height > 0) {
            aspectReported = true
            onAspectResolved(b.width.toFloat() / b.height.toFloat())
        }
    }

    LaunchedEffect(entry.key, attempt) {
        if (isVideo) return@LaunchedEffect
        // 本机条目（手机独有）：Coil 自己加载 content URI，不走 WebDAV 三级管线。
        if (entry.localUri != null) return@LaunchedEffect
        val auth = entry.authHeader ?: ""
        val preview = entry.preview
        if (frame == null && preview != null) frame = preview
        reportAspect(frame)
        loading = true
        failed = false
        // r650（用户报障「点击大图会先出来上半部分，然后下半部分才出来，有点卡」）：
        // 原来先用 `prefixOnly = true` 只拉文件**头部**解一版 —— 那是给带 EXIF 内嵌缩略图的
        // JPEG 省流量的招；现在 NAS 上的很多是微信/截图转存、没有内嵌缩略图，头部解码出来
        // 就是**半张图**（上半部分有像素、下半部分空白），随后再拉整份替换，肉眼就是
        // 「先出上半、再补下半」。现在直接拉整份：有缓存缩略图就先顶住，没有就转加载态。
        val full = com.liangqing.photos.ui.loadImageThumbnail(
            entry.url, auth, 1600, prefixOnly = false, config = android.graphics.Bitmap.Config.ARGB_8888
        )
        if (full == null && frame == null) {
            // 整份都拉不到（连预览也没有），基本是连不上或文件没了 —— 直接给失败态。
            loading = false
            failed = true
            return@LaunchedEffect
        }
        full?.let { frame = it; reportAspect(it) }
        loading = false
        // 原图级：与网格管线解耦，拉全量硬封顶降采样到 3072（最长边 <= 3072，内存有界），只有比当前帧大才值得换。
        com.liangqing.photos.ui.loadOriginalBitmap(entry.url, auth, maxPx = 3072)?.let { original ->
            val current = frame
            val currentPx = current?.let { maxOf(it.width, it.height) } ?: 0
            if (maxOf(original.width, original.height) >= currentPx) frame = original
        }
    }

    // r529：内容未使用 constraints（缩放/拖动走 px 实测），改普通 Box 消 Unused 报。
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (isVideo) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                VideoPlayerSurface(
                    url = entry.localUri?.toString() ?: entry.url,
                    authHeader = if (entry.localUri != null) null else entry.authHeader,
                    onError = {},
                    modifier = Modifier.fillMaxSize(),
                    onRequestFullscreen = onRequestFullscreen,
                    trailing = {
                        MediaInfoPill(
                            info = info,
                            expanded = infoExpanded,
                            onToggle = onToggleInfo,
                            compact = true
                        )
                    },
                    autoHideMillis = 3000L,
                    showControls = controlsReady,
                    bottomInset = if (infoExpanded) sheetHeight else 0.dp,
                    controlsBottomInset = videoActionsInset,
                    onAspectRatio = { ratio -> if (!aspectReported) { aspectReported = true; onAspectResolved(ratio) } }
                )
                // r849：关闭按钮统一由最外层 VideoViewerTopBar 提供（与页码同一 44dp 横条），
                // 此处不再各写一份 —— 两处独立布局正是错位反复出现的根源。
            }
        } else {
            // 图片页统一容器：双指缩放（与本地页同一手感）、放大后单指拖动、
            // 双击在原比例/3x 之间切换、原比例单击退出。视频页不接（手势归控制栏）。
            Box(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { size -> zoomSize = Size(size.width.toFloat(), size.height.toFloat()) }
                    .graphicsLayer {
                        scaleX = currentScale
                        scaleY = currentScale
                        translationX = currentOffset.x
                        translationY = currentOffset.y
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedPointers = event.changes.filter { it.pressed }
                                if (pressedPointers.size >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    if (zoomChange != 1f || panChange != Offset.Zero) {
                                        val size = zoomSize
                                        val newScale = (animatedScale.value * zoomChange).coerceIn(1f, 8f)
                                        if (size.width > 0f && size.height > 0f) {
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            val scaleRatio = if (animatedScale.value == 0f) 1f else newScale / animatedScale.value
                                            val panMultiplier = animatedScale.value.coerceIn(1f, 8f)
                                            // r756：远端页这条手势的 key 是 Unit（永不重启），
                                            // 用组合期 currentOffset 会让双指拖动每帧都从 0 起算。
                                            val liveOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
                                            val newOffset = (liveOffset + Offset(panChange.x * panMultiplier, panChange.y * panMultiplier)) +
                                                (centroid - center) * (1 - scaleRatio)
                                            val clamped = clampRemote(newOffset, newScale, size)
                                            scope.launch {
                                                animatedScale.snapTo(newScale)
                                                if (newScale <= 1f) {
                                                    animatedOffsetX.snapTo(0f)
                                                    animatedOffsetY.snapTo(0f)
                                                } else {
                                                    animatedOffsetX.snapTo(clamped.x)
                                                    animatedOffsetY.snapTo(clamped.y)
                                                }
                                            }
                                        } else {
                                            scope.launch { animatedScale.snapTo(newScale) }
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(currentScale > 1.01f) {
                        if (currentScale > 1.01f) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (zoomSize.width > 0f && zoomSize.height > 0f) {
                                    val latestScale = animatedScale.value
                                    val latestOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
                                    val panMultiplier = latestScale.coerceIn(1f, 8f)
                                    val clamped = clampRemote(
                                        latestOffset + Offset(dragAmount.x * panMultiplier, dragAmount.y * panMultiplier),
                                        latestScale, zoomSize
                                    )
                                    scope.launch { animatedOffsetX.snapTo(clamped.x); animatedOffsetY.snapTo(clamped.y) }
                                }
                            }
                        }
                    }
                    .pointerInput(currentScale, infoExpanded) {
                        detectTapGestures(
                            onTap = {
                                // r480：抽屉展开时单击=关抽屉（iOS sheet 语义），不退查看器。
                                if (infoExpanded) {
                                    onToggleInfo()
                                } else if (animatedScale.targetValue > 1.05f) animateRemoteToOriginal() else onDismiss()
                            },
                            onDoubleTap = { tapOffset ->
                                // r756：与本地页同一处修正——读实时值，不要组合期快照。
                                val liveScale = animatedScale.targetValue
                                val target = ViewerZoomPolicy.nextDoubleTapScale(liveScale)
                                if (zoomSize.width <= 0f || zoomSize.height <= 0f) {
                                    animateRemoteToOriginal()
                                    return@detectTapGestures
                                }
                                if (target <= 1f) {
                                    animateRemoteToOriginal()
                                } else {
                                    val center = Offset(zoomSize.width / 2f, zoomSize.height / 2f)
                                    val scaleFrom = animatedScale.value.coerceAtLeast(0.01f)
                                    val scaleChange = target / scaleFrom
                                    val liveOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
                                    val newOffset = liveOffset + (tapOffset - center) * (1 - scaleChange)
                                    val clamped = clampRemote(newOffset, target, zoomSize)
                                    scope.launch {
                                        launch { animatedScale.animateTo(target, spring(dampingRatio = 0.8f, stiffness = 400f)) }
                                        launch { animatedOffsetX.animateTo(clamped.x, spring(dampingRatio = 0.8f, stiffness = 400f)) }
                                        launch { animatedOffsetY.animateTo(clamped.y, spring(dampingRatio = 0.8f, stiffness = 400f)) }
                                    }
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (entry.localUri != null) {
                    // 本机条目：Coil 直接加载 content URI（与相册页同一条加载路径）。
                    coil.compose.AsyncImage(
                        model = entry.localUri,
                        contentDescription = entry.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { state ->
                            val size = state.painter.intrinsicSize
                            if (size != androidx.compose.ui.geometry.Size.Unspecified &&
                                size.width > 0f && size.height > 0f
                            ) {
                                aspectReported = true
                                onAspectResolved(size.width / size.height)
                            }
                        }
                    )
                } else {
                    val bitmap = frame
                    when {
                        bitmap != null -> Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = entry.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        loading -> Text(
                            text = stringResource(R.string.svo_loading),
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = LqFont.Caption
                        )
                        failed -> androidx.compose.material3.TextButton(onClick = { attempt += 1 }) {
                            Text(
                                stringResource(R.string.svo_load_failed),
                                color = LqViewerTone.Danger,
                                fontSize = LqFont.Caption
                            )
                        }
                    }
                }
            }
        }
    }
}
