package com.tabula.v3.ui.components

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.tabula.v3.ui.util.HapticFeedback
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.tabula.v3.R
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqColor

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
    var showOcrSheet by remember { mutableStateOf(false) }
    LaunchedEffect(currentImage?.key) {
        val key = currentImage?.key
        ocrText = if (key == null) {
            null
        } else {
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.liangqing.photos.ocr.OcrIndexRepository.of(context).textOf(key)
                }
            }.getOrNull()
        }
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
    val swipeGestureEnabled = readyForDismiss &&
        currentPageZoom <= 1.05f &&
        !isDisposing &&
        !infoExpanded &&
        (canDeleteCurrent || canClassifyCurrent)
    LaunchedEffect(currentKey) {
        val remote = currentRemote
        if (remote != null) {
            val facts = remote.facts ?: FileFacts(name = remote.displayName)
            if (remote.localUri != null) {
                // 本机条目：直接读 MediaStore 的原数据，不用网络。
                info = if (remote.isViewerVideo()) {
                    val (snapshot, merged) = MediaInfoReader.readVideo(context, remote.localUri, facts)
                    val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                    MediaInfoBuilders.video(
                        snapshot, merged,
                        placeName = place,
                        placeDisabled = MediaInfoReader.placeNameDisabled(context)
                    )
                } else {
                    val (snapshot, merged) = MediaInfoReader.readImage(context, remote.localUri, facts)
                    val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                    MediaInfoBuilders.image(
                        snapshot, merged,
                        placeName = place,
                        placeDisabled = MediaInfoReader.placeNameDisabled(context)
                    )
                }
                return@LaunchedEffect
            }
            info = if (remote.isViewerVideo()) {
                val snapshot = MediaInfoReader.readRemoteVideo(remote.url, remote.authHeader ?: "", facts)
                val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                MediaInfoBuilders.video(
                    snapshot, facts,
                    placeName = place,
                    placeDisabled = MediaInfoReader.placeNameDisabled(context)
                )
            } else {
                val snapshot = MediaInfoReader.readRemoteImage(remote.url, remote.authHeader ?: "")
                val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                MediaInfoBuilders.image(
                    snapshot, facts,
                    placeName = place,
                    placeDisabled = MediaInfoReader.placeNameDisabled(context)
                )
            }
            return@LaunchedEffect
        }
    }
    LaunchedEffect(currentKey) {
        val image = currentImage ?: return@LaunchedEffect
        val facts = FileFacts(
            name = image.displayName,
            sizeBytes = image.size,
            modifiedMillis = image.dateModified,
            mime = image.mimeType,
            folder = image.relativePath.ifBlank { image.bucketDisplayName },
            takenMillis = image.dateTaken
        )
        val (snapshot, merged) = MediaInfoReader.readImage(context, image.uri, facts)
        val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
        info = MediaInfoBuilders.image(
            snapshot, merged,
            placeName = place,
            placeDisabled = MediaInfoReader.placeNameDisabled(context)
        )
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
                        if (infoExpanded) {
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
                    sheetHeight = if (infoExpanded) ViewerInfoSheetHeight else 0.dp,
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
                    sheetHeight = if (infoExpanded) ViewerInfoSheetHeight else 0.dp,
                    videoActionsInset = bottomActionsHeight,
                    onDismiss = { exitViewer() }
                )
            }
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
        androidx.compose.animation.AnimatedVisibility(
            visible = showOcrSheet && !ocrText.isNullOrBlank(),
            enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            OcrTextSheet(text = ocrText.orEmpty(), onDismiss = { showOcrSheet = false })
        }
    }
}

/**
 * r870（P3-07）：查看器里的「图里的文字」浮层。
 *
 * 刻意用 `SelectionContainer`：这张图的文字最常见的用途是**复制其中的地址/号码/菜名**，
 * 只读文本会逼用户截图再手打。高度封顶 320dp，正文自己滚动，不把照片挤没。
 */
