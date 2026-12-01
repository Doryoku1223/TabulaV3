// task: viewer-split —— 刀二/三/四已把 SwipeableImagePage / RemoteViewerPage / 四个小件搬出本文件，
// 手势与渲染逻辑一字未改；本文件现在只留「状态模型 + 查看器主体 + 两条纯函数」。
package com.tabula.v3.ui.components

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.MediaInfo
import com.tabula.v3.ui.components.MediaInfoPill
import com.tabula.v3.ui.components.MediaInfoSheet
import com.tabula.v3.ui.util.findActivity
import kotlinx.coroutines.launch

/**
 * 可滑动查看器覆盖层状态（r745：单一条目列表）。
 *
 * 以前是 `images` / `remoteItems` 二选一，每个动作还要成对给两套回调；现在只有一条
 * [items]，条目自己说明数据来源（见 [ViewerItem]）：
 * - 本机项（[ViewerItem.Local]）走本地渲染器：HDR / 实况 / 视频 / 收藏。
 * - 远端项（[ViewerItem.Remote]）走远端渲染器：URL + 鉴权，`localUri` 有值时本地解码。
 *
 * @param items 条目列表（本机与远端可混排，按各自类型分派渲染器）
 * @param initialIndex 初始显示的条目索引
 * @param sourceRect 源卡片位置信息（用于容器变换动画）
 */
@androidx.compose.runtime.Immutable // r771：items 整份替换、从不原地改；标 Immutable 让内容相等的重建实例可被跳过重组（Bitmap 在 Entry 上，不在本 State 承诺范围）。
data class SwipeableViewerState(
    val items: List<ViewerItem>,
    val initialIndex: Int,
    val sourceRect: SourceRect = SourceRect()
)

/**
 * NAS 远端查看条目。url 由调用方用 NasSyncViewModel.urlFor 构造好，
 * 组件不依赖 ViewModel——与本地 ImageFile 一样只拿渲染需要的事实。
 */
data class RemoteViewerEntry(
    /** 稳定键，Pager 的 key 与信息面板的 remember 用它。 */
    val key: String,
    val displayName: String,
    val url: String,
    val authHeader: String? = null,
    /** 已知事实（大小/修改时间），信息面板直接采用，不为面板再发一次请求。 */
    val facts: FileFacts? = null,
    /** 宽/高，未知为 null（入场动画按 1:1 处理；调用方能拿到 EXIF 尺寸就传进来）。 */
    val aspectRatio: Float? = null,
    /** 网格/清单里已解出来的位图，点开立刻有画面；随条目传入，组件不关心来源。 */
    val preview: Bitmap? = null,
    /** 本地 content URI（手机独有等本机条目）。给了它就走本地管线，url/authHeader 不参与。 */
    val localUri: android.net.Uri? = null
)

