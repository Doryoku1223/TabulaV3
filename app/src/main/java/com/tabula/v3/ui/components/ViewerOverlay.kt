package com.tabula.v3.ui.components

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.MediaInfoReader
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.MediaInfo
import com.tabula.v3.ui.components.MediaInfoBuilders
import com.tabula.v3.ui.components.MediaInfoPill
import com.tabula.v3.ui.components.MediaInfoSheet
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.findActivity
import com.tabula.v3.ui.util.rememberImageFeatures
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 查看器覆盖层状态
 */
data class ViewerState(
    val image: ImageFile,
    val sourceRect: SourceRect,
    /**
     * 同一批次的可翻页列表与起始位置。为空时查看器只显示这一张。
     *
     * 牌堆点开大图后要能左右翻、上下处置（上滑删除、下滑保留），所以查看器需要知道
     * 整批而不是单张 —— 与牌堆卡片上的手势语义保持一致。
     */
    val batch: List<ImageFile> = emptyList(),
    val index: Int = 0
)

/**
 * 源卡片位置信息（用于容器变换动画）
 */
data class SourceRect(
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f,
    val cornerRadius: Float = 16f
)

/**
 * 沉浸式图片查看器覆盖层 - 苹果级丝滑动画
 *
 * 动画流程：
 * 1. 入场：从卡片位置展开到屏幕中央（原比例显示）
 * 2. 交互：双指缩放 + 双击放大（位置固定，不可拖动）
 * 3. 出场：从中央收缩回卡片原位置
 *
 * @param viewerState 查看器状态（图片 + 源位置）
 * @param onDismiss 关闭回调
 * @param modifier 外部修饰符
 */
