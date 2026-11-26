package com.tabula.v3.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.IntSize
import coil.imageLoader
import coil.memory.MemoryCache
import com.tabula.v3.BuildConfig
import com.liangqing.photos.deck.DeckItem
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.di.PreloadingManager
import com.tabula.v3.ui.util.HapticFeedback
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

private const val CARD_STACK_DEBUG_TAG = "CardStackDebug"

// r858：抽屉（摸牌）动画已搬到 `DrawModeParams.kt`，那边也要用日志与方向枚举
// ⇒ 两个符号由 private 放宽到 internal（包内可见，不对外暴露）。
internal fun debugCardStackLog(message: String) {
    if (BuildConfig.DEBUG) {
        Log.d(CARD_STACK_DEBUG_TAG, message)
    }
}

/**
 * 手势方向判定
 */
internal enum class SwipeDirection {
    NONE,
    HORIZONTAL,  // 左右滑 → 洗牌
    UP,          // 上滑 → 删除
    DOWN         // 下滑 → 归类到图集
}

/*
 * r857（P1-02 第六块）：卡片绘制层已搬到 `DeckCardView.kt`（纯搬移、零逻辑改动）——
 * `rememberCardMetadataLines` / `rememberItemMetadataLines` / `DeckCardView` /
 * `aspectRatioAppliesToCurrentCard` / `calculateCardAspectRatio` / `rememberVideoDisplayAspectRatio`。
 * r858（第七块）：抽屉（摸牌）动画 `DrawModeParams` / `DrawModeCardStack` 已搬到 `DrawModeParams.kt`。
 * 本文件现在**只剩洗牌手势引擎**（`SwipeableCardStack` / `SwipeableCardStackContent`）。
 */
/**
 * r611：SwipeableCardStack 的 29 个参数收容器（同 r608/r609 口径）。
 *
 * 公开签名保持不动（DeckScreen 的调用点不碰），重的函数体换成收容器的版本。
 * 普通 class、不标 @Immutable：参数里有 List/Map，标成稳定会改变重组跳过语义。
 */
internal class SwipeableParams(
    val items: List<DeckItem>,
    val currentIndex: Int,
    val onIndexChange: (Int) -> Unit,
    val onRemove: (DeckItem) -> Unit,
    val onCardClick: ((DeckItem, SourceRect) -> Unit)? = null,
    /** r831：无障碍「撤销上一张」（只有本机牌堆接）。 */
    val onUndoPrevious: (() -> Unit)? = null,
    val showHdrBadges: Boolean = false,
    val showMotionBadges: Boolean = false,
    val showCardMetadata: Boolean = false,
    val showCardLocation: Boolean = false,
    val enableSwipeHaptics: Boolean = true,
    val modifier: Modifier = Modifier,
    val cardAspectRatio: Float = 3f / 4f,
    // 卡片样式模式（固定/自适应）
    val isAdaptiveCardStyle: Boolean = false,
    // 卡片切换样式（切牌/摸牌）
    val swipeStyle: SwipeStyle = SwipeStyle.SHUFFLE,
    // 是否启用下滑归类手势（固定标签点击模式下禁用）
    val enableDownSwipeClassify: Boolean = true,
    // 下滑触发弹层回调（LIST_POPUP 模式使用）
    // 当 enableDownSwipeClassify = false 但此回调非空时，下滑会触发此回调
    val onDownSwipeTrigger: (() -> Unit)? = null,
    // 下滑归类相关参数
    val albums: List<Album> = emptyList(),
    val onClassifyToAlbum: ((ImageFile, Album) -> Unit)? = null,
    val onCreateNewAlbum: ((ImageFile) -> Unit)? = null,
    // 归类模式状态回调
    val onClassifyModeChange: ((Boolean) -> Unit)? = null,
    val onSelectedIndexChange: ((Int) -> Unit)? = null,
    // 标签位置映射（索引 -> 屏幕坐标）
    val tagPositions: Map<Int, TagPosition> = emptyMap(),
    // 每行标签数量（用于下滑归类的2D选择）
    val tagsPerRow: Int = TAGS_PER_ROW,
    // 标签切换速度（数值越大越灵敏，默认1.0）
    val tagSwitchSpeed: Float = 1.0f,
    // 回收站按钮位置（用于上滑删除的Genie动画目标点）
    val trashButtonBounds: Rect = Rect.Zero,
    // 滑动起点回调（用于快捷按钮的拇指侧检测）
    val onSwipeStart: ((xRatio: Float, yRatio: Float) -> Unit)? = null,
    // 固定标签点击模式：外部触发 Genie 动画的目标索引（非 null 时触发）
    val fixedTagTriggerIndex: Int? = null,
    // 固定标签 Genie 动画完成回调
    val onFixedTagAnimationComplete: (() -> Unit)? = null,
    val genieController: GenieAnimationController,
    /** r657：NAS 条目的取数回调。本机牌堆传 null —— NAS 卡的缩略图、元数据全靠这三个。 */
    val nasUrlFor: ((String) -> String)? = null,
    val onNasCardAspectRatio: ((Float) -> Unit)? = null,
    val nasAuthHeader: (() -> String)? = null,
    val nasMetadataFor: ((DeckItem.Nas) -> Pair<String?, String?>)? = null,
    /** r848：查看器是否打开（打开即停卡片播放，见公开签名注释）。 */
    val viewerOpen: Boolean = false
)


@Composable
// r519（ComposeModifierReused 审查）：本函数内 modifier 挂在两个**互斥分支**——
// DRAW 分支透传给 DrawModeCardStack、SHUFFLE 分支挂根 Box，同帧只挂一个节点，
// 非 r479「同帧双挂」崩溃模式（那个已在本文件外 CategorizedAlbumsView 真修）。
// 静态分析看不出分支互斥，显式抑制并留证。
@Suppress("ComposeModifierReused")
fun SwipeableCardStack(
    /** r657：本机与 NAS 共用的统一牌堆模型（`DeckItem.Local` / `DeckItem.Nas`）。 */
    // r822（性能审计 §五）：牌堆条目是每张牌翻动都会重组的入参 —— 吃不可变类型。
    items: ImmutableList<DeckItem>,
    currentIndex: Int,
    onIndexChange: (Int) -> Unit,
    onRemove: (DeckItem) -> Unit,
    // ComposeParameterOrder：无默认值的参数必须全部在 modifier 之前 —— genieController 不能再放到签名末尾。
    genieController: GenieAnimationController,
    modifier: Modifier = Modifier,
    onCardClick: ((DeckItem, SourceRect) -> Unit)? = null,
    /**
     * r831（无障碍）：撤销「上一张」。只由本机牌堆接 —— 语义是**回到上一张 + 撤掉它的「已看过」标记**，
     * 光回退索引不撤标记会让那张照片永久消失（见 `AppPreferences.unmarkSeen` 注释）。
     */
    onUndoPrevious: (() -> Unit)? = null,
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    showCardMetadata: Boolean = false,
    showCardLocation: Boolean = false,
    enableSwipeHaptics: Boolean = true,
    cardAspectRatio: Float = 3f / 4f,
    // 卡片样式模式（固定/自适应）
    isAdaptiveCardStyle: Boolean = false,
    // 卡片切换样式（切牌/摸牌）
    swipeStyle: SwipeStyle = SwipeStyle.SHUFFLE,
    // 是否启用下滑归类手势（固定标签点击模式下禁用）
    enableDownSwipeClassify: Boolean = true,
    // 下滑触发弹层回调（LIST_POPUP 模式使用）
    // 当 enableDownSwipeClassify = false 但此回调非空时，下滑会触发此回调
    onDownSwipeTrigger: (() -> Unit)? = null,
    // 下滑归类相关参数
    albums: List<Album> = emptyList(),
    onClassifyToAlbum: ((ImageFile, Album) -> Unit)? = null,
    onCreateNewAlbum: ((ImageFile) -> Unit)? = null,
    // 归类模式状态回调
    onClassifyModeChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
    // 标签位置映射（索引 -> 屏幕坐标）
    tagPositions: Map<Int, TagPosition> = emptyMap(),
    // 每行标签数量（用于下滑归类的2D选择）
    tagsPerRow: Int = TAGS_PER_ROW,
    // 标签切换速度（数值越大越灵敏，默认1.0）
    tagSwitchSpeed: Float = 1.0f,
    // 回收站按钮位置（用于上滑删除的Genie动画目标点）
    trashButtonBounds: Rect = Rect.Zero,
    // 滑动起点回调（用于快捷按钮的拇指侧检测）
    onSwipeStart: ((xRatio: Float, yRatio: Float) -> Unit)? = null,
    // 固定标签点击模式：外部触发 Genie 动画的目标索引（非 null 时触发）
    fixedTagTriggerIndex: Int? = null,
    // 固定标签 Genie 动画完成回调
    onFixedTagAnimationComplete: (() -> Unit)? = null,
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    /** r719：NAS 卡实测宽高比回调（自适应样式用；手机卡走宽高列不需要）。 */
    onNasCardAspectRatio: ((Float) -> Unit)? = null,
    nasMetadataFor: ((DeckItem.Nas) -> Pair<String?, String?>)? = null,
    /**
     * r848（用户拍板 A）：查看器（大图）是否打开。
     *
     * 查看器是浮层，牌堆卡片仍在组合里 —— 不主动停，卡片那个 ExoPlayer 会一直播，
     * 与大图里的实例同时解码同一段视频（r847 实测：logcat 只有新 `Init`、没有旧 `Release`）。
     */
    viewerOpen: Boolean = false
) {
    // r657：改为具名传参 —— 公开签名为了 ComposeParameterOrder 调过次序（genieController 前移），
    // 位置参数会静默搞错谁是谁。
    SwipeableCardStackContent(
        SwipeableParams(
            items = items,
            currentIndex = currentIndex,
            onIndexChange = onIndexChange,
            onRemove = onRemove,
            onCardClick = onCardClick,
            onUndoPrevious = onUndoPrevious,
            showHdrBadges = showHdrBadges,
            showMotionBadges = showMotionBadges,
            showCardMetadata = showCardMetadata,
            showCardLocation = showCardLocation,
            enableSwipeHaptics = enableSwipeHaptics,
            modifier = modifier,
            cardAspectRatio = cardAspectRatio,
            onNasCardAspectRatio = onNasCardAspectRatio,
            isAdaptiveCardStyle = isAdaptiveCardStyle,
            swipeStyle = swipeStyle,
            enableDownSwipeClassify = enableDownSwipeClassify,
            onDownSwipeTrigger = onDownSwipeTrigger,
            albums = albums,
            onClassifyToAlbum = onClassifyToAlbum,
            onCreateNewAlbum = onCreateNewAlbum,
            onClassifyModeChange = onClassifyModeChange,
            onSelectedIndexChange = onSelectedIndexChange,
            tagPositions = tagPositions,
            tagsPerRow = tagsPerRow,
            tagSwitchSpeed = tagSwitchSpeed,
            trashButtonBounds = trashButtonBounds,
            onSwipeStart = onSwipeStart,
            fixedTagTriggerIndex = fixedTagTriggerIndex,
            onFixedTagAnimationComplete = onFixedTagAnimationComplete,
            genieController = genieController,
            nasUrlFor = nasUrlFor,
            nasAuthHeader = nasAuthHeader,
            nasMetadataFor = nasMetadataFor,
            viewerOpen = viewerOpen,
        )
    )
}