/**
 * 可滑动的沉浸式图片查看器覆盖层 - 支持左右滑动切换图片
 *
 * 动画流程：
 * 1. 入场：从卡片位置展开到屏幕中央（原比例显示）
 * 2. 交互：左右滑动切换图片，双指缩放 + 双击放大
 * 3. 出场：从中央收缩回卡片原位置
 *
 * @param viewerState 查看器状态（图片列表 + 初始索引 + 源位置）
 * @param onDismiss 关闭回调
 * @param modifier 外部修饰符
 * @param showHdr 是否显示HDR
 * @param showMotionPhoto 是否显示动态照片
 * @param playMotionSound 是否播放动态照片声音
 * @param motionSoundVolume 动态照片声音音量
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwipeableViewerOverlay(
    viewerState: SwipeableViewerState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showHdr: Boolean = false,
    showMotionPhoto: Boolean = false,
    playMotionSound: Boolean = true,
    motionSoundVolume: Int = 100,
    /**
     * 底部动作槽（回收站的还原 / 彻底删除）。传了就渲染在当前页下方。
     * r745：入参统一成 [ViewerItem] —— 本机页取 `imageOrNull`，远端页取 `entryOrNull`。
     */
    actions: (@Composable (ViewerItem) -> Unit)? = null,
    /**
     * 牌堆同款处置手势（r179，opt-in）：**未缩放**时上滑 = 删除当前条目、下滑 = 归类整理。
     * 传了才启用 —— 回收站等自带动作槽的查看器不传，行为不变。
     * 删除的真正执行（softDeleteToRecycleBin + 列表更新）在调用方；这里只报当前条目。
     *
     * r745：本机 / 远端**共用这一套**。以前是 onDeleteImage / onDeleteEntry 两套，
     * 换数据源漏接一条就整条手势失效（r735/r736 实锤）。
     */
    onDelete: ((ViewerItem) -> Unit)? = null,
    /** 下滑归类：调用方弹 AlbumSelectionSheet 之类的选图集 UI。 */
    onClassify: ((ViewerItem) -> Unit)? = null,
    /**
     * r231：系统分享。传了就在当前页底部动作区上方多一枚「分享」。
     * 远端条目只有带 `localUri`（本地副本）时才出现按钮，不会「点了没反应」。
     */
    onShare: ((ViewerItem) -> Unit)? = null,
    /**
     * r565（收藏夹第一刀）：收藏切换（opt-in）。传了就在底部动作行多一枚心形胶囊
     * （与分享/信息胶囊同排，加宽不加高——见 ViewerActionPill 的注释）；
     * 收藏状态由调用方持有（AppPreferences.favoriteImageIds），组件只读回调不存状态。
     * 只对本机行生效——收藏键是 MediaStore _ID，远端项不猜。
     */
    isFavorite: ((ViewerItem) -> Boolean)? = null,
    onToggleFavorite: ((ViewerItem) -> Unit)? = null,
    /**
     * r304：上下滑提示条的文案 / 配色 / 图标。默认沿用本机页老观感（移入回收站 / 归类到图集）；
     * 远端三页传 [ViewerSwipeHints.nasQuarantine] 或 [ViewerSwipeHints.quarantine]。
     * task: i18n-cleanup —— 文案已进资源，默认值在 Composable 里用 LocalContext 解析。
     */
    swipeHints: ViewerSwipeHints = ViewerSwipeHints.local(LocalContext.current),
    /** r733（用户拍板「手机牌堆换共用查看器」）：翻页回调——每次 pager 换页时以新页索引回调，
     *  牌堆用它同步 currentIndex 并记 seen（ViewerOverlay 的 onPageChange 语义）。 */
    onPageChange: ((Int) -> Unit)? = null,
    /** r733：下滑保留回调——传了则下滑手势走「保留并前进」而不是归类
     *  （手机牌堆的下滑=保留；未传保持原归类语义，图库不受影响）。 */
    onKeep: ((ViewerItem) -> Unit)? = null,
    /**
     * r774：点按空白处是否关闭查看器。默认 true（老行为）。NAS 独有「上滑隔离后停在查看器
     * 自动翻下一张」时，回执胶囊带「撤销」浮在查看器之上——此期间传 false，避免点撤销
     * 被查看器的点按关闭抢走（r765 踩过的坑）。
     */
    dismissOnTap: Boolean = true
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val imageLoader = CoilSetup.getImageLoader(context)
    // r675：底部操作行（回收站「恢复 / 删除」）的实测高度；视频控制栏按它上移让位。
    var bottomActionsHeight by remember { mutableStateOf(0.dp) }

    val items = viewerState.items
    val initialIndex = viewerState.initialIndex
    // 统一序列：本地在前、远端在后（调用方一次只传一种，这里只为取页写法统一）。
    val totalCount = items.size

    // r304：远端页在查看器里把最后一项隔离 / 忽略 / 删除 / 还原掉之后，列表会变空。
    // 空列表继续渲染只剩一副黑壳，而旧写法 `initialIndex.coerceIn(0, total - 1)` 在
    // total = 0 时是空区间（直接抛 IllegalArgumentException）⇒ 这里直接收起回列表。
    if (totalCount == 0) {
        // r546：onDismiss 是调用方每次重组新建的 lambda，直接捕获会拿到**首次组合**那个。
        // rememberUpdatedState 保证回调永远是最新的一份。
        val latestDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
        LaunchedEffect(Unit) { latestDismiss() }
        return
    }
    // 容器尺寸
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    // 源位置信息
    val initialSourceRect = remember { viewerState.sourceRect }
    val isSourceValid = initialSourceRect.width > 0f && initialSourceRect.height > 0f
    
    val source = if (isSourceValid) {
        initialSourceRect
    } else {
        SourceRect(
            x = containerWidthPx / 2f - 100f,
            y = containerHeightPx / 2f - 150f,
            width = 200f,
            height = 300f,
            cornerRadius = 16f
        )
    }

    // Pager 状态 - 用于滑动切换图片
    val pagerState = rememberPagerState(
        initialPage = ViewerSwipePolicy.initialPage(initialIndex, totalCount),
        pageCount = { totalCount }
    )
    
    // 当前页面的缩放状态 - 用于控制 Pager 滑动
    var currentPageZoom by remember { mutableFloatStateOf(1f) }
    
    // 多指触摸状态 - 用于立即禁用 Pager 滑动，避免缩放回弹
    var isMultiTouchActive by remember { mutableStateOf(false) }
    
    // 当前显示的图片
    val currentIndex = pagerState.currentPage
    
    // 页面切换时重置状态，避免状态卡住
    LaunchedEffect(currentIndex) {
        // 切换到新页面时，重置多指触摸状态和缩放状态
        isMultiTouchActive = false
        currentPageZoom = 1f
        // r733：翻页回调（ViewerOverlay 的 onPageChange 语义迁移）。
        onPageChange?.invoke(currentIndex)
    }

    // ===== 牌堆同款处置手势（r179 / r202）=====
    // 垂直拖动进度（-1 上=删除 … 1 下=归类），0 = 无拖动。
    // r202 起同时驱动图片跟手位移/缩放，松手飞出淡出后才执行动作；提示条也平滑收尾。
    var swipeHint by remember { mutableFloatStateOf(0f) }
    val hintProgress by animateFloatAsState(
        targetValue = swipeHint,
        animationSpec = tween(durationMillis = 110),
        label = "swipeHintFade"
    )
    // 与牌堆 CardStack 同款：跟手位移/缩放用普通 state（手势的受限协程作用域里不能调
    // Animatable.snapTo 这类 suspend），飞出与回弹由 Animatable 在普通协程里跑。
    var dragY by remember { mutableFloatStateOf(0f) }
    var dragScale by remember { mutableFloatStateOf(1f) }
    val flingY = remember { Animatable(0f) }
    val flingScale = remember { Animatable(1f) }
    val flingAlpha = remember { Animatable(1f) }
    /** 一轮飞出动画没结束前不接第二轮手势，也不让 Pager 横滑插进来。 */
    var isDisposing by remember { mutableStateOf(false) }

    val currentItem = items.getOrNull(currentIndex)
    val currentImage = currentItem?.imageOrNull
    val currentRemote = currentItem?.entryOrNull
    val currentKey = currentItem?.key
    // r745：能力只看「这套回调传了没有」——不再按本机/远端分两条管线判。
    // r202（提示条漏远端回调）与 r735/r736（换数据源漏接手势）都是这个分叉造成的。
    val canDeleteCurrent = onDelete != null
    val canClassifyCurrent = onClassify != null

    // r870（P3-07）：当前**本机**图的 OCR 文字（截图/照片里有什么字）。远端条目没有本地索引
    // ⇒ 不查、也不显示按钮。Room 查询走 IO，换页时按 key 重新查（key 变了才重跑）。
    var ocrText by remember(currentImage?.key) { mutableStateOf<String?>(null) }
    // r947：浮层开关按页重置。原来是不带 key 的 remember，只在「新页没有文字」时才关
    // （下面的 LaunchedEffect），于是切到另一张**有文字**的图时，上一张打开的浮层会带过去。
    var showOcrSheet by remember(currentImage?.key) { mutableStateOf(false) }
    // r948：浮层的滚动状态提到这里 —— 浮层打开时「照片区域」的上下拖动要转发给它
    //（手指多半还按在照片上，那一次滑动以前什么都不发生）。
    val ocrScroll = remember(currentImage?.key) { ScrollState(0) }
    LaunchedEffect(currentImage?.key) {
        // task: viewer-split —— 查询本身（Room + IO）搬去 ViewerContentLoaders.ocrText，纯搬移。
        ocrText = ViewerContentLoaders.ocrText(context, currentImage?.key)
        // 换到没有文字的那张时，把已经打开的浮层收掉，避免残留上一张的内容。
        if (ocrText.isNullOrBlank()) showOcrSheet = false
    }

    // 换页（含动作回调改了列表）时把飞出变换归位，避免下一页继承上一页的透明/偏移。
    LaunchedEffect(currentKey) {
        dragY = 0f
        dragScale = 1f
        flingY.snapTo(0f)
        flingScale.snapTo(1f)
        flingAlpha.snapTo(1f)
    }

    // 信息面板：跟随当前页。默认收起，切页时收起并重新读。
    // 远端条目：视频读文件头快照，图片只拉文件头解析 EXIF —— 都不为面板整段下载。
    var info by remember(currentKey) { mutableStateOf<MediaInfo?>(null) }
    var infoExpanded by remember(currentKey) { mutableStateOf(false) }
    var fullscreen by remember(currentKey) { mutableStateOf(false) }
    var readyForDismiss by remember { mutableStateOf(false) }
    // r480：详情抽屉展开时禁掉上/下滑处置手势——抽屉是普通 Column 浮层不拦手势，
    // 之前下滑会穿透到根部的 Initial pass 处置手势，过半阈值直接触发归类（用户报障
    // 「详情页下滑不消失，变成整理照片了」）。抽屉自己的下滑关闭见 MediaInfoSheet 头部拖拽。
    // r940：同一条闸门也管住 OCR 浮层（「图里的文字」）—— 它是更晚加的同款普通 Column，
    // 在文字上滑动/滚动滚到底继续上滑会把照片**上滑删掉**（用户报障）。
    val swipeGestureEnabled = ViewerSwipePolicy.verticalGestureEnabled(
        readyForDismiss = readyForDismiss,
        currentZoom = currentPageZoom,
        isDisposing = isDisposing,
        overlaySheetOpen = infoExpanded || showOcrSheet,
        hasDisposalAction = canDeleteCurrent || canClassifyCurrent
    )
    // task: viewer-split —— 读 MediaStore / 远端文件头的细节搬去 ViewerContentLoaders.mediaInfo
    // （纯数据、不碰手势与渲染）；这里只保留「换页重读 + 写回 info」的调度。
    LaunchedEffect(currentKey) {
        info = ViewerContentLoaders.mediaInfo(context, currentItem)
    }

    // 远端条目的真实宽高比（key → ratio）：调用方传了 aspectRatio 就先用，没传的由
    // RemoteViewerPage 加载出第一张位图/视频 prepare 后回调补上。此前未知一律按 1:1，
    // 竖图被塞进正方形页面里，比手机图集打开时小一圈（用户实测反馈）。
    // r760（用户报障「NAS 独有上滑隔离后，弹出的第二张照片小一圈」）：这里原来
    // `remember(viewerState)` —— 视图列表一变（隔离摘掉一项）就整张表清空，
    // 而当前页的 `aspectReported` 早已置位不会重报 ⇒ 比例跌回 1:1，页面被塞进正方形，
    // 竖图就小一圈。表按 key 存、留着无害，不要跟着列表重建。
    var remoteRatios by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }

    // 使用当前图片计算目标位置。远端条目尺寸未知时按 1:1（调用方拿到 EXIF 尺寸就传 aspectRatio）。
    val resolvedRemoteRatio = currentRemote?.let { remoteRatios[it.key] ?: it.aspectRatio }
    // 位图加载完成后比例从占位 1:1 变为真实值 —— 平滑过渡，避免打开瞬间页面尺寸跳变
    // 打断 Genie 入场动画的观感。
    val animatedRemoteRatio by animateFloatAsState(
        targetValue = resolvedRemoteRatio?.takeIf { it > 0f } ?: 1f,
        animationSpec = tween(durationMillis = 200),
        label = "remoteRatio"
    )
    // r747（用户实锤「手机独有大图小一圈」）：本机行的宽高可能未知 —— 手机独有只拿到
    // MediaStore URI，`toRecycleImageFile()` 填不出 width/height。以前这里直接退 1:1，
    // 竖图就被塞进一个正方形里（上下留黑边），看起来比相册页小一圈。
    // 现在按解码出的真实比例补，与远端页 `onAspectResolved` 同一手法。
    var localRatios by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    val resolvedLocalRatio = currentImage
        ?.takeIf { it.actualHeight <= 0 }
        ?.let { image -> localRatios[image.key] }
    val animatedLocalRatio by animateFloatAsState(
        targetValue = resolvedLocalRatio?.takeIf { it > 0f } ?: 1f,
        animationSpec = tween(durationMillis = 200),
        label = "localRatio"
    )
    val imageAspectRatio = when {
        currentImage != null ->
            if (currentImage.actualHeight > 0) currentImage.actualWidth.toFloat() / currentImage.actualHeight
            else animatedLocalRatio
        currentRemote != null -> animatedRemoteRatio
        else -> 1f
    }

    // r254：边距规则收进 ViewerFrame（与牌堆查看器共用一份），并叠一条"每侧至少 16dp"。
    val maxWidth = ViewerFrame.maxWidthPx(containerWidthPx, density.density)
    val maxHeight = ViewerFrame.maxHeightPx(containerHeightPx)

    val (targetWidth, targetHeight) = if (containerWidthPx > 0f && containerHeightPx > 0f && maxHeight > 0f) {
        if (imageAspectRatio > maxWidth / maxHeight) {
            maxWidth to (maxWidth / imageAspectRatio)
        } else {
            (maxHeight * imageAspectRatio) to maxHeight
        }
    } else {
        0f to 0f
    }

    val targetX = (containerWidthPx - targetWidth) / 2
    val targetY = (containerHeightPx - targetHeight) / 2

    // 动画状态
    val animProgress = remember { Animatable(0f) }
    var isExiting by remember { mutableStateOf(false) }

    // 入场动画
    LaunchedEffect(Unit) {
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.9f,
                stiffness = 500f
            )
        )
        // 动画结束前不接"点背景退出"：打开查看器的那一次抬手会被当成单击，刚点开就关了。
        readyForDismiss = true
    }

    val activity = context.findActivity()
    val window = activity?.window
    val originalColorMode = remember(window) { window?.colorMode ?: ActivityInfo.COLOR_MODE_DEFAULT }

    DisposableEffect(window) {
        onDispose {
            if (window != null) {
                window.colorMode = originalColorMode
            }
        }
    }

    fun exitViewer() {
        if (isExiting) return
        isExiting = true

        scope.launch {
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = 600f
                )
            )
            onDismiss()
        }
    }

    val progress = animProgress.value
    
    // 放大模式：当缩放 > 1 时，容器扩展到全屏
    val isZoomed = currentPageZoom > 1.05f
    
    // 使用动画平滑过渡尺寸和位置
    val zoomExpandProgress by animateFloatAsState(
        targetValue = if (isZoomed) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "zoomExpand"
    )
    
    // 放大模式下背景完全不透明，正常模式下 95% 透明度。
    // r730（用户报障「打开大图有黑色框框卡一下」）：背景 alpha 原来乘 progress——入场
    // 过程中背景从透明渐变到 95% 黑，卡片区放大时四周就是那个**渐进变黑的框**，肉眼
    // 就是「黑框卡一下」。改为入场即到位（图从卡片位置放大、背景恒 95% 黑衬托），
    // 与图库浏览器同组件同观感。
    val baseAlpha = 0.95f
    val backgroundAlpha = lerp(baseAlpha, 1f, zoomExpandProgress)
    
    val currentX = lerp(source.x, targetX, progress)
    val currentY = lerp(source.y, targetY, progress)
    val currentWidth = lerp(source.width, targetWidth, progress).coerceAtLeast(0f)
    val currentHeight = lerp(source.height, targetHeight, progress).coerceAtLeast(0f)
    val currentCornerRadius = lerp(source.cornerRadius, 4f, progress).coerceAtLeast(0f)
    
    // 计算实际显示的尺寸和位置（在正常模式和放大模式之间插值）
    val displayWidth = lerp(currentWidth, containerWidthPx, zoomExpandProgress).coerceAtLeast(0f)
    val displayHeight = lerp(currentHeight, containerHeightPx, zoomExpandProgress).coerceAtLeast(0f)
    val displayX = lerp(currentX, 0f, zoomExpandProgress)
    val displayY = lerp(currentY, 0f, zoomExpandProgress)
    val displayCornerRadius = lerp(currentCornerRadius, 0f, zoomExpandProgress).coerceAtLeast(0f)
    
    val displayWidthDp = with(density) { displayWidth.toDp() }
    val displayHeightDp = with(density) { displayHeight.toDp() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = backgroundAlpha))
            .pointerInput(readyForDismiss, infoExpanded, dismissOnTap) {
                // 入场动画结束前不接：打开查看器的那一次抬手不能被当成"点背景"。
                // r480：详情抽屉展开时这个手势**整个不注册**——detectTapGestures 不查
                // consumed，照片页 onTap（关抽屉）和这里（exitViewer）会**同一次 tap 全触发**，
                // 顺序无论谁先都会收敛成「抽屉关了+查看器也退了」（真机三轮复验实锤）。
                // 抽屉开着时的点按关抽屉由照片页/远端页 onTap 直读 infoExpanded 负责。
                // r774：dismissOnTap=false（撤销胶囊浮层期间）时同样不注册，避免点撤销被抢。
                if (readyForDismiss && !infoExpanded && dismissOnTap) {
                    detectTapGestures(onTap = { exitViewer() })
                }
            }
            .pointerInput(
                swipeGestureEnabled, pagerState.currentPage, currentKey,
                onDelete, onClassify, onKeep
            ) {
                // 垂直处置手势只在「未缩放 + 入场完成 + 当前页确实有动作」时启用。
                // 用 **Initial pass** 手写而不是 detectVerticalDragGestures（Main pass）：
                // 视频页是 AndroidView（PlayerView），Main pass 下事件先被原生表面吃掉，
                // Initial 让祖先先看到事件——垂直主导且过半阈值后才消费抢占，
                // 未到阈值前不消费，播放器的点击/进度条交互不受影响（r181 视频手势修复）。
                if (!swipeGestureEnabled) return@pointerInput
                val thresholdPx = ViewerSwipePolicy.THRESHOLD_PX
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (isDisposing) {
                        down.consume()
                        return@awaitEachGesture
                    }
                    var totalY = 0f
                    var totalX = 0f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (!event.changes.any { it.pressed }) break
                        // r480：详情抽屉展开时本轮手势立即放弃。这里必须**循环内直读**
                        // infoExpanded（每帧最新值）——pointerInput keys 的重启有时序窗口，
                        // 靠不住（r480 真机复验实锤）；且本手势在 Initial pass 无条件累计、
                        // 不查 consumed，抽屉头部的 Main pass 拖拽抢不过它，只能在这里让路。
                        // r940：OCR 浮层同理（同一个「浮层不消费拖动」的病灶）。
                        if (infoExpanded || showOcrSheet) {
                            swipeHint = 0f
                            dragY = 0f
                            dragScale = 1f
                            break
                        }
                        var dy = 0f
                        var dx = 0f
                        event.changes.forEach {
                            dy += it.positionChange().y
                            dx += it.positionChange().x
                        }
                        totalY += dy
                        totalX += dx
                        swipeHint = (totalY / thresholdPx).coerceIn(-1f, 1f)
                        // r202：拖动时图片跟手位移 + 轻微缩放，不再只有一条提示条在动。
                        // 这里只能写普通 state：awaitEachGesture 是受限 suspend 作用域。
                        dragY = ViewerSwipePolicy.dragOffset(totalY)
                        dragScale = ViewerSwipePolicy.dragScale(totalY)
                        // 垂直主导且过半阈值：抢占（消费），防止视频表面把拖动吃掉
                        if (kotlin.math.abs(totalY) > thresholdPx / 2 &&
                            kotlin.math.abs(totalY) > kotlin.math.abs(totalX)
                        ) {
                            event.changes.forEach { it.consume() }
                        }
                    }
                    swipeHint = 0f   // hintProgress 会平滑淡出，不再"啪"地消失
                    val isDelete = totalY < 0
                    val actionAvailable = if (isDelete) canDeleteCurrent else canClassifyCurrent
                    if (!ViewerSwipePolicy.shouldAct(totalY, totalX) || !actionAvailable) {
                        // 没过阈值/这页没这个动作：从当前跟手位置弹回原位（牌堆同款 spring）。
                        scope.launch {
                            flingY.snapTo(dragY)
                            flingScale.snapTo(dragScale)
                            dragY = 0f
                            dragScale = 1f
                            kotlinx.coroutines.coroutineScope {
                                launch {
                                    flingY.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 500f))
                                }
                                launch {
                                    flingScale.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 500f))
                                }
                            }
                        }
                        return@awaitEachGesture
                    }
                    // r202：飞出淡出结束才执行回调。之前是松手瞬间 invoke + 列表瞬切，
                    // 用户看到的就是"啪一下跳到下一张"，没有过渡。
                    isDisposing = true
                    scope.launch {
                        // 飞出从当前跟手位置接着走，松手那一刻不跳帧。
                        flingY.snapTo(dragY)
                        flingScale.snapTo(dragScale)
                        flingAlpha.snapTo(1f)
                        dragY = 0f
                        dragScale = 1f
                        val target = ViewerSwipePolicy.flingOffset(
                            containerHeightPx.coerceAtLeast(600f), isDelete
                        )
                        kotlinx.coroutines.coroutineScope {
                            launch { flingY.animateTo(target, tween(durationMillis = 220)) }
                            // r732（用户报障「删掉的图片会变小卡一下」）：删除动画原来还缩到
                            // 82%——被划走的照片先缩小再消失，观感就是「变小卡一下」。改为
                            // 原尺寸飞出+淡出（flingScale 恒 1f）。
                            launch { flingScale.animateTo(1f, tween(durationMillis = 220)) }
                            launch { flingAlpha.animateTo(0f, tween(durationMillis = 180)) }
                        }
                        val page = pagerState.currentPage
                        val item = items.getOrNull(page)
                        if (item != null) {
                            if (isDelete) {
                                onDelete?.invoke(item)
                            } else if (onKeep != null) {
                                onKeep?.invoke(item)
                                // r736：下滑=保留并前进（手机牌堆语义）——保留页飞出后
                                // pager 滑到下一张；最后一张保留则停在该页（点背景退出）。
                                if (page + 1 < totalCount) {
                                    scope.launch { pagerState.animateScrollToPage(page + 1) }
                                }
                            } else {
                                onClassify?.invoke(item)
                            }
                        }
                        // 归类弹窗是模态遮罩、删除会换页：把变换归位，别让下一页继承透明。
                        flingY.snapTo(0f)
                        flingScale.snapTo(1f)
                        flingAlpha.snapTo(1f)
                        isDisposing = false
                    }
                }
            },
        contentAlignment = Alignment.TopStart
    ) {
        val actualWidth = constraints.maxWidth.toFloat()
        val actualHeight = constraints.maxHeight.toFloat()

        LaunchedEffect(actualWidth, actualHeight) {
            containerWidthPx = actualWidth
            containerHeightPx = actualHeight
        }

        // r945（复核发现，真缺陷）：`ViewerInfoSheetHeight` 是 380dp 的固定估价，它控制的是
        // **给详情抽屉让出多少底部空间**。横屏视频全屏时视口只有 ~411dp，380 让完只剩 31dp，
        // 再扣控制条预留 52dp ⇒ 画面可用高度归零（视频整块消失）。
        // 按视口 45% 封顶：竖屏 891×0.45≈401dp，与现状（380）几乎同值、观感不变；
        // 横屏 411×0.45≈185dp，仍留出大半屏给画面。
        val viewportHeight = with(density) { actualHeight.toDp() }
        val infoSheetReserve = if (infoExpanded) {
            ViewerInfoSheetReserve.of(viewportHeight)
        } else {
            0.dp
        }

        // 视频页跳出照片比例框：整屏黑底，且**不套 graphicsLayer/clip** —— SurfaceView 在带变换的
        // 图层里会黑屏（牌堆点开大图 ViewerOverlay 早已定案），而且照片比例框会把播放面压成
        // 「小一圈 + 圆角黑框 + 控制栏贴着框底」，与牌堆那边不一致（r195 用户拍板方案 A）。
        val pagerOnVideo = items.getOrNull(pagerState.currentPage)?.isVideo == true
        // r463 / iOS 27 ⑦ clear 变体：照片层录进 layer 供浮层 clear 玻璃采样。
        // 视频页 SurfaceView 不能进录制层 ⇒ 视频分支不 record，浮层回退原渐变。
        val viewerLayer = rememberGraphicsLayer()
        // 使用 HorizontalPager 实现左右滑动
        // 当图片放大或双指触摸时禁用滑动，避免缩放回弹
        HorizontalPager(
            state = pagerState,
            modifier = if (pagerOnVideo) {
                // r195：视频页不套 graphicsLayer/clip（SurfaceView 在变换图层里会黑屏）。
                // r202：跟手位移走布局层 offset（不创建渲染图层），缩放/淡出留给非视频页。
                Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, kotlin.math.round(dragY + flingY.value).toInt()) }
            } else {
                Modifier
                    .offset { IntOffset(0, kotlin.math.round(dragY + flingY.value).toInt()) }
                    .recordBackdrop(viewerLayer)
                    .graphicsLayer {
                        translationX = displayX
                        translationY = displayY
                        scaleX = dragScale * flingScale.value
                        scaleY = dragScale * flingScale.value
                        alpha = flingAlpha.value
                    }
                    .size(displayWidthDp, displayHeightDp)
                    .clip(RoundedCornerShape(displayCornerRadius.dp))
            },
            userScrollEnabled = !isMultiTouchActive && currentPageZoom <= 1.05f && !isDisposing,
            key = { items.getOrNull(it)?.key ?: it },
            // 添加 flingBehavior 确保滑动后对齐到页面，防止卡在两图之间
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapPositionalThreshold = 0.35f  // 滑动超过35%就切换到下一页
            )
        ) { pageIndex ->
            val pageItem = items.getOrNull(pageIndex)
            val pageImage = pageItem?.imageOrNull
            val pageRemote = pageItem?.entryOrNull
            if (pageImage != null) {
                SwipeableImagePage(
                    image = pageImage,
                    // r873：长按看文字（有 OCR 结果才传；动态照片/HDR 的长按行为不变）。
                    onRequestOcr = if (!ocrText.isNullOrBlank()) ({ showOcrSheet = true }) else null,
                    imageLoader = imageLoader,
                    // r747：宽高未知的本机行，解码完成后把真实比例回报上来（容器尺寸随之修正）
                    onAspectResolved = { ratio ->
                        if (pageImage.actualHeight <= 0 && ratio > 0f) {
                            localRatios = localRatios + (pageImage.key to ratio)
                        }
                    },
                    showHdr = showHdr,
                    showMotionPhoto = showMotionPhoto,
                    playMotionSound = playMotionSound,
                    motionSoundVolume = motionSoundVolume,
                    onDismiss = { exitViewer() },
                    window = window,
                    originalColorMode = originalColorMode,
                    onZoomChanged = { zoom ->
                        // 只更新当前页面的缩放状态
                        if (pageIndex == pagerState.currentPage) {
                            currentPageZoom = zoom
                        }
                    },
                    onMultiTouchChanged = { isMultiTouch ->
                        // 只更新当前页面的多指触摸状态
                        if (pageIndex == pagerState.currentPage) {
                            isMultiTouchActive = isMultiTouch
                        }
                    },
                    info = if (pageIndex == currentIndex) info else null,
                    infoExpanded = if (pageIndex == currentIndex) infoExpanded else false,
                    onToggleInfo = { infoExpanded = !infoExpanded },
                    onRequestFullscreen = { fullscreen = !fullscreen },
                    controlsReady = readyForDismiss && !isExiting,
                    sheetHeight = infoSheetReserve,
                    videoActionsInset = bottomActionsHeight
                )
            } else if (pageRemote != null) {
                RemoteViewerPage(
                    entry = pageRemote,
                    onZoomChanged = { zoom ->
                        if (pageIndex == pagerState.currentPage) currentPageZoom = zoom
                    },
                    onAspectResolved = { ratio ->
                        if (remoteRatios[pageRemote.key] != ratio) {
                            remoteRatios = remoteRatios + (pageRemote.key to ratio)
                        }
                    },
                    info = if (pageIndex == currentIndex) info else null,
                    infoExpanded = if (pageIndex == currentIndex) infoExpanded else false,
                    onToggleInfo = { infoExpanded = !infoExpanded },
                    onRequestFullscreen = { fullscreen = !fullscreen },
                    controlsReady = readyForDismiss && !isExiting,
                    sheetHeight = infoSheetReserve,
                    videoActionsInset = bottomActionsHeight,
                    onDismiss = { exitViewer() }
                )
            }
        }

        // r948（用户报「长按出文字卡后，第一次下滑划不动，第二次才行」）：
        // 卡片只占屏幕下部，长按后手指仍停在照片区；而浮层打开期间照片区的处置手势是关的
        //（r940 防误删）⇒ 那一次滑动**没有任何消费者**，表现成"划不动"。
        // 这里在浮层**之下**加一层只盖照片区的转发层：
        //  · 点一下 = 收起浮层（不退出查看器，标准 sheet 语义）；
        //  · 上下拖 = 转发给文字滚动（照片本身没东西可滚，这是最直觉的响应）；
        //  · 在顶部继续往下拖过阈值 = 收起（与详情抽屉同一条下滑关闭）。
        // 卡片本身不在这层覆盖范围内（它声明在后面、画在上层），因此正文仍由自己滚动。
        if (showOcrSheet && !ocrText.isNullOrBlank()) {
            val ocrScope = rememberCoroutineScope()
            val closeThreshold = with(density) { 32.dp.toPx() }
            var pulledDown by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { showOcrSheet = false })
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { pulledDown = 0f },
                            onDragEnd = { pulledDown = 0f },
                            onDragCancel = { pulledDown = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            pulledDown += dragAmount
                            if (ocrScroll.value == 0 && pulledDown > closeThreshold) {
                                showOcrSheet = false
                            } else {
                                ocrScope.launch { ocrScroll.scrollBy(-dragAmount) }
                            }
                        }
                    }
            )
        }

        // 顶部页码指示器
        // r463 / iOS 27 ⑦ clear：照片页用 clear 玻璃（blur 12dp + 黑 35% 暗化〔N10 唯一官方数字〕+ 白字）；
        // 视频页 SurfaceView 不进录制层 ⇒ 维持纯色渐变。
        // r849（用户报障「视频查看器里页码与关闭又错位；白底竖版视频看不清」）：
        // 视频页顶栏不再分两处写 —— 页码与关闭进同一条 44dp 横条，结构上锁死同一行
        // （此前是页码「状态栏 + 12dp + 20dp 行高」对关闭「44dp 槽位」，靠数值恰好相等）。
        // 单张视频（totalCount == 1）也要有「关闭」，所以这里先判 pagerOnVideo。
        if (pagerOnVideo) {
            VideoViewerTopBar(
                pageText = if (totalCount > 1) "${currentIndex + 1} / ${totalCount}" else "",
                onDismiss = { exitViewer() },
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (progress >= 0.92f) 1f else 0f)
            )
        } else if (totalCount > 1) {
                // r728（用户：灰条「还没进大图就出现、退出消失慢」）——页码条跟随
                // 入场/退出进度淡入淡出：打开动画收尾才浮现，退出立即随层退场。
                com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
                    layer = viewerLayer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(vertical = 12.dp)
                        .alpha(if (progress >= 0.92f) 1f else 0f),
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    blurRadius = 12.dp,
                    tint = Color.Black.copy(alpha = 0.35f),
                    // r883：查看器是「看」的地方，触摸语义是切图/关闭，按压聚光会干扰
                    pressGlowAlpha = 0f,
                    pressScale = 0f,
                    // r884：clear 语义（黑 35% 暗化）不做边缘折射 —— 黑底上看不出，白付一次 drawLayer
                    refractionBand = 0.dp,
                    borderColor = Color.Transparent,
                    darkEdgeColor = Color.Transparent,
                    darkEdgeWidth = 0.dp
                ) {
                    Text(
                        text = "${currentIndex + 1} / ${totalCount}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
        }

        LandscapeFullscreenEffect(enabled = fullscreen)

        // 信息面板：默认收起，底部一枚胶囊；点开是半屏抽屉。
        // 视频的胶囊放在控制栏里（见 SwipeableImagePage / RemoteViewerPage 的 trailing），这里不重复渲染。
        val showInfoPill = currentItem?.isVideo != true

        // 处置手势的视觉提示：上滑时顶部淡入删除，下滑时底部淡入归类（r179）。
        // r202：按「当前页」判能力（本机页 / remoteItems 远端页各自认自己的回调），
        // 并用 hintProgress 平滑收尾 —— 之前松手瞬间归零，提示条是"啪"地消失。
        // r763（用户报障「NAS 独有查看器下滑卡的很」）：提示条改由 SwipeHintLayers 画，
        // 透明度只在绘制相位读 —— 拖动时不再每帧重组整个查看器（含 pager 与远端页）。
        SwipeHintLayers(
            progress = { hintProgress },
            isExiting = isExiting,
            canUp = canDeleteCurrent,
            canDown = canClassifyCurrent,
            hints = swipeHints
        )

        // r231：当前页能不能分享（本地张 / 带 localUri 的本机条目；真 NAS 项没有）。
        // 视频页不给：底部这一栏与播放控制栏抢同一条位置（信息胶囊在视频页也正是为此隐藏的），
        // 视频要分享走多选批量条那一条入口。
        val pageIsVideo = currentItem?.isVideo == true
        // 远端条目只有拿到本地副本（localUri）才谈得上分享 —— URL 项要先下载，不在这轮糊。
        val shareTarget = currentItem?.takeIf { item ->
            onShare != null && !pageIsVideo &&
                (item.imageOrNull != null || item.entryOrNull?.localUri != null)
        }
        val canShare = shareTarget != null
        // r565：当前页能不能收藏（与分享同一门槛：本地张、非视频页）。
        // 收藏键是 MediaStore _ID，只有本机行有；远端项不猜。
        val favTarget = currentItem?.takeIf { onToggleFavorite != null && !pageIsVideo && it.imageOrNull != null }
        // r565：底部动作行要不要渲染（拆命名 val——ComplexCondition 阈值 6，凑到 7 会红）。
        val showBottomRow = actions != null || showInfoPill || canShare || favTarget != null
        // task: viewer-bottom：宽屏（≥600dp）这一栏抬到「状态栏 + 8dp」（与牌堆胶囊同一 token）——
        // 否则栏底只离屏底 navigationBars + 16dp，在 dp 上矮于状态栏时整栏落进 a11y
        // 可见区下缘那条被裁的带子里（见 LqResponsive.bottomDockBottomPadding 的实测注释）。
        // 手机档不参与：恒 16dp，连 token 都不求值 ⇒ 320/360/400dp 上逐像素不变。
        val bottomActionsPad = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
            LqResponsive.bottomDockBottomPadding()
        } else {
            16.dp
        }
        if (!isExiting && readyForDismiss && showBottomRow) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomActionsPad)
                    .onGloballyPositioned {
                        // task: viewer-bottom：量测点在 padding **内侧**，只含内容高；
                        // 而视频页控制条是「贴在画面底部再按它上移」——栏底抬多少，控制条就得跟着抬多少，
                        // 否则宽屏上（栏底从 nav+16 抬到 nav+token）控制条会被动作行压住、点不到。
                        // 这种「挪量测点到 padding 外」不可行：那会把 top=16 也算进去，手机档跟着变。
                        // 所以只补**增量**：手机档 0dp（逐像素不变），宽屏 = token − 16dp。
                        bottomActionsHeight = with(density) { it.size.height.toDp() } +
                            (bottomActionsPad - 16.dp)
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (actions != null && currentItem != null) {
                    actions(currentItem)
                    if (showInfoPill || canShare || favTarget != null) Spacer(Modifier.height(12.dp))
                }
                // r236：分享与信息胶囊同一行、同一套外壳。
                // r231 那版用的是动作槽那种 28dp 大按钮，叠在动作槽之上，底部变成三层
                // （分享 / 还原·彻底删除 / 信息胶囊）；而画面框只有容器高度的 90%，
                // 多出来的一行直接压住照片下缘 —— 用户报的「底部菜单栏排版有问题」就是这个。
                if (showInfoPill || canShare || favTarget != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        if (showInfoPill) {
                            MediaInfoPill(
                                info = info,
                                expanded = infoExpanded,
                                onToggle = { infoExpanded = !infoExpanded },
                                // r591（用户报障「加了收藏按钮后分享不见了」）：这一行原本是
                                // 「信息胶囊（自适应宽度）+ 收藏 + 分享」且没有宽度约束 —— 文件名/摘要一长，
                                // 三个元素总宽超过屏幕，最右侧的分享被裁到屏幕外（Row 不换行、超出即不可见）。
                                // 现在信息胶囊吃剩余宽度（内容短时按内容宽、不铺满），超长走 Ellipsis；
                                // 收藏与分享先按内容测量，位置永远在屏内。
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (favTarget != null) {
                            // r565：心形=收藏切换。实心=已收藏、描边=未收藏，一眼可读；
                            // 无障碍名随状态切换，TalkBack 不会念成恒「收藏」。
                            val fav = isFavorite?.invoke(favTarget) == true
                            ViewerActionPill(
                                icon = if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                backdropLayer = if (pagerOnVideo) null else viewerLayer,
                                contentDescription = if (fav) {
                                    // task: ui-tail-i18n
                                    stringResource(R.string.svo_unfavorite)
                                } else {
                                    stringResource(R.string.svo_favorite)
                                },
                                onClick = { onToggleFavorite?.invoke(favTarget) }
                            )
                        }
                        if (canShare) {
                            ViewerActionPill(
                                icon = Icons.Outlined.Share,
                                backdropLayer = if (pagerOnVideo) null else viewerLayer,
                                contentDescription = stringResource(R.string.svo_share),
                                onClick = { shareTarget?.let { onShare?.invoke(it) } }
                            )
                        }
                    }
                }
            }
        }

        // r480：抽屉展开时的「点照片关抽屉」不在这里做覆盖层——叶子（照片页/远端页的
        // detectTapGestures）在 Main pass 先于任何祖先覆盖层，tap 层拦不住（真机两次复验
        // 实锤：Main pass 和 Initial pass 版本都拦不住，点照片直接退出查看器）。硬闸在
        // SwipeableImagePage / RemoteViewerPage 的 onTap 里直读 infoExpanded（r480）。

        androidx.compose.animation.AnimatedVisibility(
            visible = infoExpanded && info != null,
            enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            MediaInfoSheet(info = info, onDismiss = { infoExpanded = false })
        }

        // r870（P3-07）：OCR 浮层。与信息面板同一条底部通道，但要能选中复制 —— 信息面板不需要。
        // r947：入场改短 tween（原来走默认 spring，落位要 300–500ms）。浮层现在是「抬手后才开」，
        // 用户往往紧接着就往下滑；动画没落位时手指按在照片上、而处置手势已因浮层打开而关闭
        // ⇒ 又变成「第一次划不动」。180ms 内落位，抬手到下一次滑动之间基本已经就位。
        androidx.compose.animation.AnimatedVisibility(
            visible = showOcrSheet && !ocrText.isNullOrBlank(),
            enter = androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.tween(180)
            ) { it } + androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(120)
            ),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            OcrTextSheet(
                text = ocrText.orEmpty(),
                onDismiss = { showOcrSheet = false },
                scrollState = ocrScroll
            )
        }
    }
}

/**
 * 条目文件名是否是视频。本地/远端统一按扩展名判断（与业务侧 isVideoName 同语义），
 * 不让查看器组件依赖业务包的内部清单。
 */
internal fun RemoteViewerEntry.isViewerVideo(): Boolean =
    displayName.endsWith(".mp4", true) || displayName.endsWith(".mov", true) ||
        displayName.endsWith(".m4v", true) || displayName.endsWith(".3gp", true)

/**
 * 线性插值
 */
private fun lerp(start: Float, end: Float, fraction: Float): Float {
    return start + (end - start) * fraction
}
