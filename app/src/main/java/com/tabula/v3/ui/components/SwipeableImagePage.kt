// task: viewer-split
package com.tabula.v3.ui.components

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.components.MediaInfo
import com.tabula.v3.ui.components.MediaInfoPill
import com.tabula.v3.ui.util.rememberImageFeatures
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 可滑动查看器的单个图片页面
 * 使用 BoxWithConstraints 计算图片实际显示尺寸，确保缩放和拖动逻辑正确
 * 
 * 手势功能：
 * 1. 双指缩放：流畅丝滑，支持缩放到最大后再缩小回原比例
 * 2. 单击：原比例时退出大图；放大时先动画恢复原比例，再次单击才退出
 * 3. 双击：在原比例和放大之间切换
 * 4. 长按：HDR对比/Live Photo播放，松手后不退出
 * 5. 单指拖拽：放大后支持拖动查看
 * 6. 左右滑动：原比例下支持切换上/下一张
 */
// task: viewer-split —— 从 SwipeableViewerOverlay.kt 原样搬出（含 3 个 pointerInput / graphicsLayer）。
// 形参名沿用 Compose 回调惯例（on*），detekt ParameterNaming 在旧文件里走 baseline；
// 搬移后 baseline 的「文件$函数」键失效，就地豁免。
@Suppress("ParameterNaming")
@Composable
internal fun SwipeableImagePage(
    image: ImageFile,
    imageLoader: coil.ImageLoader,
    showHdr: Boolean,
    showMotionPhoto: Boolean,
    playMotionSound: Boolean,
    motionSoundVolume: Int,
    onDismiss: () -> Unit,
    window: android.view.Window?,
    originalColorMode: Int,
    onZoomChanged: (Float) -> Unit = {},
    onMultiTouchChanged: (Boolean) -> Unit = {},
    info: MediaInfo? = null,
    infoExpanded: Boolean = false,
    onToggleInfo: () -> Unit = {},
    onRequestFullscreen: () -> Unit = {},
    /** 入场动画是否结束；结束前不渲染视频控制栏，避免它先浮在还没铺满的画面上。 */
    controlsReady: Boolean = true,
    /** 详情抽屉高度；>0 时视频块上移，抽屉不遮视频。 */
    sheetHeight: androidx.compose.ui.unit.Dp = 0.dp,
    /** r675：底部操作行高度；视频控制栏浮在画面底部并上移让开它。 */
    videoActionsInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** r747：宽高未知时把解码出的真实宽高比回报给上层（上层据此定容器尺寸）。 */
    onAspectResolved: (Float) -> Unit = {},
    /**
     * r873：长按图片时「看文字」。**只在长按没被动态照片/HDR 占用时才回调**（分流见下方的
     * LaunchedEffect）。传 null 表示这张图没有 OCR 结果，长按维持原行为。
     */
    onRequestOcr: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // 使用 Animatable 实现丝滑的缩放和位移动画
    val animatedScale = remember { Animatable(1f) }
    val animatedOffsetX = remember { Animatable(0f) }
    val animatedOffsetY = remember { Animatable(0f) }
    
    var zoomSize by remember { mutableStateOf(Size.Zero) }
    var lastTransformTime by remember { mutableLongStateOf(0L) }

    val minScale = 1f
    val maxScale = 8f
    
    // 当前缩放值（用于判断状态）
    val currentScale = animatedScale.value
    val currentOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
    
    // 当缩放变化时通知父组件（r546：回调取最新一份，避免停留在首次组合的 lambda）
    val latestOnZoomChanged by androidx.compose.runtime.rememberUpdatedState(onZoomChanged)
    LaunchedEffect(currentScale) {
        latestOnZoomChanged(currentScale)
    }

    // r747：宽高未知时按解码结果反推比例（竖图不再被塞进 1:1 的框里）
    var resolvedRatio by remember(image.key) { mutableStateOf<Float?>(null) }

    // HDR / Live Photo 功能
    val features = rememberImageFeatures(
        image = image,
        enableHdr = showHdr,
        enableMotion = showMotionPhoto
    )
    val isHdr = showHdr && (features?.isHdr == true)
    val motionInfo = if (showMotionPhoto) features?.motionPhotoInfo else null
    var isHdrComparePressed by remember { mutableStateOf(false) }
    var isLivePressed by remember { mutableStateOf(false) }
    // r277 方案 B：点左上角 LIVE 胶囊 = 播放一次实况（与长按同一链路）。tick 驱动自动收尾。
    var liveTapTick by remember { mutableIntStateOf(0) }
    // r354（B13）：点按后先等 onPrepared 再变黄 / 起收尾计时；长按路径不碰这两个状态。
    var livePreparing by remember { mutableStateOf(false) }
    var livePreparedDurationMs by remember { mutableIntStateOf(-1) }
    var isPressing by remember { mutableStateOf(false) }
    var wasLongPressing by remember { mutableStateOf(false) }
    /**
     * r947：长按只是「武装」，真正的弹层等抬手（见 `onPress`）。
     *
     * 原实现是按下 80ms 就在下面那个 `LaunchedEffect` 里直接 `onRequestOcr.invoke()`，
     * 于是用户报的两个毛病：
     *  ① 任何超过 80ms 的**轻点**都会把「图里的文字」弹出来（80ms 远低于系统长按阈值）；
     *  ② 浮层是在**手势进行中**进树的 —— 这次手势的 hit path 里没有它，
     *     它自己的 `pointerInput` 与 `verticalScroll` 都收不到 down，
     *     表现就是「长按弹出文字后，第一次下滑划不动，第二次才行」。
     */
    var ocrArmedByLongPress by remember { mutableStateOf(false) }
    // 手势块只创建一次（pointerInput 的 key 不含 onRequestOcr，它又每次重组都是新 lambda），
    // 直接捕获会永远拿到首帧那个 null ⇒ 用 rememberUpdatedState 读实时值。
    val currentOnRequestOcr = androidx.compose.runtime.rememberUpdatedState(onRequestOcr)
    val pressDelayMs = 80L

    // 高清图加载状态
    var shouldLoadUltraHd by remember { mutableStateOf(false) }
    
    val thumbnailCacheKey = remember(image.id) { "album_grid_${image.id}" }

    LaunchedEffect(currentScale) {
        if (currentScale > 1.5f && !shouldLoadUltraHd) {
            shouldLoadUltraHd = true
        }
    }

    // r752：钳制与归位与远端页同源（ViewerZoomPolicy），不再各写一份。
    fun clampOffset(offset: Offset, scale: Float, size: Size): Offset =
        ViewerZoomPolicy.clampOffset(offset, scale, size)

    fun animateToOriginalScale() {
        with(ViewerZoomPolicy) {
            scope.animateToOriginal(animatedScale, animatedOffsetX, animatedOffsetY)
        }
    }

    LaunchedEffect(isPressing, isHdr, motionInfo) {
        if (!isPressing) {
            isHdrComparePressed = false
            isLivePressed = false
            return@LaunchedEffect
        }
        delay(pressDelayMs)
        if (isPressing) {
            // 优先级：Live Photo > HDR 对比
            // 如果图片同时有 HDR 和 Live Photo，长按只播放 Live Photo
            if (motionInfo != null) {
                isLivePressed = true
                // 不触发 HDR 对比，保持 HDR 效果显示
            } else if (isHdr) {
                // 只有纯 HDR 图片（没有 Live Photo）才触发对比模式
                isHdrComparePressed = true
            }
            // r947：OCR 不再在这里弹（原来按下 80ms 就 invoke）。两个原因：
            //  · 80ms 不是长按，轻点也会误触；
            //  · 浮层在手势进行中进树 ⇒ 收不到当次 down，第一次下滑划不动。
            // 现在由 onLongPress 武装、onPress 在 tryAwaitRelease() 之后调用。
        }
    }

    // r354（B13，spec 352）：原来从「点击」起算固定 2500ms，但解码器约 1.87s 才
    // onPrepared ⇒ 可见播放窗口 <0.2s，用户看到的就是「1–2s 就中断」。
    // 改成：点按先进入「准备中」，等 onPrepared 回报时长后按
    // LivePlaybackTiming.autoStopDelayMs(duration) 从 prepared 起算收尾（至少播完一遍）。
    // 长按路径（isPressing → isLivePressed）不设 livePreparing，行为完全不变。
    LaunchedEffect(liveTapTick) {
        if (liveTapTick == 0) return@LaunchedEffect
        livePreparing = true
        livePreparedDurationMs = -1
        isLivePressed = true
        // 保底：8s 内没 prepared（解码失败 / 格式不支持 / 错误没回）也要收回静态图。
        kotlinx.coroutines.delay(8000)
        if (livePreparing) {
            livePreparing = false
            isLivePressed = false
        }
    }

    LaunchedEffect(liveTapTick, livePreparedDurationMs) {
        if (liveTapTick == 0 || livePreparedDurationMs < 0) return@LaunchedEffect
        kotlinx.coroutines.delay(LivePlaybackTiming.autoStopDelayMs(livePreparedDurationMs))
        if (!livePreparing && !isPressing) {
            isLivePressed = false
        }
    }

    val desiredColorMode = when {
        isHdr && !isHdrComparePressed -> ActivityInfo.COLOR_MODE_HDR
        isHdr && isHdrComparePressed -> ActivityInfo.COLOR_MODE_DEFAULT
        else -> originalColorMode
    }

    LaunchedEffect(desiredColorMode, window) {
        if (window != null) {
            window.colorMode = desiredColorMode
        }
    }

    // 使用 BoxWithConstraints 计算图片实际显示尺寸
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            // 双指缩放检测放在外层，让整个页面区域都能响应双指缩放
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    
                    do {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.filter { it.pressed }
                        
                        // 只在双指或更多手指时处理缩放
                        if (pressedPointers.size >= 2) {
                            onMultiTouchChanged(true)
                            
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                lastTransformTime = SystemClock.uptimeMillis()
                                
                                val size = zoomSize
                                val currentAnimScale = animatedScale.value
                                val currentAnimOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
                                val newScale = (currentAnimScale * zoomChange).coerceIn(minScale, maxScale)
                                
                                if (size.width > 0f && size.height > 0f) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val scaleRatio = if (currentAnimScale == 0f) 1f else newScale / currentAnimScale
                                    val panMultiplier = currentAnimScale.coerceIn(1f, maxScale)
                                    val adjustedPan = Offset(panChange.x * panMultiplier, panChange.y * panMultiplier)
                                    val newOffset = (currentAnimOffset + adjustedPan) + (centroid - center) * (1 - scaleRatio)
                                    val clampedOffset = clampOffset(newOffset, newScale, size)
                                    
                                    scope.launch {
                                        animatedScale.snapTo(newScale)
                                        if (newScale <= minScale) {
                                            animatedOffsetX.snapTo(0f)
                                            animatedOffsetY.snapTo(0f)
                                        } else {
                                            animatedOffsetX.snapTo(clampedOffset.x)
                                            animatedOffsetY.snapTo(clampedOffset.y)
                                        }
                                    }
                                } else {
                                    scope.launch {
                                        animatedScale.snapTo(newScale)
                                    }
                                }
                            }
                            
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    
                    onMultiTouchChanged(false)
                }
            }
            // 放大状态下的单指拖动也放在外层
            .pointerInput(currentScale > 1.01f) {
                if (currentScale > 1.01f) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        lastTransformTime = SystemClock.uptimeMillis()
                        if (zoomSize.width > 0f && zoomSize.height > 0f) {
                            val latestScale = animatedScale.value
                            val latestOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
                            val panMultiplier = latestScale.coerceIn(1f, maxScale)
                            val adjustedPan = Offset(dragAmount.x * panMultiplier, dragAmount.y * panMultiplier)
                            val newOffset = latestOffset + adjustedPan
                            val clampedOffset = clampOffset(newOffset, latestScale, zoomSize)
                            scope.launch {
                                animatedOffsetX.snapTo(clampedOffset.x)
                                animatedOffsetY.snapTo(clampedOffset.y)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 计算图片实际显示尺寸（保持宽高比）
        // r747：宽高未知（手机独有等只拿到 URI）时用解码出的真实比例，别再按 1:1。
        val aspectRatio = if (image.actualHeight > 0) {
            image.actualWidth.toFloat() / image.actualHeight
        } else {
            resolvedRatio ?: 1f
        }
        val containerRatio = maxWidth.value / maxHeight.value
        val (targetWidth, targetHeight) = if (aspectRatio > containerRatio) {
            maxWidth to (maxWidth / aspectRatio)
        } else {
            (maxHeight * aspectRatio) to maxHeight
        }

        // 高清图目标尺寸
        val hdTargetSize = run {
            val baseSize = maxOf(constraints.maxWidth, constraints.maxHeight).toFloat()
            val scaledSize = (baseSize * currentScale).toInt()
            val imageDim = maxOf(image.actualWidth, image.actualHeight)
            val maxAllowed = if (imageDim > 0) imageDim.coerceAtMost(4096) else 4096
            val targetDim = scaledSize.coerceIn(1, maxAllowed)
            coil.size.Size(targetDim, targetDim)
        }

        Box(
            modifier = Modifier
                // 视频页与外层同一条规则：整屏、不套缩放图层（SurfaceView 进带变换的图层会黑屏），
                // 画面 + 控制栏作为一块交给 VideoPlayerSurface 自己居中 —— 与牌堆点开大图一致。
                .then(if (image.isVideo) Modifier.fillMaxSize() else Modifier.size(targetWidth, targetHeight))
                .onSizeChanged { size ->
                    zoomSize = Size(size.width.toFloat(), size.height.toFloat())
                }
                .then(if (image.isVideo) Modifier else Modifier.graphicsLayer {
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = currentOffset.x
                    translationY = currentOffset.y
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                })
                // 单击/双击/长按只在图片区域有效（黑色区域点击不会退出）。
                // 视频交给播放器的控制栏处理，这里不接手势，否则一点就退出。
                .pointerInput(isHdr, motionInfo, image.isVideo, infoExpanded) {
                    if (!image.isVideo) detectTapGestures(
                        onTap = {
                            if (wasLongPressing) {
                                wasLongPressing = false
                                return@detectTapGestures
                            }
                            // r480：详情抽屉展开时，单击照片=关抽屉（iOS sheet 语义），
                            // 绝不退出查看器——之前照片页的单击退出直接把查看器带走，
                            // 覆盖层方案（Main/Initial pass tap 层）都抢不过这个叶子手势。
                            if (infoExpanded) {
                                onToggleInfo()
                                return@detectTapGestures
                            }
                            val timeSinceTransform = SystemClock.uptimeMillis() - lastTransformTime
                            if (timeSinceTransform > 300) {
                                val targetScale = animatedScale.targetValue
                                if (targetScale > 1.05f) {
                                    animateToOriginalScale()
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                        onLongPress = {
                            wasLongPressing = true
                            isPressing = true
                            // r947：优先级与 r873 一致 —— 实况 > HDR 对比 > 看文字；
                            // 这里只「武装」，不弹层（弹层必须等手指全抬起，见 onPress）。
                            ocrArmedByLongPress =
                                motionInfo == null && !isHdr && currentOnRequestOcr.value != null
                        },
                        onPress = {
                            isPressing = true
                            // r947：每次按下都清一次。长按之后 Compose 不会再回调 onTap，
                            // 旧写法把这个标志留到下一次点击，于是「长按看完文字后第一次点图没反应」。
                            // 放在按下时清，同一次手势内 HDR/实况/长按设置的 true 仍然有效。
                            wasLongPressing = false
                            tryAwaitRelease()
                            if (isHdrComparePressed || isLivePressed) {
                                wasLongPressing = true
                            }
                            // r947：抬手之后才开浮层 —— 下一次手势是全新的 down，
                            // hit path 完整，滚动/点「收起」都能正常拿到事件。
                            val openOcr = ocrArmedByLongPress
                            ocrArmedByLongPress = false
                            isPressing = false
                            if (openOcr) currentOnRequestOcr.value?.invoke()
                        },
                        onDoubleTap = { tapOffset ->
                            // r756：这里必须读 Animatable 的**实时**值。这个 pointerInput 的 key 不含
                            // 缩放值，lambda 只在首次组合捕获一次快照，双指缩放/双击放大之后
                            // 闭包里的 currentScale 永远是 1f ⇒ 第二次双击又算出 3x，用户看到的就是
                            // 「双击能放大，然后就缩不回去了」。改成读 targetValue（与 onTap 同口径），
                            // 目标倍率交给共享策略，别再让两页各写一份阈值。
                            val liveScale = animatedScale.targetValue
                            val targetScale = ViewerZoomPolicy.nextDoubleTapScale(liveScale, minScale = minScale)
                            if (zoomSize.width <= 0f || zoomSize.height <= 0f) {
                                scope.launch {
                                    animatedScale.animateTo(targetScale, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    animatedOffsetX.snapTo(0f)
                                    animatedOffsetY.snapTo(0f)
                                }
                                return@detectTapGestures
                            }
                            if (targetScale <= minScale) {
                                animateToOriginalScale()
                            } else {
                                val center = Offset(zoomSize.width / 2f, zoomSize.height / 2f)
                                // 位移/起始倍率同样取实时值，避免用首次组合的快照做插值。
                                val scaleFrom = animatedScale.value.coerceAtLeast(0.01f)
                                val scaleChange = targetScale / scaleFrom
                                val liveOffset = Offset(animatedOffsetX.value, animatedOffsetY.value)
                                val newOffset = (liveOffset + (tapOffset - center) * (1 - scaleChange))
                                val clampedOffset = clampOffset(newOffset, targetScale, zoomSize)
                                scope.launch {
                                    launch {
                                        animatedScale.animateTo(targetScale, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    }
                                    launch {
                                        animatedOffsetX.animateTo(clampedOffset.x, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    }
                                    launch {
                                        animatedOffsetY.animateTo(clampedOffset.y, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    }
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (image.isVideo) {
                // 视频：真正播放，控制栏独立在画面下方（不压画面）。
                Box(Modifier.fillMaxSize()) {
                    VideoPlayerSurface(
                        url = image.uri.toString(),
                        authHeader = null,
                        onError = {},
                        modifier = Modifier.fillMaxSize(),
                        // 与远端视频页对齐：全屏按钮两边都有（此前本地页独缺）。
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
                        controlsBottomInset = videoActionsInset
                    )
                    // r849（用户第二次报障「页码与关闭又错位」）：关闭按钮已统一到最外层的
                    // VideoViewerTopBar —— 与页码同一条 44dp 横条，不再靠"44dp 槽位 vs 页码 12+20"
                    // 的数值对齐（那次只是把差值调成了 0，改任一边内距就重新错开）。
                    // 单张视频的关闭按钮也由顶栏提供（顶栏按 pagerOnVideo 渲染，不看 totalCount）。
                }
            } else {
                // 底层：缩略图（立即可见）
                AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(image.uri)
                    .size(coil.size.Size(240, 240))
                    .precision(Precision.INEXACT)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .memoryCacheKey(thumbnailCacheKey)
                    .diskCacheKey(thumbnailCacheKey)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(false)
                    .allowHardware(false)
                    .build(),
                contentDescription = null,
                imageLoader = imageLoader,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // 上层：高清图片
            // 注意：只有在长按播放 Live Photo 时才渲染 MotionPhotoPlayer
            // 否则 TextureView 会覆盖底层的 HDR 图片，导致 HDR 效果消失
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(image.uri)
                        .size(hdTargetSize)
                        .precision(Precision.INEXACT)
                        .crossfade(200)
                        .bitmapConfig(Bitmap.Config.ARGB_8888)
                        .build(),
                    contentDescription = image.displayName,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        if (image.actualHeight <= 0) {
                            val size = state.painter.intrinsicSize
                            if (size.width > 0f && size.height > 0f) {
                                val ratio = size.width / size.height
                                resolvedRatio = ratio
                                onAspectResolved(ratio)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                
                // 只有在长按时才显示 MotionPhotoPlayer，避免 TextureView 覆盖 HDR 图片
                if (motionInfo != null && isLivePressed) {
                    MotionPhotoPlayer(
                        imageUri = image.uri,
                        motionInfo = motionInfo,
                        modifier = Modifier.fillMaxSize(),
                        playWhen = true,
                        playAudio = playMotionSound,
                        volumePercent = motionSoundVolume,
                        onPrepared = { durationMs ->
                            if (livePreparing) {
                                livePreparing = false
                                livePreparedDurationMs = durationMs
                            }
                        },
                        onPlaybackError = { _, _ ->
                            if (livePreparing) {
                                livePreparing = false
                                isLivePressed = false
                            }
                        }
                    )
                }
            }
            }
        }

        // r386：LIVE 胶囊贴「照片」左上角，而不是整屏左上角。
        // 照片以容器中心布局，再套 scale/translation；这里按同一组数值反算可见矩形，
        // 横图/竖图留黑边、放大、拖动时胶囊都跟着照片左上角走。
        if (motionInfo != null && !image.isVideo) {
            val insetPx = with(density) { 12.dp.toPx() }
            val edgePx = with(density) { 8.dp.toPx() }
            val reserveWpx = with(density) { 88.dp.toPx() }
            val reserveHpx = with(density) { 32.dp.toPx() }
            val shownW = with(density) { targetWidth.toPx() } * currentScale
            val shownH = with(density) { targetHeight.toPx() } * currentScale
            val photoLeft = (constraints.maxWidth - shownW) / 2f + currentOffset.x
            val photoTop = (constraints.maxHeight - shownH) / 2f + currentOffset.y
            val maxX = (constraints.maxWidth - reserveWpx).coerceAtLeast(edgePx)
            val maxY = (constraints.maxHeight - reserveHpx).coerceAtLeast(edgePx)
            com.tabula.v3.ui.components.LivePhotoPill(
                playing = isLivePressed && !livePreparing,
                preparing = livePreparing,
                onClick = { liveTapTick++ },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        androidx.compose.ui.unit.IntOffset(
                            (photoLeft + insetPx).coerceIn(edgePx, maxX).roundToInt(),
                            (photoTop + insetPx).coerceIn(edgePx, maxY).roundToInt()
                        )
                    }
            )
        }
    }
}