@Composable
private fun OcrTextSheet(text: String, onDismiss: () -> Unit) {
    // task: viewer-bottom：与底部动作区同一条口径 —— 宽屏抬到「状态栏 + 8dp」，手机档仍 12dp。
    // 背景画在 padding 之前，抬升只挪内容、不撕开纸面。
    val sheetBottomPad = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
        LqResponsive.bottomDockBottomPadding()
    } else {
        12.dp
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1C1C1E), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = sheetBottomPad)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.svo_ocr_title),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                // 文案刻意不用「关闭」：顶栏那颗才是关闭查看器，这里只收起浮层
                // （VideoControlsPlacementTest 也钉着「全文件只有一处『关闭』」）。
                text = stringResource(R.string.svo_collapse),
                color = Color(0xFF0A84FF),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(
                text = text,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}

/**
 * r236：查看器底部与「信息胶囊」并排的一枚动作胶囊（深色 62% 底 + 15dp 图标）。
 *
 * 刻意不用动作槽那种 28dp 图标大按钮：底部这一栏浮在照片上，每多一行就多压掉照片下缘一截
 * （画面框只有容器高度的 90%）。要加动作就加宽、不加高。
 *
 * r257 改成只留图标：带文字时信息胶囊一长（文件名/摘要），这一行宽度不够，文字会被挤成两行，
 * 反而把照片下缘压掉一截 —— 图标不需要文案也能认，无障碍名走 contentDescription。
 */