@Composable
private fun SwipeableCardStackContent(p: SwipeableParams) {
    if (p.items.isEmpty()) return
    
    // 根据切换样式分发到不同的实现
    if (p.swipeStyle == SwipeStyle.DRAW) {
        // 摸牌样式只有本机牌堆在用（NAS 直接整理走 SHUFFLE），这里把统一模型拆回
        // ImageFile 交给既有实现；顺序不变，索引语义一致。
        DrawModeCardStack(
            DrawModeParams(
                images = p.items.mapNotNull { it.localImage },
                currentIndex = p.currentIndex,
                onIndexChange = p.onIndexChange,
                onRemove = { image -> p.onRemove(DeckItem.Local(image)) },
                onCardClick = p.onCardClick?.let { callback ->
                    { image: ImageFile, rect: SourceRect -> callback(DeckItem.Local(image), rect) }
                },
                showHdrBadges = p.showHdrBadges,
                showMotionBadges = p.showMotionBadges,
                // p.showCardMetadata / p.showCardLocation 本函数没透传（r608 前就没传），
                // 保持默认 false，不在容器里多写一行。
                enableSwipeHaptics = p.enableSwipeHaptics,
                modifier = p.modifier,
                cardAspectRatio = p.cardAspectRatio,
                isAdaptiveCardStyle = p.isAdaptiveCardStyle,
                enableDownSwipeClassify = p.enableDownSwipeClassify,
                onDownSwipeTrigger = p.onDownSwipeTrigger,
                albums = p.albums,
                onClassifyToAlbum = p.onClassifyToAlbum,
                onCreateNewAlbum = p.onCreateNewAlbum,
                onClassifyModeChange = p.onClassifyModeChange,
                onSelectedIndexChange = p.onSelectedIndexChange,
                tagPositions = p.tagPositions,
                tagsPerRow = p.tagsPerRow,
                tagSwitchSpeed = p.tagSwitchSpeed,
                trashButtonBounds = p.trashButtonBounds,
                onSwipeStart = p.onSwipeStart,
                fixedTagTriggerIndex = p.fixedTagTriggerIndex,
                onFixedTagAnimationComplete = p.onFixedTagAnimationComplete,
                genieController = p.genieController
            )
        )
        return
    }
    
    // ========== 以下是切牌样式 (SHUFFLE) 的实现 ==========

    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    // 屏幕尺寸
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    // 基础偏移量
    val baseOffsetPx = with(density) { 24.dp.toPx() }

    // 阈值配置
    val swipeThresholdPx = screenWidthPx * 0.25f
    val velocityThreshold = 800f
    val deleteThresholdPx = screenHeightPx * 0.08f  // 上滑删除阈值（与下滑归类接近）
    val classifyThresholdPx = screenHeightPx * 0.05f  // 下滑归类阈值（约40-50px）
    val classifyExitThresholdPx = screenHeightPx * 0.03f  // 退出归类模式的阈值
    
    // 2D 标签选择参数（支持斜向滑动选择任意标签）
    // 切换距离受 p.tagSwitchSpeed 影响：速度越大，距离越小，切换越灵敏
    val baseDistanceX = with(density) { 16.dp.toPx() }
    val baseDistanceY = with(density) { 20.dp.toPx() }
    val tagSwitchDistanceXPx = baseDistanceX / p.tagSwitchSpeed.coerceIn(0.5f, 2.0f)
    val tagSwitchDistanceYPx = baseDistanceY / p.tagSwitchSpeed.coerceIn(0.5f, 2.0f)
    val totalTags = p.albums.size + 1  // 总标签数（+1 是新建按钮）

    // 动画时长（优化：增加时长让动画更丝滑）
    val shuffleAnimDuration = 180  // 从 120ms 增加到 180ms，更平滑的卡片切换
    val genieAnimDuration = 440  // Genie动画时长（380ms - 更丝滑的吸入效果）

    // ========== 顶层卡片拖拽状态 ==========
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val dragRotation = remember { Animatable(0f) }
    val dragAlpha = remember { Animatable(1f) }
    val dragScale = remember { Animatable(1f) }  // 新增：缩放动画

    // 手势方向锁定
    var lockedDirection by remember { mutableStateOf(SwipeDirection.NONE) }
    var isDragging by remember { mutableStateOf(false) }
    var hasDragged by remember { mutableStateOf(false) }  // 是否发生过有效拖动
    var accumulatedDragDistance by remember { mutableFloatStateOf(0f) }  // 累计拖动距离
    val minDragDistance = 8f  // 最小拖动距离阈值，小于此值视为点击
    var swipeThresholdHapticTriggered by remember { mutableStateOf(false) }
    var deleteThresholdHapticTriggered by remember { mutableStateOf(false) }
    var classifyThresholdHapticTriggered by remember { mutableStateOf(false) }
    
    // 自定义速度计算（解决 VelocityTracker 快速滑动时 speed rezero 的问题）
    var dragStartTime by remember { mutableLongStateOf(0L) }
    var dragStartOffsetX by remember { mutableFloatStateOf(0f) }
    var dragStartOffsetY by remember { mutableFloatStateOf(0f) }
    
    // 归类模式状态
    var isClassifyMode by remember { mutableStateOf(false) }
    var selectedAlbumIndex by remember { mutableIntStateOf(0) }
    var classifyStartX by remember { mutableFloatStateOf(0f) }  // 进入归类模式时的X位置
    var classifyStartY by remember { mutableFloatStateOf(0f) }  // 进入归类模式时的Y位置（用于2D选择）
    var lastSelectedIndex by remember { mutableIntStateOf(-1) }  // 上次选中的索引，用于触发振动
    var lastSelectionChangeAt by remember { mutableLongStateOf(0L) }  // 记录上次切换标签的时间
    val latestTagPositions by rememberUpdatedState(p.tagPositions)
    
    // 性能优化：缓存 2D 选择的计算参数，避免每帧重复计算
    var lastCalculatedIndex by remember { mutableIntStateOf(-1) }  // 缓存上次计算的索引
    var lastIndexUpdateTime by remember { mutableLongStateOf(0L) }  // 上次索引更新时间（节流用）
    val indexUpdateThrottleMs = 16L  // 索引更新节流间隔（约60fps）

    // ========== Genie动画状态 ==========
    
    // ========== Bitmap 预加载状态 ==========
    // 在下滑进入归类模式时预加载，而不是松手时才加载
    var preloadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPreloading by remember { mutableStateOf(false) }
    // 追踪预加载任务，用于取消
    var preloadGenieJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // 记录开始预加载时的图片 ID，用于验证
    var preloadingImageId by remember { mutableStateOf<Long?>(null) }
    
    // 上滑删除的 Bitmap 预加载状态
    var preloadedDeleteBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPreloadingDelete by remember { mutableStateOf(false) }
    var preloadDeleteJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var preloadingDeleteImageId by remember { mutableStateOf<Long?>(null) }
    
    // 组件销毁时清理预加载的 bitmap 和取消任务
    DisposableEffect(Unit) {
        onDispose {
            // 取消正在进行的预加载任务
            preloadGenieJob?.cancel()
            preloadDeleteJob?.cancel()
            
            // 安全回收 bitmap，检查是否已回收
            preloadedBitmap?.let { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
            preloadedBitmap = null
            preloadedDeleteBitmap?.let { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
            preloadedDeleteBitmap = null
        }
    }
    
    // ========== 图片预加载 ==========
    // 预加载当前索引前后的图片，加快卡片显示速度
    // 优化：减少预加载范围（从 3 降到 1），减少内存压力
    val preloadingManager = remember { PreloadingManager(context, preloadRange = 1) }

    // r657：预加载只对本机条目有意义（NAS 走按需 Range 拉缩略图 + 自带内存缓存）。
    val preloadableImages = remember(p.items) { p.items.mapNotNull { it.localImage } }

    LaunchedEffect(p.currentIndex, preloadableImages) {
        // 预加载当前索引周围的图片
        // 优化：使用更小的尺寸（720x960）以匹配优化后的 ImageCard
        if (preloadableImages.isNotEmpty()) {
            preloadingManager.preloadAround(
                images = preloadableImages,
                currentIndex = p.currentIndex,
                cardSize = IntSize(720, 960)  // 从 1080x1440 降到 720x960
            )
        }
    }

    // ========== 背景卡片呼吸感响应 ==========
    var breathScale by remember { mutableFloatStateOf(0f) }

    // ========== 过渡动画状态 ==========
    var isTransitioning by remember { mutableStateOf(false) }
    var pendingIndexChange by remember { mutableIntStateOf(0) }

    // ========== 卡片位置记录（用于容器变换）==========
    var topCardBounds by remember { mutableStateOf(Rect.Zero) }
    
    // ========== Box容器位置记录（用于坐标转换）==========
    var containerBounds by remember { mutableStateOf(Rect.Zero) }

    // 获取三张卡的数据（不使用取模，避免首尾卡片重复显示）
    val currentItem = p.items.getOrNull(p.currentIndex)
    val nextItem = p.items.getOrNull(p.currentIndex + 1)
    val prevItem = p.items.getOrNull(p.currentIndex - 1)
    // 本机专属能力（预加载 / HDR 徽标 / Genie 动画 / 视频比例）都靠这两个是否为空判断。
    val currentImage = currentItem?.localImage

    /**
     * 只有顶牌会播。以 currentImage.id 为 remember key = 换牌即自动停，
     * 不需要额外的副作用去"记得关掉上一张"。
     * （照片与视频不会同池，所以这里的 id 不存在跨表重号问题。）
     */
    var videoPlaying by remember(currentItem?.key) { mutableStateOf(false) }

    // r848（用户拍板 A）：打开大图就停掉卡片播放。
    // 查看器是浮层、卡片并没有离开组合，不主动置 false 的话卡片那个 ExoPlayer 会一直播 ——
    // r847 实测 logcat 只有新的 `Init`、没有旧的 `Release`，两个实例同时解码同一段视频。
    // 只做「停」，不做「返回后自动续播」：后者要和用户手动暂停区分开，另议。
    LaunchedEffect(p.viewerOpen) {
        if (p.viewerOpen) videoPlaying = false
    }

    // 检查边界
    val hasNext = p.currentIndex < p.items.lastIndex
    val hasPrev = p.currentIndex > 0
    
    // 计算实际卡片比例（自适应模式下根据当前图片比例计算，三层卡片统一使用）
    // 视频单独补显示宽高：MediaStore 的宽高对部分视频是 0、且不含旋转信息，直接用会让
    // 竖拍视频拿到横屏比例，观感就是"视频永远是固定比例"。牌堆一次只显一张，逐个补元数据的代价可以接受。
    val videoDisplayAspectRatio = rememberVideoDisplayAspectRatio(currentImage, p.isAdaptiveCardStyle)
    // r720（用户报障「横版照片在 NAS 牌堆里也是竖版」）：remember key 原来不含
    // p.cardAspectRatio——NAS 卡的实测比例（r719 回调）更新 state 后缓存不刷新，
    // 比例永远滞后一张（横版照片显示的是上一张的竖版比例）。补上 key 即时生效。
    val actualCardAspectRatio = remember(currentItem?.key, p.isAdaptiveCardStyle, videoDisplayAspectRatio, p.cardAspectRatio) {
        when {
            !p.isAdaptiveCardStyle || currentImage == null -> p.cardAspectRatio
            videoDisplayAspectRatio != null -> calculateCardAspectRatio(videoDisplayAspectRatio, true)
            currentImage.hasDimensionInfo -> calculateCardAspectRatio(currentImage.aspectRatio, true)
            else -> p.cardAspectRatio
        }
    }

    /**
     * 重置拖拽状态
     * 
     * 使用 coroutineScope 确保所有动画完成后再继续执行后续逻辑，
     * 避免状态不一致问题
     */
    suspend fun resetDragState() = coroutineScope {
        // 并行执行所有动画，coroutineScope 会等待全部完成
        // 使用更丝滑的弹簧参数：适中的阻尼比和较低的刚度
        val smoothSpring = spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,  // 0.75，微弹跳更有活力
            stiffness = Spring.StiffnessLow  // 200，更平滑的过渡
        )
        launch { dragOffsetX.animateTo(0f, smoothSpring) }
        launch { dragOffsetY.animateTo(0f, smoothSpring) }
        launch { dragRotation.animateTo(0f, smoothSpring) }
        launch { dragAlpha.animateTo(1f, smoothSpring) }
        launch { dragScale.animateTo(1f, smoothSpring) }
        
        // 动画完成后重置状态
        lockedDirection = SwipeDirection.NONE
        breathScale = 0f
        swipeThresholdHapticTriggered = false
        deleteThresholdHapticTriggered = false
        classifyThresholdHapticTriggered = false
        
        // 重置归类模式
        // 默认选中第一个相册（索引1，因为索引0是新建按钮）
        isClassifyMode = false
        selectedAlbumIndex = if (p.albums.isNotEmpty()) 1 else 0
        lastSelectionChangeAt = SystemClock.uptimeMillis()
        classifyStartX = 0f
        classifyStartY = 0f
        lastSelectedIndex = -1
        lastCalculatedIndex = -1  // 重置缓存的计算索引
        lastIndexUpdateTime = 0L  // 重置节流时间
        p.onClassifyModeChange?.invoke(false)
        
        // 先取消正在进行的预加载任务，再清理 bitmap
        preloadGenieJob?.cancel()
        preloadGenieJob = null
        preloadDeleteJob?.cancel()
        preloadDeleteJob = null
        
        // 清理预加载的 bitmap（检查是否已回收，避免重复回收）
        preloadedBitmap?.let { bitmap ->
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
        preloadedBitmap = null
        isPreloading = false
        preloadingImageId = null
        
        // 清理上滑删除的预加载 bitmap
        preloadedDeleteBitmap?.let { bitmap ->
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
        preloadedDeleteBitmap = null
        isPreloadingDelete = false
        preloadingDeleteImageId = null
    }
    /**
     * 预加载 Genie 动画所需的 Bitmap
     * 
     * 改进：使用 Job 追踪和图片 ID 验证，避免竞态条件
     */
    fun preloadBitmapForGenie() {
        if (isPreloading || preloadedBitmap != null) return
        val currentImg = currentImage ?: return
        
        // 记录开始预加载时的图片 ID
        val targetImageId = currentImg.id
        preloadingImageId = targetImageId
        isPreloading = true
        
        // 取消之前的预加载任务（如果有）
        preloadGenieJob?.cancel()
        
        // 使用 LAZY 启动模式，避免在 drag 事件中同步启动协程的开销
        preloadGenieJob = scope.launch(Dispatchers.IO, start = CoroutineStart.DEFAULT) {
            try {
                var bitmap: Bitmap? = null
                
                // 方案1：尝试从 Coil 内存缓存获取（在 IO 线程安全访问）
                val cacheKey = "card_${currentImg.id}"
                val cachedBitmap = context.imageLoader.memoryCache?.get(
                    coil.memory.MemoryCache.Key(cacheKey)
                )?.bitmap
                
                if (cachedBitmap != null && !cachedBitmap.isRecycled) {
                    // 从缓存获取成功，缩放到 Genie 动画需要的尺寸
                    // 注意：Bitmap.createScaledBitmap 是 CPU 密集型操作，保持在 IO 线程避免影响 UI
                    val maxSize = 250
                    val scale = minOf(
                        maxSize.toFloat() / cachedBitmap.width,
                        maxSize.toFloat() / cachedBitmap.height,
                        1f
                    )
                    val targetWidth = (cachedBitmap.width * scale).toInt().coerceAtLeast(50)
                    val targetHeight = (cachedBitmap.height * scale).toInt().coerceAtLeast(50)
                    
                    // 创建缩放副本（不修改缓存中的原图）
                    // 使用 filter=false 加速缩放，Genie 动画不需要高质量缩放
                    bitmap = Bitmap.createScaledBitmap(cachedBitmap, targetWidth, targetHeight, false)
                }
                
                // 方案2：缓存未命中，使用快速文件加载
                if (bitmap == null) {
                    bitmap = createGenieBitmapFast(context, currentImg.uri, 250, 250)
                }
                
                withContext(Dispatchers.Main.immediate) {
                    // 三重检查：方向、图片 ID、协程是否被取消
                    if (lockedDirection == SwipeDirection.DOWN && 
                        preloadingImageId == targetImageId &&
                        coroutineContext.isActive) {
                        preloadedBitmap = bitmap
                    } else {
                        // 条件不满足，释放 bitmap
                        bitmap?.recycle()
                    }
                    isPreloading = false
                    preloadGenieJob = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    isPreloading = false
                    preloadGenieJob = null
                }
            }
        }
    }
    
    /**
     * 预加载上滑删除的 Bitmap（在上滑方向确定后立即调用）
     * 
     * 改进：使用 Job 追踪和图片 ID 验证，避免竞态条件
     */
    fun preloadBitmapForDelete() {
        if (isPreloadingDelete || preloadedDeleteBitmap != null) return
        val currentImg = currentImage ?: return
        
        // 记录开始预加载时的图片 ID
        val targetImageId = currentImg.id
        preloadingDeleteImageId = targetImageId
        isPreloadingDelete = true
        
        // 取消之前的预加载任务（如果有）
        preloadDeleteJob?.cancel()
        
        // 使用 IO 线程执行所有 Bitmap 操作，避免影响 UI 线程
        preloadDeleteJob = scope.launch(Dispatchers.IO) {
            try {
                var bitmap: Bitmap? = null
                
                // 方案1：尝试从 Coil 内存缓存获取
                val cacheKey = "card_${currentImg.id}"
                val cachedBitmap = context.imageLoader.memoryCache?.get(
                    coil.memory.MemoryCache.Key(cacheKey)
                )?.bitmap
                
                if (cachedBitmap != null && !cachedBitmap.isRecycled) {
                    val maxSize = 250
                    val scale = minOf(
                        maxSize.toFloat() / cachedBitmap.width,
                        maxSize.toFloat() / cachedBitmap.height,
                        1f
                    )
                    val targetWidth = (cachedBitmap.width * scale).toInt().coerceAtLeast(50)
                    val targetHeight = (cachedBitmap.height * scale).toInt().coerceAtLeast(50)
                    // 使用 filter=false 加速缩放
                    bitmap = Bitmap.createScaledBitmap(cachedBitmap, targetWidth, targetHeight, false)
                }
                
                // 方案2：缓存未命中，使用快速文件加载
                if (bitmap == null) {
                    bitmap = createGenieBitmapFast(context, currentImg.uri, 250, 250)
                }
                
                withContext(Dispatchers.Main.immediate) {
                    // 三重检查：方向、图片 ID、协程是否被取消
                    if (lockedDirection == SwipeDirection.UP && 
                        preloadingDeleteImageId == targetImageId &&
                        coroutineContext.isActive) {
                        preloadedDeleteBitmap = bitmap
                    } else {
                        bitmap?.recycle()
                    }
                    isPreloadingDelete = false
                    preloadDeleteJob = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    isPreloadingDelete = false
                    preloadDeleteJob = null
                }
            }
        }
    }

    /**
     * 执行洗牌动画（插底 + 顶上）
     * 
     * 当滑到最后一张时，使用平滑的淡出过渡，避免回弹感
     * 
     * 使用 try-finally 确保即使发生异常也能正确重置状态，
     * 避免动画状态锁死导致后续滑动失效
     */
    suspend fun executeShuffleAnimation(direction: Int) {
        // 防止快速连续滑动时重复触发动画
        if (isTransitioning) {
            debugCardStackLog(
                "shuffleBlocked idx=${p.currentIndex} direction=$direction pending=$pendingIndexChange"
            )
            return
        }
        isTransitioning = true
        pendingIndexChange = direction

        try {
            // 检查是否滑到最后一张
            val isLastCard = direction > 0 && p.currentIndex >= p.items.lastIndex

            if (isLastCard) {
                // 滑动到完成页面：使用平滑的淡出效果，无需显示斜着的卡片
                // 继续跟随手指拖动的方向，但更平滑
                val currentX = dragOffsetX.value
                val targetX = if (currentX < 0) -screenWidthPx * 0.3f else screenWidthPx * 0.3f
                
                // 更短、更平滑的过渡动画
                scope.launch { 
                    dragOffsetX.animateTo(
                        targetX, 
                        tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) 
                }
                scope.launch { 
                    dragAlpha.animateTo(
                        0f, 
                        tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) 
                }
                scope.launch { 
                    dragScale.animateTo(
                        0.95f, 
                        tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) 
                }
                // 保持当前旋转，不额外旋转
                
                kotlinx.coroutines.delay(100)

                // 通知进入完成页面
                p.onIndexChange(p.currentIndex + 1)

                // 重置状态
                dragOffsetX.snapTo(0f)
                dragOffsetY.snapTo(0f)
                dragRotation.snapTo(0f)
                dragAlpha.snapTo(1f)
                dragScale.snapTo(1f)
            } else {
                // 正常的洗牌动画
                val targetX = if (direction > 0) -baseOffsetPx else baseOffsetPx
                val targetRotation = if (direction > 0) -8f else 8f
                
                // 使用更丝滑的缓动曲线
                val smoothEasing = androidx.compose.animation.core.FastOutSlowInEasing
                scope.launch { dragOffsetX.animateTo(targetX, tween(shuffleAnimDuration, easing = smoothEasing)) }
                scope.launch { dragOffsetY.animateTo(0f, tween(shuffleAnimDuration, easing = smoothEasing)) }
                scope.launch { dragRotation.animateTo(targetRotation, tween(shuffleAnimDuration, easing = smoothEasing)) }

                kotlinx.coroutines.delay(shuffleAnimDuration.toLong() / 2)

                // 计算新索引
                val newIndex = when {
                    direction > 0 -> p.currentIndex + 1
                    direction < 0 && hasPrev -> p.currentIndex - 1
                    else -> p.currentIndex
                }

                if (newIndex != p.currentIndex) {
                    p.onIndexChange(newIndex)
                }

                dragOffsetX.snapTo(0f)
                dragOffsetY.snapTo(0f)
                dragRotation.snapTo(0f)
                dragAlpha.snapTo(1f)
            }
        } finally {
            // 确保无论如何都重置状态，避免动画锁死
            isTransitioning = false
            lockedDirection = SwipeDirection.NONE
            breathScale = 0f
        }
    }

    /**
     * 执行删除动画 - macOS 神奇效果（向上吸入）
     * 
     * 使用 Genie 效果将卡片吸入回收站按钮
     * 效果为"下宽上窄"，目标点在回收站按钮下侧边框的中心点
     * 
     * 使用 try-finally 确保状态正确重置
     */
    suspend fun executeDeleteAnimation(playHaptic: Boolean) {
        val item = currentItem ?: return
        // NAS 条目没有本机 Uri（Genie 动画要按 Uri 解码），走同一条动画的 fallback 分支。
        val currentImg = item.localImage
        
        try {
            // 触发震动反馈
            if (p.enableSwipeHaptics && playHaptic) {
                HapticFeedback.heavyTap(context)
            }
            
            // 计算目标位置（回收站按钮中心点）
            // 需要将绝对坐标转换为相对于容器的坐标
            val fallbackTarget = if (containerBounds != Rect.Zero) {
                Offset(
                    x = containerBounds.left + containerBounds.width * 0.8f,
                    y = containerBounds.top + with(density) { 50.dp.toPx() }
                )
            } else {
                Offset.Zero
            }
            val target = computeTrashTargetInRoot(p.trashButtonBounds, fallbackTarget)
            val targetCenterX = target.x
            val targetCenterY = target.y
            
            // 使用预加载的 Bitmap（在上滑方向锁定时已开始加载）
            var bitmap = preloadedDeleteBitmap
            if (bitmap == null && isPreloadingDelete) {
                // 等待预加载完成（最多 100ms）
                val startWait = SystemClock.uptimeMillis()
                while (bitmap == null && isPreloadingDelete && SystemClock.uptimeMillis() - startWait < 100) {
                    kotlinx.coroutines.delay(10)
                    bitmap = preloadedDeleteBitmap
                }
            }
            
            // 如果预加载失败或超时，快速加载一个（NAS 条目没有本机 Uri，直接走 fallback 动画）
            if (bitmap == null && currentImg != null) {
                val maxSize = 300
                val scale = minOf(maxSize / topCardBounds.width.coerceAtLeast(1f), maxSize / topCardBounds.height.coerceAtLeast(1f), 1f)
                val bitmapWidth = (topCardBounds.width * scale).toInt().coerceAtLeast(50)
                val bitmapHeight = (topCardBounds.height * scale).toInt().coerceAtLeast(50)
                
                bitmap = withContext(Dispatchers.IO) {
                    createGenieBitmapFast(context, currentImg.uri, bitmapWidth, bitmapHeight)
                }
            }
            
            // 清除预加载状态
            preloadedDeleteBitmap = null
            isPreloadingDelete = false
            
            // 将卡片的绝对坐标转换为相对于容器的坐标
            // 重要：加上当前的拖动偏移量，让 Genie 动画从实际松手位置开始，而非卡片原始位置
            val currentDragX = dragOffsetX.value
            val currentDragY = dragOffsetY.value
            val relativeSourceBounds = Rect(
                left = topCardBounds.left + currentDragX,
                top = topCardBounds.top + currentDragY,
                right = topCardBounds.right + currentDragX,
                bottom = topCardBounds.bottom + currentDragY
            )
            
            if (bitmap != null) {
                // 隐藏原始卡片
                dragAlpha.snapTo(0f)
                
                // 启动Genie网格变形动画（向上吸入，下宽上窄）
                p.genieController.startAnimation(
                    bitmap = bitmap,
                    sourceBounds = relativeSourceBounds,
                    targetX = targetCenterX,
                    targetY = targetCenterY,
                    screenHeight = screenHeightPx,
                    direction = GenieDirection.UP,  // 向上吸入
                    durationMs = genieAnimDuration,
                    onComplete = {
                        // 执行删除回调（统一模型：本机那张由 DeckScreen 走回收站，NAS 走隔离）
                        p.onRemove(item)
                    }
                )
            } else {
                // 如果加载Bitmap失败，使用简单的缩放淡出动画作为fallback
                val animDuration = 400
                val easeInOut = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                
                val finalOffsetX = targetCenterX - topCardBounds.center.x
                val finalOffsetY = targetCenterY - topCardBounds.center.y
                
                scope.launch { dragOffsetX.animateTo(finalOffsetX, tween(animDuration, easing = easeInOut)) }
                scope.launch { dragOffsetY.animateTo(finalOffsetY, tween(animDuration, easing = easeInOut)) }
                scope.launch { dragScale.animateTo(0.05f, tween(animDuration, easing = easeInOut)) }
                scope.launch { dragAlpha.animateTo(0f, tween(animDuration, easing = easeInOut)) }
                
                kotlinx.coroutines.delay(animDuration.toLong())
                p.onRemove(item)
            }
        } finally {
            // 确保状态正确重置
            dragOffsetX.snapTo(0f)
            dragOffsetY.snapTo(0f)
            dragRotation.snapTo(0f)
            dragAlpha.snapTo(1f)
            dragScale.snapTo(1f)
            lockedDirection = SwipeDirection.NONE
            breathScale = 0f
        }
    }

    /**
     * 等待并获取选中标签的最新测量位置
     */
    /**
     * 等待并获取选中标签的位置
     * 
     * 优化策略：
     * - 优先返回"新鲜"的位置（在最后一次切换标签之后更新的）
     * - 如果位置有效但不新鲜，最多等待 50ms 后返回
     * - 避免因 isFresh 条件永远不满足而导致的长时间卡顿
     */
    suspend fun resolveTagBounds(
        targetIndex: Int,
        timeoutMs: Long
    ): Rect? {
        val start = SystemClock.uptimeMillis()
        var lastValidRect: Rect? = null
        var foundValidRectAt: Long? = null

        while (SystemClock.uptimeMillis() - start < timeoutMs) {
            val tagPosition = latestTagPositions[targetIndex]
            if (tagPosition != null && tagPosition.coordinates.isAttached) {
                val rect = tagPosition.coordinates.boundsInRoot()
                if (rect != Rect.Zero) {
                    val isFresh = tagPosition.updatedAt >= lastSelectionChangeAt
                    // 如果位置新鲜，立即返回
                    if (isFresh) {
                        return rect
                    }
                    // 位置有效但不新鲜，记录下来
                    if (lastValidRect == null) {
                        lastValidRect = rect
                        foundValidRectAt = SystemClock.uptimeMillis()
                    } else {
                        lastValidRect = rect
                    }
                    // 如果已经找到有效位置超过 50ms，直接返回
                    // 避免因 isFresh 条件一直不满足而导致的长时间等待
                    if (foundValidRectAt != null && SystemClock.uptimeMillis() - foundValidRectAt > 50L) {
                        return lastValidRect
                    }
                }
            }
            kotlinx.coroutines.delay(16)
        }

        return lastValidRect
    }

    /**
     * 执行归类动画 - macOS Genie 液体吸入效果
     * 
     * 使用Canvas.drawBitmapMesh实现真正的网格变形效果：
     * 图像底部收缩为一个点，呈现漏斗状并带有S形弯曲
     * 
     * 索引说明：
     * - 索引0：新建图集按钮
     * - 索引1+：对应 p.albums[index - 1]
     * 
     * 使用 try-finally 确保状态正确重置
     * 
     * @param targetIndex 目标标签索引
     */
    suspend fun executeGenieAnimation(targetIndex: Int) {
        try {
            val currentImg = currentImage
            if (currentImg == null) {
                // 没有图片时直接返回，finally 块会重置状态
                return
            }
            
            // 获取目标相册（索引0是新建按钮，索引1+是相册）
            val isCreateNew = targetIndex == 0
            val targetAlbum = if (!isCreateNew && targetIndex > 0 && targetIndex <= p.albums.size) {
                p.albums[targetIndex - 1]
            } else null
            // 触发震动反馈
            if (p.enableSwipeHaptics) {
                HapticFeedback.heavyTap(context)
            }

            // 获取标签位置，使用较短的超时时间避免卡顿
            // 如果刚切换过标签，稍微等久一点让位置更新
            val now = SystemClock.uptimeMillis()
            val shouldWaitLonger = now - lastSelectionChangeAt < 100L
            val tagBounds = resolveTagBounds(
                targetIndex = targetIndex,
                timeoutMs = if (shouldWaitLonger) 150L else 80L
            )
            
            // 计算目标位置
            // 重要：需要将绝对坐标（boundsInRoot）转换为相对于容器的坐标
            val fallbackTarget = if (containerBounds != Rect.Zero) {
                val tagEstimatedWidth = with(density) { 65.dp.toPx() }
                val tagSpacing = with(density) { 12.dp.toPx() }
                val listPadding = with(density) { 24.dp.toPx() }
                val tagsStartX = containerBounds.left + listPadding
                Offset(
                    x = tagsStartX + targetIndex * (tagEstimatedWidth + tagSpacing) + tagEstimatedWidth / 2f,
                    y = containerBounds.bottom - with(density) { 80.dp.toPx() }
                )
            } else {
                Offset.Zero
            }
            val target = computeTagTargetInRoot(tagBounds, fallbackTarget)
            val targetCenterX = target.x
            val targetCenterY = target.y
            
            // 使用预加载的 Bitmap（在进入归类模式时已开始加载）
            // 如果预加载还没完成，等待一小段时间；如果仍未完成则回退到快速加载
            var bitmap = preloadedBitmap
            if (bitmap == null && isPreloading) {
                // 等待预加载完成（最多 100ms）
                val startWait = SystemClock.uptimeMillis()
                while (bitmap == null && isPreloading && SystemClock.uptimeMillis() - startWait < 100) {
                    kotlinx.coroutines.delay(10)
                    bitmap = preloadedBitmap
                }
            }
            
            // 如果预加载失败或超时，快速加载一个
            if (bitmap == null) {
                val maxSize = 300
                val scale = minOf(maxSize / topCardBounds.width.coerceAtLeast(1f), maxSize / topCardBounds.height.coerceAtLeast(1f), 1f)
                val bitmapWidth = (topCardBounds.width * scale).toInt().coerceAtLeast(50)
                val bitmapHeight = (topCardBounds.height * scale).toInt().coerceAtLeast(50)
                
                bitmap = withContext(Dispatchers.IO) {
                    createGenieBitmapFast(context, currentImg.uri, bitmapWidth, bitmapHeight)
                }
            }
            
            // 清除预加载状态（bitmap 已被使用）
            preloadedBitmap = null
            isPreloading = false
            
            // 将卡片的绝对坐标转换为相对于容器的坐标
            // 重要：加上当前的拖动偏移量，让 Genie 动画从实际松手位置开始，而非卡片原始位置
            val currentDragX = dragOffsetX.value
            val currentDragY = dragOffsetY.value
            val relativeSourceBounds = Rect(
                left = topCardBounds.left + currentDragX,
                top = topCardBounds.top + currentDragY,
                right = topCardBounds.right + currentDragX,
                bottom = topCardBounds.bottom + currentDragY
            )
            
            if (bitmap != null) {
                // 隐藏原始卡片
                dragAlpha.snapTo(0f)
                
                // 启动Genie网格变形动画
                p.genieController.startAnimation(
                    bitmap = bitmap,
                    sourceBounds = relativeSourceBounds,
                    targetX = targetCenterX,
                    targetY = targetCenterY,
                    screenHeight = screenHeightPx,
                    durationMs = genieAnimDuration,
                    onComplete = {
                        // 执行归类回调
                        if (!isCreateNew && targetAlbum != null) {
                            p.onClassifyToAlbum?.invoke(currentImg, targetAlbum)
                        } else {
                            p.onCreateNewAlbum?.invoke(currentImg)
                        }
                    }
                )
            } else {
                // 如果加载Bitmap失败，使用简单的缩放淡出动画作为fallback
                val finalOffsetX = targetCenterX - topCardBounds.center.x
                val finalOffsetY = targetCenterY - topCardBounds.center.y
                
                scope.launch { dragOffsetX.animateTo(finalOffsetX, tween(genieAnimDuration)) }
                scope.launch { dragOffsetY.animateTo(finalOffsetY, tween(genieAnimDuration)) }
                scope.launch { dragScale.animateTo(0.05f, tween(genieAnimDuration)) }
                scope.launch { dragAlpha.animateTo(0f, tween(genieAnimDuration)) }
                
                kotlinx.coroutines.delay(genieAnimDuration.toLong())
                
                if (!isCreateNew && targetAlbum != null) {
                    p.onClassifyToAlbum?.invoke(currentImg, targetAlbum)
                } else {
                    p.onCreateNewAlbum?.invoke(currentImg)
                }
            }
        } finally {
            // 确保状态正确重置
            dragOffsetX.snapTo(0f)
            dragOffsetY.snapTo(0f)
            dragRotation.snapTo(0f)
            dragAlpha.snapTo(1f)
            dragScale.snapTo(1f)
            lockedDirection = SwipeDirection.NONE
            breathScale = 0f
            isClassifyMode = false
            selectedAlbumIndex = 0
            lastSelectionChangeAt = SystemClock.uptimeMillis()
            classifyStartX = 0f
            lastSelectedIndex = -1
            p.onClassifyModeChange?.invoke(false)
        }
    }

    Box(
        modifier = p.modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .onGloballyPositioned { coordinates ->
                containerBounds = coordinates.boundsInRoot()
            },
        contentAlignment = Alignment.Center
    ) {
        // ========== 底层卡片 (Prev) ==========
        // 只有当有前一张图片时才显示，少量图片时不显示 Placeholder 避免视觉混乱
        if (prevItem != null && hasPrev) {
            key(prevItem.key) {
                DeckCardView(
                    item = prevItem,
                    p = p,
                    modifier = Modifier
                        .zIndex(0f)
                        .fillMaxWidth(0.85f)
                        .aspectRatio(actualCardAspectRatio)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin.Center
                            scaleX = 0.90f + breathScale * 0.01f
                            scaleY = 0.90f + breathScale * 0.01f
                            translationX = -baseOffsetPx
                            rotationZ = -8f
                        },
                    cornerRadius = 16.dp,
                    elevation = 4.dp
                )
            }
        } else if (p.items.size >= 3) {
            // 只有当图片数量 >= 3 时才显示 Placeholder，营造堆叠效果
            ImageCardPlaceholder(
                modifier = Modifier
                    .zIndex(0f)
                    .fillMaxWidth(0.85f)
                    .aspectRatio(actualCardAspectRatio)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = 0.90f
                        scaleY = 0.90f
                        translationX = -baseOffsetPx
                        rotationZ = -8f
                    },
                cornerRadius = 16.dp,
                elevation = 4.dp
            )
        }

        // ========== 中层卡片 (Next) ==========
        // 只有当有下一张图片时才显示，少量图片时不显示 Placeholder
        if (nextItem != null && hasNext) {
            key(nextItem.key) {
                DeckCardView(
                    item = nextItem,
                    p = p,
                    modifier = Modifier
                        .zIndex(1f)
                        .fillMaxWidth(0.85f)
                        .aspectRatio(actualCardAspectRatio)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin.Center
                            scaleX = 0.95f + breathScale * 0.01f
                            scaleY = 0.95f + breathScale * 0.01f
                            translationX = baseOffsetPx
                            rotationZ = 8f
                        },
                    cornerRadius = 16.dp,
                    elevation = 6.dp
                )
            }
        } else if (p.items.size >= 3) {
            // 只有当图片数量 >= 3 时才显示 Placeholder
            ImageCardPlaceholder(
                modifier = Modifier
                    .zIndex(1f)
                    .fillMaxWidth(0.85f)
                    .aspectRatio(actualCardAspectRatio)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = 0.95f
                        scaleY = 0.95f
                        translationX = baseOffsetPx
                        rotationZ = 8f
                    },
                cornerRadius = 16.dp,
                elevation = 6.dp
            )
        }

        // ========== 顶层卡片 (Current) - 可交互 ==========
        if (currentItem != null) {
            key(currentItem.key) {
                val velocityTracker = remember { VelocityTracker() }

                DeckCardView(
                    item = currentItem,
                    p = p,
                    modifier = Modifier
                        .zIndex(if (isTransitioning && pendingIndexChange != 0) -1f else 2f)
                        // r831（无障碍）：牌堆是唯一「只有手势、没有按钮替代路径」的页面 —— TalkBack 用户
                        // 到这里完全没法操作。这里挂：位置朗读 + 五个自定义动作（保留/隔离/打开大图/归类/撤销）。
                        // 只报位置、不报文件名（用户拍板：文件名含拍摄场景暗示，隐私上更暴露）。
                        .semantics(mergeDescendants = true) {
                            contentDescription = context.getString(
                                com.tabula.v3.R.string.deck_card_position,
                                p.currentIndex + 1, p.items.size
                            )
                            val actions = mutableListOf<CustomAccessibilityAction>()
                            // 保留 = 与手指「下一张」同一条路径（同样写入已看过）
                            actions += CustomAccessibilityAction(context.getString(com.tabula.v3.R.string.deck_action_keep)) {
                                p.onIndexChange(p.currentIndex + 1); true
                            }
                            actions += CustomAccessibilityAction(context.getString(com.tabula.v3.R.string.deck_action_quarantine)) {
                                p.onRemove(currentItem); true
                            }
                            if (p.onCardClick != null) {
                                actions += CustomAccessibilityAction(context.getString(com.tabula.v3.R.string.deck_action_open)) {
                                    p.onCardClick?.invoke(
                                        currentItem,
                                        SourceRect(
                                            x = topCardBounds.left,
                                            y = topCardBounds.top,
                                            width = topCardBounds.width,
                                            height = topCardBounds.height,
                                            cornerRadius = 16f
                                        )
                                    )
                                    true
                                }
                            }
                            // 归类：只在接了下滑弹层的模式（LIST_POPUP）下提供 —— 那个弹层本身可被 TalkBack 读。
                            // SWIPE_AUTO 模式底部有可点的标签 chip，不需要这条。
                            if (p.onDownSwipeTrigger != null) {
                                actions += CustomAccessibilityAction(context.getString(com.tabula.v3.R.string.deck_action_classify)) {
                                    p.onDownSwipeTrigger?.invoke(); true
                                }
                            }
                            if (p.onUndoPrevious != null) {
                                actions += CustomAccessibilityAction(context.getString(com.tabula.v3.R.string.deck_action_undo)) {
                                    p.onUndoPrevious?.invoke(); true
                                }
                            }
                            customActions = actions
                        }
                        .fillMaxWidth(0.85f)
                        .aspectRatio(actualCardAspectRatio)
                        .onGloballyPositioned { coordinates ->
                            topCardBounds = coordinates.boundsInRoot()
                        }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin.Center
                            translationX = dragOffsetX.value
                            translationY = dragOffsetY.value
                            rotationZ = dragRotation.value
                            alpha = dragAlpha.value
                            scaleX = dragScale.value
                            scaleY = dragScale.value
                        }
                        .pointerInput(p.currentIndex) {
                            detectTapGestures(
                                onTap = {
                                    // 只有没有发生拖动时才触发点击
                                    if (!hasDragged && p.onCardClick != null) {
                                        val sourceRect = SourceRect(
                                            x = topCardBounds.left,
                                            y = topCardBounds.top,
                                            width = topCardBounds.width,
                                            height = topCardBounds.height,
                                            cornerRadius = 16f
                                        )
                                        p.onCardClick(currentItem, sourceRect)
                                    }
                                }
                            )
                        }
                        .pointerInput(p.currentIndex, p.albums) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    hasDragged = false
                                    accumulatedDragDistance = 0f  // 重置累计距离
                                    velocityTracker.resetTracking()
                                    swipeThresholdHapticTriggered = false
                                    deleteThresholdHapticTriggered = false
                                    classifyThresholdHapticTriggered = false
                                    
                                    // 记录滑动起始时间和位置（用于自定义速度计算）
                                    dragStartTime = System.currentTimeMillis()
                                    dragStartOffsetX = startOffset.x
                                    dragStartOffsetY = startOffset.y
                                    
                                    // 性能优化：滑动开始时暂停预加载和启用快速检测模式
                                    preloadingManager.pause()
                                    com.tabula.v3.data.repository.ImageFeatureDetector.setFastMode(true)
                                    
                                    // 采集滑动起点（用于拇指侧检测）
                                    p.onSwipeStart?.invoke(
                                        startOffset.x / size.width.toFloat(),
                                        startOffset.y / size.height.toFloat()
                                    )
                                    debugCardStackLog(
                                        "dragStart shuffle idx=${p.currentIndex} key=${currentItem.key} " +
                                            "trans=$isTransitioning locked=$lockedDirection hasPrev=$hasPrev hasNext=$hasNext"
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    
                                    // 累计拖动距离，超过阈值才标记为有效拖动
                                    accumulatedDragDistance += kotlin.math.sqrt(
                                        dragAmount.x * dragAmount.x + dragAmount.y * dragAmount.y
                                    )
                                    if (accumulatedDragDistance > minDragDistance) {
                                        hasDragged = true
                                    }

                                    if (lockedDirection == SwipeDirection.NONE) {
                                        val totalDx = abs(dragOffsetX.value + dragAmount.x)
                                        val totalDy = abs(dragOffsetY.value + dragAmount.y)
                                        val totalDistance = kotlin.math.sqrt(totalDx * totalDx + totalDy * totalDy)

                                        // 改进：需要最小滑动距离才开始判定方向，避免微小抖动误判
                                        val minLockDistance = 15f  // 最小锁定距离
                                        
                                        // 判断滑动方向：使用角度判定，更精确
                                        // 垂直方向：Y 位移 > X 位移 * 1.73（约 60° 角内）
                                        // 水平方向：X 位移 > Y 位移 * 1.73（约 30° 角内）
                                        if (totalDistance > minLockDistance) {
                                            val verticalRatio = 1.73f  // tan(60°) ≈ 1.73
                                            
                                            if (totalDy > totalDx * verticalRatio && dragOffsetY.value + dragAmount.y < 0) {
                                                // 明显向上滑动
                                                lockedDirection = SwipeDirection.UP
                                            } else if (totalDy > totalDx * verticalRatio && 
                                                       dragOffsetY.value + dragAmount.y > 0 && 
                                                       (p.enableDownSwipeClassify || p.onDownSwipeTrigger != null)) {
                                                // 明显向下滑动，且启用下滑功能
                                                lockedDirection = SwipeDirection.DOWN
                                            } else if (totalDx > totalDy * 0.58f) {
                                                // X 位移占优势（tan(30°) ≈ 0.58），锁定为水平
                                                lockedDirection = SwipeDirection.HORIZONTAL
                                            }
                                        }
                                    }

                                    // 使用 UNDISPATCHED 避免每帧创建协程的调度开销
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        when (lockedDirection) {
                                            SwipeDirection.UP -> {
                                                val newY = (dragOffsetY.value + dragAmount.y).coerceAtMost(0f)
                                                dragOffsetY.snapTo(newY)
                                                dragOffsetX.snapTo(dragOffsetX.value + dragAmount.x * 0.3f)
                                                
                                                // 尽早开始预加载（方向锁定后立即开始）
                                                if (!isPreloadingDelete && preloadedDeleteBitmap == null) {
                                                    preloadBitmapForDelete()
                                                }
                                                
                                                // 达到删除阈值时触发振动
                                                if (p.enableSwipeHaptics &&
                                                    !deleteThresholdHapticTriggered &&
                                                    -newY > deleteThresholdPx
                                                ) {
                                                    deleteThresholdHapticTriggered = true
                                                    HapticFeedback.heavyTap(context)
                                                }
                                                
                                                // 取消删除时触发振动（向下滑动回到阈值以下）
                                                if (p.enableSwipeHaptics &&
                                                    deleteThresholdHapticTriggered &&
                                                    -newY <= deleteThresholdPx
                                                ) {
                                                    deleteThresholdHapticTriggered = false
                                                    HapticFeedback.lightTap(context, throttle = true)
                                                }
                                            }
                                            SwipeDirection.DOWN -> {
                                                // 下滑归类模式
                                                val newY = (dragOffsetY.value + dragAmount.y).coerceAtLeast(0f)
                                                dragOffsetY.snapTo(newY)
                                                dragOffsetX.snapTo(dragOffsetX.value + dragAmount.x * 0.7f)
                                                
                                                // LIST_POPUP 模式：下滑触发弹层
                                                if (p.onDownSwipeTrigger != null && !p.enableDownSwipeClassify) {
                                                    // 达到阈值时触发弹层并重置卡片
                                                    if (newY > classifyThresholdPx && !classifyThresholdHapticTriggered) {
                                                        classifyThresholdHapticTriggered = true
                                                        if (p.enableSwipeHaptics) {
                                                            HapticFeedback.mediumTap(context)
                                                        }
                                                        // 触发弹层
                                                        p.onDownSwipeTrigger.invoke()
                                                        // 重置卡片位置（不重置 classifyThresholdHapticTriggered，避免持续触发振动）
                                                        scope.launch {
                                                            lockedDirection = SwipeDirection.NONE
                                                            dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                                        }
                                                        scope.launch {
                                                            dragOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                                        }
                                                    }
                                                    return@launch
                                                }
                                                
                                                // 尽早开始预加载（方向锁定后立即开始）
                                                // 这样在用户达到归类阈值之前，bitmap 可能已经加载完成
                                                if (!isPreloading && preloadedBitmap == null) {
                                                    preloadBitmapForGenie()
                                                }
                                                
                                                // 进入归类模式（第一阈值）
                                                // 注意：不在这里触发 p.onSelectedIndexChange，由下面的 2D 选择逻辑统一处理
                                                // 避免快速滑动时连续触发两次回调导致卡顿
                                                val justEnteredClassifyMode = newY > classifyThresholdPx && !isClassifyMode
                                                if (justEnteredClassifyMode) {
                                                    // 立即更新内部状态
                                                    isClassifyMode = true
                                                    classifyStartX = dragOffsetX.value  // 记录进入归类模式时的X位置
                                                    classifyStartY = newY               // 记录进入归类模式时的Y位置
                                                    // 默认选中第一个相册（索引1），因为索引0是新建按钮
                                                    val defaultIndex = if (p.albums.isNotEmpty()) 1 else 0
                                                    selectedAlbumIndex = defaultIndex
                                                    lastSelectionChangeAt = SystemClock.uptimeMillis()
                                                    lastSelectedIndex = defaultIndex
                                                    classifyThresholdHapticTriggered = true
                                                    
                                                    // 只触发归类模式变化，不触发索引变化
                                                    // 索引变化由下面的 2D 选择逻辑统一处理
                                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                        p.onClassifyModeChange?.invoke(true)
                                                        if (p.enableSwipeHaptics) {
                                                            HapticFeedback.mediumTap(context)
                                                        }
                                                    }
                                                }
                                                
                                                // 允许用户向上拖动取消归类模式
                                                if (isClassifyMode && newY < classifyExitThresholdPx) {
                                                    isClassifyMode = false
                                                    classifyThresholdHapticTriggered = false
                                                    selectedAlbumIndex = 0
                                                    classifyStartY = 0f
                                                    lastSelectionChangeAt = SystemClock.uptimeMillis()
                                                    lastSelectedIndex = -1
                                                    
                                                    // 异步触发外部回调和振动（使用节流的振动）
                                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                        p.onClassifyModeChange?.invoke(false)
                                                        if (p.enableSwipeHaptics) {
                                                            HapticFeedback.lightTap(context, throttle = true)
                                                        }
                                                    }
                                                    
                                                    // 清理预加载的 bitmap（检查是否已回收，避免重复回收）
                                                    preloadedBitmap?.let { bitmap ->
                                                        if (!bitmap.isRecycled) {
                                                            bitmap.recycle()
                                                        }
                                                    }
                                                    preloadedBitmap = null
                                                    isPreloading = false
                                                }
                                                
                                                // 归类模式下：2D 自由选择逻辑（性能优化版）
                                                if (isClassifyMode) {
                                                    // 性能优化：使用节流机制，避免每帧都更新索引
                                                    val currentTime = SystemClock.uptimeMillis()
                                                    val shouldCalculate = justEnteredClassifyMode || 
                                                        (currentTime - lastIndexUpdateTime >= indexUpdateThrottleMs)
                                                    
                                                    if (shouldCalculate) {
                                                        // 快速计算新索引（内联计算，避免函数调用开销）
                                                        val relativeX = dragOffsetX.value - classifyStartX
                                                        val relativeY = newY - classifyStartY
                                                        val colOffset = (relativeX / tagSwitchDistanceXPx).toInt()
                                                        val rowOffset = (relativeY / tagSwitchDistanceYPx).toInt()
                                                        
                                                        // 默认起始位置：第一个相册（索引1）
                                                        val defaultIndex = if (p.albums.isNotEmpty()) 1 else 0
                                                        val startRow = defaultIndex / p.tagsPerRow
                                                        val startCol = defaultIndex % p.tagsPerRow
                                                        
                                                        // 计算新的行列并限制范围
                                                        val totalRows = (totalTags + p.tagsPerRow - 1) / p.tagsPerRow
                                                        val newCol = (startCol + colOffset).coerceIn(0, p.tagsPerRow - 1)
                                                        val newRow = (startRow + rowOffset).coerceIn(0, totalRows - 1)
                                                        val newIndex = (newRow * p.tagsPerRow + newCol).coerceIn(0, totalTags - 1)
                                                        
                                                        // 只有索引真正变化时才更新状态
                                                        if (newIndex != lastCalculatedIndex || justEnteredClassifyMode) {
                                                            lastCalculatedIndex = newIndex
                                                            lastIndexUpdateTime = currentTime
                                                            
                                                            // 检查是否需要更新外部状态
                                                            if (newIndex != selectedAlbumIndex || justEnteredClassifyMode) {
                                                                val shouldVibrate = p.enableSwipeHaptics && 
                                                                    newIndex != lastSelectedIndex && 
                                                                    !justEnteredClassifyMode
                                                                selectedAlbumIndex = newIndex
                                                                lastSelectionChangeAt = currentTime
                                                                lastSelectedIndex = newIndex
                                                                
                                                                // 异步触发外部回调和振动（使用节流的振动）
                                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                                    p.onSelectedIndexChange?.invoke(newIndex)
                                                                    if (shouldVibrate) {
                                                                        HapticFeedback.lightTap(context, throttle = true)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                
                                                // 移除下滑缩放效果，避免性能开销
                                                // val scaleProgress = (newY / (screenHeightPx * 0.2f)).coerceIn(0f, 1f)
                                                // dragScale.snapTo(1f - scaleProgress * 0.1f)
                                            }
                                            SwipeDirection.HORIZONTAL -> {
                                                val newX = dragOffsetX.value + dragAmount.x
                                                dragOffsetX.snapTo(newX)
                                                dragOffsetY.snapTo(dragOffsetY.value + dragAmount.y * 0.2f)
                                                if (p.enableSwipeHaptics &&
                                                    !swipeThresholdHapticTriggered &&
                                                    abs(newX) > swipeThresholdPx
                                                ) {
                                                    swipeThresholdHapticTriggered = true
                                                    HapticFeedback.mediumTap(context)
                                                }
                                            }
                                            else -> {
                                                dragOffsetX.snapTo(dragOffsetX.value + dragAmount.x)
                                                dragOffsetY.snapTo(dragOffsetY.value + dragAmount.y)
                                            }
                                        }

                                        // 旋转效果（归类模式下减弱）
                                        val rotationFactor = if (lockedDirection == SwipeDirection.DOWN) 0.3f else 1f
                                        val rotation = (dragOffsetX.value / screenWidthPx) * 15f * rotationFactor
                                        dragRotation.snapTo(rotation.coerceIn(-20f, 20f))

                                        breathScale = (abs(dragOffsetX.value) / swipeThresholdPx).coerceIn(0f, 1f)
                                    }
                                },
                                onDragEnd = {
                                    isDragging = false
                                    val trackerVelocity = velocityTracker.calculateVelocity()
                                    
                                    // 自定义速度计算（解决 VelocityTracker 快速滑动时 speed rezero 的问题）
                                    val elapsedTime = System.currentTimeMillis() - dragStartTime
                                    val customVelocityX = if (elapsedTime > 0) {
                                        (dragOffsetX.value * 1000f) / elapsedTime  // 转换为 px/s
                                    } else 0f
                                    val customVelocityY = if (elapsedTime > 0) {
                                        (dragOffsetY.value * 1000f) / elapsedTime
                                    } else 0f
                                    
                                    // 取 VelocityTracker 和自定义计算的较大值
                                    val velocityX = if (abs(customVelocityX) > abs(trackerVelocity.x)) customVelocityX else trackerVelocity.x
                                    val velocityY = if (abs(customVelocityY) > abs(trackerVelocity.y)) customVelocityY else trackerVelocity.y

                                    debugCardStackLog(
                                        "dragEnd shuffle idx=${p.currentIndex} locked=$lockedDirection " +
                                            "dx=${dragOffsetX.value} dy=${dragOffsetY.value} " +
                                            "vX=$velocityX vY=$velocityY trans=$isTransitioning classify=$isClassifyMode"
                                    )
                                    
                                    // 性能优化：滑动结束时恢复预加载和禁用快速检测模式
                                    preloadingManager.resume()
                                    com.tabula.v3.data.repository.ImageFeatureDetector.setFastMode(false)

                                    scope.launch {
                                        when (lockedDirection) {
                                            SwipeDirection.UP -> {
                                                if (abs(dragOffsetY.value) > deleteThresholdPx ||
                                                    abs(velocityY) > velocityThreshold
                                                ) {
                                                    executeDeleteAnimation(playHaptic = !deleteThresholdHapticTriggered)
                                                } else {
                                                    resetDragState()
                                                }
                                            }
                                            SwipeDirection.DOWN -> {
                                                // 下滑归类处理
                                                if (isClassifyMode) {
                                                    // 执行Genie动画，归类到选中的标签
                                                    executeGenieAnimation(selectedAlbumIndex)
                                                } else {
                                                    resetDragState()
                                                }
                                            }
                                            SwipeDirection.HORIZONTAL -> {
                                                val triggered = abs(dragOffsetX.value) > swipeThresholdPx ||
                                                        abs(velocityX) > velocityThreshold

                                                if (triggered) {
                                                    // dragOffsetX > 0 表示卡片向右移动（手指向右滑），对应"上一张"
                                                    // dragOffsetX < 0 表示卡片向左移动（手指向左滑），对应"下一张"
                                                    val direction = if (dragOffsetX.value > 0) -1 else 1
                                                    
                                                    // 向前滑(direction > 0)始终允许，即使超出边界（进入完成页）
                                                    // 向后滑(direction < 0)需要有上一张
                                                    if (direction > 0 || (direction < 0 && hasPrev)) {
                                                        if (p.enableSwipeHaptics && !swipeThresholdHapticTriggered) {
                                                            HapticFeedback.mediumTap(context)
                                                        }
                                                        executeShuffleAnimation(direction)
                                                    } else {
                                                        resetDragState()
                                                    }
                                                } else {
                                                    resetDragState()
                                                }
                                            }
                                            else -> {
                                                // 方向未锁定，但仍检查是否有快速滑动手势
                                                // 如果速度够快或位移够大，根据主要方向决定动作
                                                val absVelocityX = abs(velocityX)
                                                val absVelocityY = abs(velocityY)
                                                val absOffsetX = abs(dragOffsetX.value)
                                                val absOffsetY = abs(dragOffsetY.value)
                                                
                                                // 水平方向占优势且达到阈值（位移或速度）
                                                if ((absVelocityX > velocityThreshold || absOffsetX > swipeThresholdPx) &&
                                                    absVelocityX > absVelocityY && absOffsetX > absOffsetY) {
                                                    val direction = if (dragOffsetX.value > 0) -1 else 1
                                                    if (direction > 0 || (direction < 0 && hasPrev)) {
                                                        if (p.enableSwipeHaptics && !swipeThresholdHapticTriggered) {
                                                            HapticFeedback.mediumTap(context)
                                                        }
                                                        executeShuffleAnimation(direction)
                                                    } else {
                                                        resetDragState()
                                                    }
                                                } else {
                                                    resetDragState()
                                                }
                                            }
                                        }
                                        // 重置拖动标记
                                        hasDragged = false
                                    }
                                },
                                onDragCancel = {
                                    isDragging = false
                                    hasDragged = false
                                    debugCardStackLog(
                                        "dragCancel shuffle idx=${p.currentIndex} locked=$lockedDirection " +
                                            "dx=${dragOffsetX.value} dy=${dragOffsetY.value} trans=$isTransitioning"
                                    )
                                    scope.launch { resetDragState() }
                                }
                            )
                        },
                    cornerRadius = 16.dp,
                    elevation = 8.dp,
                    metadataLines = rememberItemMetadataLines(currentItem, p),
                    videoPlaying = videoPlaying,
                    onTogglePlay = if (currentItem.isVideo) {
                        { videoPlaying = !videoPlaying }
                    } else null
                )
            }
        }
        
        // ========== 固定标签点击模式：外部触发 Genie 动画 ==========
        LaunchedEffect(p.fixedTagTriggerIndex) {
            if (p.fixedTagTriggerIndex != null && !p.genieController.isAnimating) {
                // 预加载 bitmap（如果还没有）
                if (preloadedBitmap == null) {
                    preloadBitmapForGenie()
                    // 等待预加载完成（最多100ms）
                    var waitTime = 0
                    while (isPreloading && waitTime < 100) {
                        kotlinx.coroutines.delay(10)
                        waitTime += 10
                    }
                }
                // 执行 Genie 动画
                executeGenieAnimation(p.fixedTagTriggerIndex)
                // 通知外部动画完成
                p.onFixedTagAnimationComplete?.invoke()
            }
        }
        
        // ========== Genie Effect 覆盖层 ==========
    }
}