@Composable
fun ViewerOverlay(
    viewerState: ViewerState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showHdr: Boolean = false,
    showMotionPhoto: Boolean = false,
    playMotionSound: Boolean = true,
    motionSoundVolume: Int = 100,
    /** 左右翻页到另一张时回调，让调用方把牌堆索引同步过去。 */
    onPageChanged: (Int) -> Unit = {},
    /** 上滑：移入回收站。为 null 时查看器不接管这个手势。 */
    onRemoveCurrent: (() -> Unit)? = null,
    /** 下滑：保留并前进。为 null 时查看器不接管这个手势。 */
    onKeepCurrent: (() -> Unit)? = null,
    /**
     * r591（用户报障「牌堆的照片、视频打开没有分享/收藏按钮」）：
     * 牌堆用的是这个查看器，而它此前只有信息胶囊 —— 图集里的查看器（SwipeableViewerOverlay）
     * 早在 r231/r565 就有了分享与收藏，两套查看器能力不一致。
     * 这两个回调与图集那边同一约定：传了才显示胶囊，null 不占位。
     */
    onShare: ((ImageFile) -> Unit)? = null,
    /** 当前这张是否已收藏（由调用方持有 AppPreferences.favoriteImageIds）。 */
    isFavorite: ((ImageFile) -> Boolean)? = null,
    onToggleFavorite: ((ImageFile) -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val imageLoader = CoilSetup.getImageLoader(context)

    // 容器尺寸（由 BoxWithConstraints 提供，在下方计算）
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    // 源位置信息 - 使用remember保存初始值，确保退出动画时使用正确的位置
    val initialSourceRect = remember { viewerState.sourceRect }
    val batch = remember(viewerState.batch) {
        if (viewerState.batch.isEmpty()) listOf(viewerState.image) else viewerState.batch
    }
    var pageIndex by remember(viewerState.image.key) {
        mutableIntStateOf(viewerState.index.coerceIn(0, batch.lastIndex))
    }
    // 牌堆那边把这一张移走后，列表会变；越界就夹回来。
    LaunchedEffect(batch) {
        if (pageIndex > batch.lastIndex) pageIndex = batch.lastIndex.coerceAtLeast(0)
    }
    val image = batch.getOrNull(pageIndex) ?: viewerState.image
    var info by remember(image.key) { mutableStateOf<MediaInfo?>(null) }
    var infoExpanded by remember(image.key) { mutableStateOf(false) }
    var fullscreen by remember(image.key) { mutableStateOf(false) }
    // 详情抽屉的大致高度：视频块按它上移，抽屉就不会盖住画面。
    val sheetHeight = ViewerInfoSheetHeight
    // 入场动画结束后才允许"点背景退出"。
    // 否则打开查看器的那一次抬手会被新挂上的手势识别器当成一次单击，刚点开就关了。
    //
    // **刻意不按 image.key 记忆**：它守的是"打开查看器那一下"，而入场动画只在首次进入时跑一次
    // （`LaunchedEffect(Unit)`）。按 key 记忆的话，翻到下一张时它会被重置成 false 且再也不会
    // 置真 —— 控制栏、信息胶囊、点背景退出全部失效，视频页就只剩一个"关闭"（实测）。
    var readyForDismiss by remember { mutableStateOf(false) }
    LaunchedEffect(image.key) {
        val facts = FileFacts(
            name = image.displayName,
            sizeBytes = image.size,
            modifiedMillis = image.dateModified,
            mime = image.mimeType,
            folder = image.relativePath.ifBlank { image.bucketDisplayName },
            takenMillis = image.dateTaken
        )
        if (image.isVideo) {
            val (snapshot, merged) = MediaInfoReader.readVideo(context, image.uri, facts)
            val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
            info = MediaInfoBuilders.video(
                snapshot, merged,
                placeName = place,
                placeDisabled = MediaInfoReader.placeNameDisabled(context)
            )
        } else {
            val (snapshot, merged) = MediaInfoReader.readImage(context, image.uri, facts)
            val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
            info = MediaInfoBuilders.image(
                snapshot, merged,
                placeName = place,
                placeDisabled = MediaInfoReader.placeNameDisabled(context)
            )
        }
    }
    
    // 检查源位置是否有效（宽高大于0）
    val isSourceValid = initialSourceRect.width > 0f && initialSourceRect.height > 0f
    
    // 如果源位置无效，使用屏幕中心作为fallback（在容器尺寸确定后计算）
    val source = if (isSourceValid) {
        initialSourceRect
    } else {
        // 无效时使用屏幕中心作为源位置（会产生居中缩放效果）
        SourceRect(
            x = containerWidthPx / 2f - 100f,
            y = containerHeightPx / 2f - 150f,
            width = 200f,
            height = 300f,
            cornerRadius = 16f
        )
    }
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
    var isPressing by remember { mutableStateOf(false) }
    var wasLongPressing by remember { mutableStateOf(false) }
    var pressStartedAt by remember { mutableLongStateOf(0L) }
    val pressDelayMs = 80L
    
    // 高清图加载状态
    var isHdImageLoaded by remember { mutableStateOf(false) }
    
    // 超高清图加载状态（用于放大时）
    var isUltraHdLoaded by remember { mutableStateOf(false) }
    var shouldLoadUltraHd by remember { mutableStateOf(false) }
    
    // 缩略图缓存键（与网格一致，确保立即显示）
    val thumbnailCacheKey = remember(image.id) { "album_grid_${image.id}" }
    // r520：sysThumbnailCacheKey 从未读取（系统相册查看器走单独的 key 方案），删除。

    // 计算目标位置（居中显示，保持原比例）
    // 使用 actualWidth/actualHeight 考虑 EXIF 旋转，确保收缩动画位置正确
    val imageAspectRatio = if (image.actualHeight > 0) image.actualWidth.toFloat() / image.actualHeight else 1f

    // 计算适配屏幕的目标尺寸（保持原比例，在容器内留出边距）
    // r254：与统一查看器共用同一条边距规则（含"每侧至少 16dp"），两边不许再各写百分比。
    val maxWidth = ViewerFrame.maxWidthPx(containerWidthPx, density.density)
    val maxHeight = ViewerFrame.maxHeightPx(containerHeightPx)

    val (targetWidth, targetHeight) = if (containerWidthPx > 0f && containerHeightPx > 0f && maxHeight > 0f) {
        if (imageAspectRatio > maxWidth / maxHeight) {
            // 宽图：以宽度为准
            maxWidth to (maxWidth / imageAspectRatio)
        } else {
            // 高图：以高度为准
            (maxHeight * imageAspectRatio) to maxHeight
        }
    } else {
        0f to 0f
    }

    // 目标位置（在整个容器内居中）
    val targetX = (containerWidthPx - targetWidth) / 2
    val targetY = (containerHeightPx - targetHeight) / 2

    // ========== 动画状态 ==========
    // 0 = 卡片位置，1 = 展开位置
    val animProgress = remember { Animatable(0f) }
    var isExiting by remember { mutableStateOf(false) }

    // 图片内容尺寸
    var contentSize by remember { mutableStateOf(Size.Zero) }
    
    // 跟踪最近的缩放/拖动时间，防止缩放结束后误触发单击退出
    var lastTransformTime by remember { mutableLongStateOf(0L) }

    val minScale = 1f
    val maxScale = 8f
    val doubleTapScale = 3f

    fun clampOffset(
        offset: Offset,
        scale: Float,
        size: Size
    ): Offset {
        if (size.width <= 0f || size.height <= 0f) return Offset.Zero
        val maxOffsetX = ((size.width * scale) - size.width).coerceAtLeast(0f) / 2f
        val maxOffsetY = ((size.height * scale) - size.height).coerceAtLeast(0f) / 2f
        return Offset(
            x = offset.x.coerceIn(-maxOffsetX, maxOffsetX),
            y = offset.y.coerceIn(-maxOffsetY, maxOffsetY)
        )
    }

    // 使用 Animatable 实现丝滑的缩放动画
    val animatedUserScale = remember { Animatable(1f) }
    val animatedUserOffsetX = remember { Animatable(0f) }
    val animatedUserOffsetY = remember { Animatable(0f) }
    
    // 直接从 Animatable 获取当前值用于渲染，避免同步延迟
    val animScale = animatedUserScale.value
    val animOffsetX = animatedUserOffsetX.value
    val animOffsetY = animatedUserOffsetY.value
    
    // 当用户放大超过 1.5x 时，触发加载原图
    LaunchedEffect(animScale) {
        if (animScale > 1.5f && !shouldLoadUltraHd) {
            shouldLoadUltraHd = true
        }
    }
    
    // 动画恢复到原比例
    fun animateToOriginalScale() {
        scope.launch {
            launch {
                animatedUserScale.animateTo(
                    targetValue = minScale,
                    animationSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = 400f
                    )
                )
            }
            launch {
                animatedUserOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = 400f
                    )
                )
            }
            launch {
                animatedUserOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = 400f
                    )
                )
            }
        }
    }

    // 入场动画 - 优化为更丝滑的参数
    LaunchedEffect(Unit) {
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.9f,  // 更高阻尼，减少弹跳
                stiffness = 500f      // 更高刚度，响应更快
            )
        )
        // 动画结束后才允许点背景退出：打开查看器的那一次抬手不能被当成"点背景"。
        readyForDismiss = true
    }

    val activity = context.findActivity()
    val window = activity?.window
    val originalColorMode = remember(window) { window?.colorMode ?: ActivityInfo.COLOR_MODE_DEFAULT }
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
        }
    }

    // r277 方案 B：LIVE 胶囊点按 → 播放一次（2.5s 自动收尾，与松开长按等效）。
    LaunchedEffect(liveTapTick) {
        if (liveTapTick > 0) {
            isLivePressed = true
            kotlinx.coroutines.delay(2500)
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

    DisposableEffect(window) {
        onDispose {
            if (window != null) {
                window.colorMode = originalColorMode
            }
        }
    }

    /**
     * 执行退出动画 - 优化版本，并行动画更丝滑
     */
    fun exitViewer() {
        if (isExiting) return
        isExiting = true

        scope.launch {
            // 重置缩放和偏移（使用 snapTo 同步重置 Animatable）
            animatedUserScale.snapTo(1f)
            animatedUserOffsetX.snapTo(0f)
            animatedUserOffsetY.snapTo(0f)
            
            // 主收缩动画
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.92f,  // 更高阻尼，更平滑
                    stiffness = 600f       // 更高刚度，响应更快
                )
            )
            onDismiss()
        }
    }

    // ========== 计算动画插值 ==========
    val progress = animProgress.value

    // 背景透明度
    val backgroundAlpha = progress * 0.95f

    // 位置插值
    val currentX = lerp(source.x, targetX, progress)
    val currentY = lerp(source.y, targetY, progress)

    // 尺寸插值
    val currentWidth = lerp(source.width, targetWidth, progress).coerceAtLeast(0f)
    val currentHeight = lerp(source.height, targetHeight, progress).coerceAtLeast(0f)

    // 圆角插值 (防止负数导致 Crash)
    val currentCornerRadius = lerp(source.cornerRadius, 4f, progress).coerceAtLeast(0f)

    // 转换为 dp
    val currentWidthDp = with(density) { currentWidth.toDp() }
    val currentHeightDp = with(density) { currentHeight.toDp() }

    // 当内容尺寸或缩放变化时，确保偏移在有效范围内
    LaunchedEffect(contentSize, animScale) {
        if (contentSize.width <= 0f || contentSize.height <= 0f) return@LaunchedEffect
        if (animScale <= minScale) {
            animatedUserOffsetX.snapTo(0f)
            animatedUserOffsetY.snapTo(0f)
        } else {
            val currentOffset = Offset(animatedUserOffsetX.value, animatedUserOffsetY.value)
            val clampedOffset = clampOffset(currentOffset, animScale, contentSize)
            animatedUserOffsetX.snapTo(clampedOffset.x)
            animatedUserOffsetY.snapTo(clampedOffset.y)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = backgroundAlpha))
            .pointerInput(image.isVideo, readyForDismiss) {
                // 视频由控制栏负责显隐与退出，点画面不退出（否则刚点开就关了）。
                // 入场动画结束前也不接：打开它的那一次抬手不能被当成"点背景"。
                if (!image.isVideo && readyForDismiss) detectTapGestures(onTap = { exitViewer() })
            }
            // 左右滑翻页、上滑删除、下滑保留 —— 与牌堆卡片上的手势语义一致。
            // 只在原比例（未放大）时生效，放大后这些手势用于拖动查看细节。
            .pointerInput(image.isVideo, readyForDismiss, animScale, batch.size) {
                if (!readyForDismiss || animScale > 1.05f) return@pointerInput
                var totalX = 0f
                var totalY = 0f
                detectDragGestures(
                    onDragStart = {
                        totalX = 0f
                        totalY = 0f
                    },
                    onDragEnd = {
                        val dx = totalX
                        val dy = totalY
                        if (abs(dx) > abs(dy) && abs(dx) > 90f) {
                            // 手指向左 = 下一张；向右 = 上一张。
                            val next = if (dx < 0) pageIndex + 1 else pageIndex - 1
                            if (next in batch.indices) {
                                pageIndex = next
                                onPageChanged(next)
                            }
                        } else if (dy < -90f && onRemoveCurrent != null) {
                            // 上滑 = 移入回收站，与牌堆一致。
                            onRemoveCurrent()
                            exitViewer()
                        } else if (dy > 90f && onKeepCurrent != null) {
                            // 下滑 = 保留并前进。
                            onKeepCurrent()
                            exitViewer()
                        }
                    }
                ) { change, dragAmount ->
                    totalX += dragAmount.x
                    totalY += dragAmount.y
                    change.consume()
                }
            },
        contentAlignment = Alignment.TopStart
    ) {
        // 获取实际容器尺寸（在整个屏幕内居中）
        val actualWidth = constraints.maxWidth.toFloat()
        val actualHeight = constraints.maxHeight.toFloat()
        
        // 更新容器尺寸
        LaunchedEffect(actualWidth, actualHeight) {
            containerWidthPx = actualWidth
            containerHeightPx = actualHeight
        }
        
        // 图片容器。视频走整屏、且不能套 graphicsLayer —— SurfaceView 在带变换的图层里会黑屏。
        val containerModifier = if (image.isVideo) {
            Modifier.fillMaxSize().background(Color.Black)
        } else {
            Modifier
                .graphicsLayer {
                    // 直接使用 Animatable 值，避免同步延迟
                    translationX = currentX + animOffsetX
                    translationY = currentY + animOffsetY
                    scaleX = animScale
                    scaleY = animScale
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .size(currentWidthDp, currentHeightDp)
                .onSizeChanged { size ->
                    contentSize = Size(size.width.toFloat(), size.height.toFloat())
                }
                .clip(RoundedCornerShape(currentCornerRadius.dp))
                .background(Color.Black)
        }
        Box(
            modifier = containerModifier
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        // 记录缩放/拖动时间，防止误触发单击退出
                        lastTransformTime = SystemClock.uptimeMillis()
                        
                        val size = contentSize
                        // 获取当前最新的 Animatable 值
                        val currentAnimScale = animatedUserScale.value
                        val currentAnimOffset = Offset(animatedUserOffsetX.value, animatedUserOffsetY.value)
                        
                        val newScale = (currentAnimScale * zoom).coerceIn(minScale, maxScale)
                        if (size.width <= 0f || size.height <= 0f) {
                            // 使用 snapTo 保证即时响应
                            scope.launch {
                                animatedUserScale.snapTo(newScale)
                                animatedUserOffsetX.snapTo(0f)
                                animatedUserOffsetY.snapTo(0f)
                            }
                            return@detectTransformGestures
                        }
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val scaleChange = if (currentAnimScale == 0f) 1f else newScale / currentAnimScale
                        // 拖动倍率与缩放比例成正比，放大越多拖动越快
                        val panMultiplier = currentAnimScale.coerceIn(1f, maxScale)
                        val adjustedPan = Offset(pan.x * panMultiplier, pan.y * panMultiplier)
                        val newOffset = (currentAnimOffset + adjustedPan) + (centroid - center) * (1 - scaleChange)
                        val clampedOffset = clampOffset(newOffset, newScale, size)
                        
                        // 使用 snapTo 保证缩放手势即时响应
                        scope.launch {
                            animatedUserScale.snapTo(newScale)
                            if (newScale <= minScale) {
                                animatedUserOffsetX.snapTo(0f)
                                animatedUserOffsetY.snapTo(0f)
                            } else {
                                animatedUserOffsetX.snapTo(clampedOffset.x)
                                animatedUserOffsetY.snapTo(clampedOffset.y)
                            }
                        }
                    }
                }
                .pointerInput(isHdr, motionInfo) {
                    detectTapGestures(
                        onTap = {
                            // 长按后释放不触发单击
                            if (wasLongPressing) {
                                wasLongPressing = false
                                return@detectTapGestures
                            }
                            // 防止缩放/拖动刚结束时误触发
                            val timeSinceTransform = SystemClock.uptimeMillis() - lastTransformTime
                            if (timeSinceTransform > 300) {
                                // 使用动画的目标值判断，避免动画过程中的不确定性
                                val targetScale = animatedUserScale.targetValue
                                if (targetScale > 1.05f) {
                                    // 放大状态：动画恢复原比例
                                    animateToOriginalScale()
                                } else {
                                    // 原比例：退出大图
                                    exitViewer()
                                }
                            }
                        },
                        onDoubleTap = { tapOffset ->
                            // 双击缩放（使用动画）
                            val currentAnimScale = animatedUserScale.value
                            val currentAnimOffset = Offset(animatedUserOffsetX.value, animatedUserOffsetY.value)
                            val targetScale = if (currentAnimScale > 1.2f) minScale else doubleTapScale
                            val size = contentSize
                            if (size.width <= 0f || size.height <= 0f) {
                                scope.launch {
                                    animatedUserScale.animateTo(targetScale, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    animatedUserOffsetX.snapTo(0f)
                                    animatedUserOffsetY.snapTo(0f)
                                }
                                return@detectTapGestures
                            }
                            if (targetScale <= minScale) {
                                // 恢复原比例
                                animateToOriginalScale()
                            } else {
                                // 放大到点击位置
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val scaleChange = if (currentAnimScale == 0f) 1f else targetScale / currentAnimScale
                                val newOffset = (currentAnimOffset + (tapOffset - center) * (1 - scaleChange))
                                val clampedOffset = clampOffset(newOffset, targetScale, size)
                                scope.launch {
                                    launch {
                                        animatedUserScale.animateTo(targetScale, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    }
                                    launch {
                                        animatedUserOffsetX.animateTo(clampedOffset.x, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    }
                                    launch {
                                        animatedUserOffsetY.animateTo(clampedOffset.y, spring(dampingRatio = 0.8f, stiffness = 400f))
                                    }
                                }
                            }
                        },
                        onLongPress = {
                            // 长按用于 HDR 对比和 Live Photo 触发
                            pressStartedAt = SystemClock.uptimeMillis()
                            wasLongPressing = true
                            isPressing = true
                        },
                        onPress = {
                            // 任何触摸开始时记录
                            pressStartedAt = SystemClock.uptimeMillis()
                            tryAwaitRelease()
                            // 如果触发了长按功能，标记防止后续单击
                            if (isHdrComparePressed || isLivePressed) {
                                wasLongPressing = true
                            }
                            // 释放时结束 HDR/Live 播放
                            isPressing = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (image.isVideo) {
                // 视频：直接播本机 URI。缩放手势在这里没有意义，改用控制栏。
                Box(Modifier.fillMaxSize()) {
                    VideoPlayerSurface(
                        url = image.uri.toString(),
                        authHeader = null,
                        onError = {},
                        modifier = Modifier.fillMaxSize(),
                        trailing = {
                            MediaInfoPill(
                                info = info,
                                expanded = infoExpanded,
                                onToggle = { infoExpanded = !infoExpanded },
                                compact = true
                            )
                        },
                        autoHideMillis = 3000L,
                        // 全屏按钮：这边早有 fullscreen 状态与 LandscapeFullscreenEffect，
                        // 只是没把回调传进来，所以牌堆点开大图一直缺这枚按钮（查看器有）。
                        onRequestFullscreen = { fullscreen = !fullscreen },
                        // 入场动画结束前、以及退场时都不渲染控制栏：
                        // 否则牌堆还暗着，底部已经浮着一条控制栏/胶囊。
                        showControls = readyForDismiss && !isExiting,
                        // 抽屉打开时整块上移，抽屉不遮视频。
                        bottomInset = if (infoExpanded) sheetHeight else 0.dp
                    )
                    androidx.compose.material3.TextButton(
                        onClick = { exitViewer() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(6.dp)
                    ) {
                        Text("关闭", color = Color.White.copy(alpha = 0.85f), fontSize = LqFont.Caption)
                    }
                }
            } else {
                // 底层：缩略图（立即可见，避免黑屏）
                // 使用与网格相同的缓存键，确保从内存缓存立即加载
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
            
            // 上层：高清图片 (ARGB_8888)，加载完成后淡入覆盖
            // 计算高清图目标尺寸：根据用户缩放比例动态调整，确保放大时不模糊
            // 关键：graphicsLayer 的 scale 是对已渲染像素进行缩放，所以需要加载 scale 倍的分辨率
            val hdTargetSize = run {
                val baseSize = maxOf(containerWidthPx, containerHeightPx)
                // 根据缩放比例计算所需尺寸：baseSize * scale，确保放大时有足够分辨率
                val scaledSize = (baseSize * animScale).toInt()
                // 同时考虑图片原始尺寸作为上限（避免请求超过原图分辨率）
                val imageDim = maxOf(image.actualWidth, image.actualHeight)
                val maxAllowed = if (imageDim > 0) imageDim.coerceAtMost(4096) else 4096
                // 最终尺寸：在 1 到 maxAllowed 之间
                val targetDim = scaledSize.coerceIn(1, maxAllowed)
                coil.size.Size(targetDim, targetDim)
            }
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
                    modifier = Modifier.fillMaxSize(),
                    onState = { state ->
                        if (state is AsyncImagePainter.State.Success) {
                            isHdImageLoaded = true
                            if (shouldLoadUltraHd) {
                                isUltraHdLoaded = true
                            }
                        }
                    }
                )
                
                // 只有在长按时才显示 MotionPhotoPlayer，避免 TextureView 覆盖 HDR 图片
                if (motionInfo != null && isLivePressed) {
                    MotionPhotoPlayer(
                        imageUri = image.uri,
                        motionInfo = motionInfo,
                        modifier = Modifier.fillMaxSize(),
                        playWhen = true,
                        playAudio = playMotionSound,
                        volumePercent = motionSoundVolume
                    )
                }
            }
            }
        }

        // r386：LIVE 胶囊贴「照片」左上角，而不是整屏左上角。
        // 照片是按 currentWidth/currentHeight 布局、再以中心为原点做 scale + translation 的，
        // 这里用同一组数值反算可见矩形；横图/竖图、放大、拖动、入场动画都会跟着照片走。
        if (motionInfo != null && !image.isVideo) {
            val insetPx = with(density) { 12.dp.toPx() }
            val edgePx = with(density) { 8.dp.toPx() }
            val reserveWpx = with(density) { 88.dp.toPx() }
            val reserveHpx = with(density) { 32.dp.toPx() }
            val shownW = currentWidth * animScale
            val shownH = currentHeight * animScale
            val photoLeft = currentX + animOffsetX + (currentWidth - shownW) / 2f
            val photoTop = currentY + animOffsetY + (currentHeight - shownH) / 2f
            val maxX = (constraints.maxWidth - reserveWpx).coerceAtLeast(edgePx)
            val maxY = (constraints.maxHeight - reserveHpx).coerceAtLeast(edgePx)
            com.tabula.v3.ui.components.LivePhotoPill(
                playing = isLivePressed,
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

        // 全屏时锁定横屏、隐藏系统栏。
        LandscapeFullscreenEffect(enabled = fullscreen)

        // 信息面板：默认收起，底部一枚胶囊；点开是半屏抽屉。
        // 视频的胶囊放在控制栏里（见上方 trailing），这里只在图片时渲染，避免与控制栏叠在一起。
        // 退出动画期间不渲染：否则背景已经淡了，胶囊还浮在牌堆上。
        if (!image.isVideo && !isExiting && readyForDismiss) {
            // r591：与图集查看器（SwipeableViewerOverlay）同一条底部动作行 ——
            // 信息胶囊 + 收藏 + 分享，同一套 ViewerActionPill，图标与无障碍名一致。
            val favTarget = image.takeIf { onToggleFavorite != null && isFavorite != null }
            val shareTarget = image.takeIf { onShare != null }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    MediaInfoPill(
                        info = info,
                        expanded = infoExpanded,
                        onToggle = { infoExpanded = !infoExpanded },
                        // 与 r591 图集查看器同一处防溢出：给收藏/分享留出固定位置。
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (favTarget != null) {
                        val fav = isFavorite?.invoke(favTarget) == true
                        ViewerActionPill(
                            icon = if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (fav) "取消收藏" else "收藏",
                            onClick = { onToggleFavorite?.invoke(favTarget) }
                        )
                    }
                    if (shareTarget != null) {
                        ViewerActionPill(
                            icon = Icons.Outlined.Share,
                            contentDescription = "分享",
                            onClick = { onShare?.invoke(shareTarget) }
                        )
                    }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = infoExpanded && info != null && !isExiting && readyForDismiss,
            enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            MediaInfoSheet(info = info, onDismiss = { infoExpanded = false })
        }
    }
}

/**
 * 线性插值
 */
private fun lerp(start: Float, end: Float, fraction: Float): Float {
    return start + (end - start) * fraction
}