@Composable
internal fun ViewerActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    // r473b / iOS 27 ⑦ clear：传入录制层时走 clear 玻璃（blur 12dp + 黑 35% 暗化〔N10〕）；
    // null 维持深色 62% 实底。
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    val context = LocalContext.current
    val rowModifier = Modifier
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            HapticFeedback.lightTap(context)
            onClick()
        }
        .padding(horizontal = 14.dp, vertical = 9.dp)
    val pillContent: @Composable () -> Unit = {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = LqColor.AccentBlue,
            modifier = Modifier.size(15.dp)
        )
    }
    if (backdropLayer != null) {
        // r473b / iOS 27 ⑦ clear：真 backdrop 玻璃（blur 12dp + 黑 35% 暗化〔N10〕）。
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            modifier = rowModifier,
            shape = GlassShape.Pill,
            blurRadius = 12.dp,
            tint = Color.Black.copy(alpha = 0.35f),
            // r883：同页码条 —— 查看器内不做按压聚光（触摸是切图/关闭，不是按控件）
            pressGlowAlpha = 0f,
            // r886：同上，不做按压缩放
            pressScale = 0f,
            // r884：同上，clear 语义不做折射
            refractionBand = 0.dp,
            borderColor = Color.Transparent,
            darkEdgeColor = Color.Transparent,
            darkEdgeWidth = 0.dp
        ) {
            pillContent()
        }
    } else {
        Row(
            modifier = rowModifier
                .clip(GlassShape.Pill)
                .background(Color(0xFF141416).copy(alpha = 0.62f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pillContent()
        }
    }
}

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
@Composable
private fun SwipeableImagePage(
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
    var livePreparedDurationMs by remember { mutableStateOf(-1) }
    var isPressing by remember { mutableStateOf(false) }
    var wasLongPressing by remember { mutableStateOf(false) }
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
            } else if (onRequestOcr != null) {
                // r873：长按既没有动态照片、也没有 HDR 可比 ⇒ 让位给「看文字」。
                // 优先级是刻意的：动态照片/HDR 是这张图自身的呈现能力，OCR 只是附加信息，
                // 抢了前两者的长按等于把主功能弄坏（用户 2026-11-26 提出的冲突点）。
                onRequestOcr.invoke()
            }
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
                        },
                        onPress = {
                            isPressing = true
                            tryAwaitRelease()
                            if (isHdrComparePressed || isLivePressed) {
                                wasLongPressing = true
                            }
                            isPressing = false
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

/**
 * 上滑 / 下滑处置的手势提示条（r179 / r202 的样式，r763 把开销挪出组合相位）。
 *
 * 以前这里在**组合期**读 `hintProgress`（`animateFloatAsState` 的值），拖动时每帧都会让整个
 * 查看器重组一遍 —— 连同 HorizontalPager 与远端页面。实测（模拟器 + mock NAS，NAS 独有
 * 大图连续下滑 5 次）：janky 42.86%、50 分位 40ms。提示条本身只有一行图标 + 常量文字，
 * 常驻组合的代价可忽略；透明度改在 `graphicsLayer` 的绘制相位读，动画就不再引发重组。
 */
@Composable
private fun BoxScope.SwipeHintLayers(
    progress: () -> Float,
    isExiting: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    hints: ViewerSwipeHints
) {
    if (isExiting) return
    if (canUp) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                // r757：原来 24dp —— 页码条（statusBar 以下 ≈ 44dp）的下沿被压住一小截。
                .padding(top = ViewerSwipePolicy.HINT_TOP_PADDING_DP.dp)
                .graphicsLayer { alpha = (-progress()).coerceIn(0f, 1f) }
                .clip(RoundedCornerShape(20.dp))
                .background(hints.upTint.copy(alpha = 0.85f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                hints.upIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                hints.upText,
                color = Color.White,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium
            )
        }
    }
    if (canDown) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 120.dp)
                .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                .clip(RoundedCornerShape(20.dp))
                .background(hints.downTint.copy(alpha = 0.85f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                hints.downIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                hints.downText,
                color = Color.White,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium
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
 * 统一查看器的远端页面：翻页、信息面板、视频控制栏与本地页一致。
 *
 * 图片三级加载：网格位图立刻顶上 → 文件头/整图缩略（1600，ARGB_8888）→ 原图硬封顶降采样（最长边 <= 3072）。
 * 预览帧复用网格已解出的位图；1600 两级按独立 targetPx 走 ThumbCache（与网格 RGB_565 小图不撞键），
 * 第三级 loadOriginalBitmap 用 sampleSizeForCap 把内存钉在 3072 量级（≈28MB），高分辨率原图不近全尺寸解码。
 * 远端页暂不支持双指缩放（手势移植是查看器统一的下一子步）。
 */
@Composable
private fun RemoteViewerPage(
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
                                color = Color(0xFFFF6B6B),
                                fontSize = LqFont.Caption
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 线性插值
 */
private fun lerp(start: Float, end: Float, fraction: Float): Float {
    return start + (end - start) * fraction
}

/**
 * 视频查看器的顶栏：页码与「关闭」在**同一条 44dp 横条**里。
 *
 * r849（用户第二次报障「视频播放器里页码与关闭又变回错位；白底竖版视频看不清」）。
 * 根因是同一件事被写在两处：页码条（状态栏 + 12dp + 20dp 行高）和关闭按钮（页面内 44dp 槽位），
 * 靠"两个数值恰好相等"对齐 —— r763 只是把差值调成 0，之后再改任一边字号/内距就重新错开。
 * 现在两者进同一个 Box：页码居中、关闭右端，垂直中心都等于 22dp，结构上不可能错行。
 *
 * 白底视频（竖屏录屏很常见）上白字会糊掉：底部渐变加深到 55%，页码再压一层半透明黑胶囊，
 * 「关闭」同样带胶囊底。视频页进不了玻璃录制层（SurfaceView），只能用纯色遮罩。
 *
 * @param pageText 空串表示只有一张（不显示页码，但「关闭」保留）。
 */
@Composable
private fun VideoViewerTopBar(
    pageText: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .height(44.dp),
        contentAlignment = Alignment.Center
    ) {
        if (pageText.isNotEmpty()) {
            Text(
                text = pageText,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        androidx.compose.material3.TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
        ) {
            Text(
                // task: i18n-tail-2
                text = stringResource(R.string.common_close),
                color = Color.White,
                fontSize = LqFont.Caption,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
