package com.tabula.v3.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.ShareIntents
import com.tabula.v3.ui.components.rememberShareLauncher
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.VideoTileFrame
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.AlbumCountLabel
import com.tabula.v3.ui.util.HapticFeedback
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import com.liangqing.photos.ui.CollectionEntry
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionFilters
import com.liangqing.photos.ui.CollectionSort
import com.liangqing.photos.ui.CollectionSorts
import com.tabula.v3.ui.components.FilterDock
import com.tabula.v3.ui.components.FilterSectionSpec
import com.tabula.v3.ui.components.MonthTimelinePolicy
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import com.tabula.v3.ui.components.MonthTimelineRail
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.liangqing.photos.ui.FilterChipMenu
import com.liangqing.photos.ui.DurationBucket
import com.liangqing.photos.ui.SizeBucket
import com.liangqing.photos.ui.TimeBucket
import com.liangqing.photos.ui.mimeFromName
import com.tabula.v3.data.model.MediaClassification
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.ui.theme.LqColor
// r297：与手机图集页 / 回收站 / NAS 清单同一套多选与双模式构件，不另起一套。
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
// r296 同款：grid.items 与 lazy.items 同名，列表分支必须用别名，否则 Conflicting import。
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.style.TextOverflow
import com.liangqing.photos.ui.MediaViewMode
import com.liangqing.photos.ui.SelectionBadge
import com.liangqing.photos.ui.SystemAlbumSelectionPolicy
import com.liangqing.photos.ui.ViewModeToggle
import com.liangqing.photos.ui.formatBytes
import com.liangqing.photos.ui.formatStamp
import com.tabula.v3.ui.components.BatchActionBar
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.util.ItemBounds
import com.tabula.v3.ui.util.StringDragSelectState
import com.tabula.v3.ui.util.gridDragHandlerString

/**
 * 系统相册详情页
 */
@Composable
fun SystemAlbumViewScreen(
    albumName: String,
    images: List<ImageFile>,
    onNavigateBack: () -> Unit,
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    playMotionSound: Boolean = false,
    motionSoundVolume: Int = 100,
    /** 深扫结论（实况/屏幕录制）。与相册详情页、四清单页同一份 Room 缓存。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup? = null,
    /** 下拉刷新：真的重读 MediaStore。null = 这页不支持。 */
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    /** r179：查看器上滑软删（softDeleteToRecycleBin）。null = 手势不启用。 */
    onDeleteImages: ((List<ImageFile>) -> Unit)? = null,
    /** r179：查看器下滑归类（copyImagesToAlbum）。null = 手势不启用。 */
    onCopyToAlbum: ((List<String>, String) -> Unit)? = null,
    /** r179：归类弹窗的图集列表（onCopyToAlbum 目标）。 */
    albums: List<com.tabula.v3.data.model.Album> = emptyList()
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current
    val pageScope = rememberCoroutineScope()
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF1C1C1E)
    val secondaryTextColor = LqColor.secondaryText()

    var viewerState by remember { mutableStateOf<SwipeableViewerState?>(null) }
    // r179：下滑归类的待归类图与选图集弹窗开关
    var pendingClassifyImage by remember { mutableStateOf<ImageFile?>(null) }
    var showClassifyPicker by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    // r297：与手机图集页同一份双模式状态与共享切换构件。
    var viewMode by remember { mutableStateOf(MediaViewMode.GRID) }
    val listState = rememberLazyListState()

    // 返回拦截
    BackHandler(enabled = viewerState != null) {
        viewerState = null
    }

    // 筛选与排序：与相册详情页、四清单页同一套构件与语义（之前这页整条栏都没有，
    // 同一个相册从"图集"进能筛、从"系统相册"进不能筛）。
    var filter by remember { mutableStateOf(CollectionFilter()) }
    var sort by remember { mutableStateOf(CollectionSort.TIME_NEWEST) }
    // r278（方案六）：时间轴「只看这月」（与相册详情同一口径，合并进 CollectionFilter.month）。
    var timelineMonth by remember { mutableStateOf<java.time.YearMonth?>(null) }

    // 深扫类型（实况/屏幕录制）只在选中它们时才查缓存：上万张逐条查库不值得。
    val needsFeatureLookup =
        filter.kind == MediaFilter.LIVE || filter.kind == MediaFilter.SCREEN_RECORDING

    val visibleImages = remember(images, filter, sort, needsFeatureLookup, featureLookup, timelineMonth) {
        // 键用 URI 而不是裸 id：这一页现在照片+视频同列，两张表的 `_ID` 各自自增、同号是必然，
        // 按 id 回表会把「同号的那一张」当成筛选结果，翻页范围也就跟着错。
        val byKey = images.associateBy { it.key }
        val entries = images.map { img ->
            val feature = if (needsFeatureLookup) featureLookup?.lookup(img.uri.toString()) else null
            CollectionEntry(
                id = img.key,
                title = img.displayName,
                subtitle = "",
                isVideo = img.isVideo,
                sizeBytes = img.size,
                timeMillis = img.dateModified,
                relativePath = img.relativePath,
                mimeType = img.mimeType ?: mimeFromName(img.displayName),
                isLive = feature?.isLive,
                isScreenRecording = feature?.isScreenRecording,
                durationMillis = img.durationMillis
            )
        }
        CollectionSorts.apply(
            CollectionFilters.apply(entries, filter.copy(month = timelineMonth), System.currentTimeMillis()),
            sort
        )
            .mapNotNull { byKey[it.id] }
    }

    // r297：整条多选链。口径与手机图集 / NAS 四清单 / 回收站一致：
    // 选区只含当前可见结果；取消到空集仍留在多选态；退出只走顶栏取消或返回键。
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedImageIds by remember { mutableStateOf(setOf<String>()) }
    var showDeleteImagesConfirm by remember { mutableStateOf(false) }
    var showAlbumPicker by remember { mutableStateOf(false) }

    val visibleKeys = remember(visibleImages) { visibleImages.map { it.key } }
    LaunchedEffect(visibleKeys) {
        val pruned = SystemAlbumSelectionPolicy.pruneToVisible(selectedImageIds, visibleKeys)
        if (pruned.size != selectedImageIds.size) selectedImageIds = pruned
    }

    val dragSelectState = remember(visibleImages) {
        StringDragSelectState(
            items = { visibleImages },
            itemKey = { it.key },
            selectedIds = { selectedImageIds },
            onSelectionChange = { newSelection -> selectedImageIds = newSelection },
            onEnterSelectionMode = { if (!isSelectionMode) isSelectionMode = true }
        )
    }

    fun toggleSelection(key: String) {
        selectedImageIds = SystemAlbumSelectionPolicy.toggle(selectedImageIds, key)
    }
    fun toggleSelectAll() {
        selectedImageIds = SystemAlbumSelectionPolicy.toggleAll(selectedImageIds, visibleKeys)
    }
    fun exitSelectionMode() {
        isSelectionMode = false
        selectedImageIds = emptySet()
    }
    BackHandler(enabled = isSelectionMode) { exitSelectionMode() }

    // 副标题的量词按这批条目里到底有什么来写。
    val videoCount = remember(images) { images.count { it.isVideo } }
    val photoCount = images.size - videoCount

    // r231：查看器单张的系统分享（本地张）。
    val share = rememberShareLauncher()

    // 筛选/排序换了就回到顶部：停在第 400 行看一份只剩 3 张的结果，看起来像"筛坏了"。
    // r297：列表模式也要回顶，与手机图集页同一条口径。
    LaunchedEffect(filter, sort, timelineMonth) {
        if (viewMode == MediaViewMode.LIST) listState.scrollToItem(0) else gridState.scrollToItem(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
        // 注意：statusBarsPadding 移到 Column 内部，确保 ViewerOverlay 的坐标系与 boundsInRoot() 一致
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 顶部栏：r297 与手机图集页同一套「多选态 / 普通态」切换。
            AnimatedContent(
                targetState = isSelectionMode,
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "systemAlbumTopBar"
            ) { selectionMode ->
                if (selectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { exitSelectionMode() }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "取消",
                                tint = textColor
                            )
                        }
                        Text(
                            text = "已选 ${selectedImageIds.size} 项",
                            color = textColor,
                            fontSize = LqFont.Title,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { toggleSelectAll() }) {
                            Text(
                                text = if (selectedImageIds.size == visibleImages.size) "取消全选" else "全选",
                                color = LqColor.AccentBlue,
                                fontSize = LqFont.Callout,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = textColor
                            )
                        }

                        Column(modifier = Modifier.weight(1f).clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            // r297：点标题/统计列回最新，与手机图集页同一条口径。
                            val scrolled = if (viewMode == MediaViewMode.LIST) listState.firstVisibleItemIndex
                            else gridState.firstVisibleItemIndex
                            if (scrolled > 0) {
                                pageScope.launch {
                                    if (viewMode == MediaViewMode.LIST) listState.animateScrollToItem(0)
                                    else gridState.animateScrollToItem(0)
                                }
                            }
                        }) {
                            Text(
                                text = albumName,
                                color = textColor,
                                fontSize = LqFont.Title,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = AlbumCountLabel.summary(photoCount, videoCount),
                                color = secondaryTextColor,
                                fontSize = LqFont.Caption
                            )
                        }
                        // r297：复用 r295a 那枚 34dp 单图标，全 App 第 7 页一处不落。
                        ViewModeToggle(viewMode, textColor) { viewMode = it }
                    }
                }
            }

            // 获取导航栏高度，实现沉浸式效果
            val navBarHeight = WindowInsets.navigationBars
                .asPaddingValues().calculateBottomPadding()
            
            // r278：宫格容器包一层 Box——右侧月度时间轴与底部筛选 Dock 都是宫格的悬浮层。
            val timelineMonths = remember(images) { MonthTimelinePolicy.distinctMonthsDesc(images.map { it.dateModified }) }

            // r281：当前可视月（thumb 停位用）。
            val currentMonthIndex by remember(visibleImages, timelineMonths) {
                derivedStateOf {
                    // r297：列表模式读 listState，宫格读 gridState（与手机图集页同一口径）。
                    val idx = (if (viewMode == MediaViewMode.LIST) {
                        listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index
                    } else {
                        gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.index
                    }) ?: return@derivedStateOf -1
                    val img = visibleImages.getOrNull(idx) ?: return@derivedStateOf -1
                    timelineMonths.indexOf(MonthTimelinePolicy.monthKey(img.dateModified))
                }
            }
            // r282：滚动信息（顶部统计行原位显示时间/地点）+ 月度地点缓存。
            var scrollInfoVisible by remember { mutableStateOf(false) }
            var scrollInfoMonth by remember { mutableIntStateOf(-1) }
            var scrollInfoHideJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            val monthPlaceCache = remember { mutableStateMapOf<Int, String>() }
            var scrubLines by remember { mutableStateOf<List<String>>(emptyList()) }
            LaunchedEffect(currentMonthIndex, timelineMonths) {
    if (currentMonthIndex < 0 || timelineMonths.isEmpty()) return@LaunchedEffect
    scrollInfoMonth = currentMonthIndex
    scrollInfoHideJob?.cancel()
    scrollInfoVisible = true
    scrollInfoHideJob = launch {
        kotlinx.coroutines.delay(1000)
        scrollInfoVisible = false
    }
}
            var placeLookupMonth by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(currentMonthIndex, timelineMonths, visibleImages) {
                val idx = currentMonthIndex
                if (idx < 0) return@LaunchedEffect
                val mk = timelineMonths.getOrNull(idx) ?: return@LaunchedEffect
                if (monthPlaceCache.containsKey(mk)) return@LaunchedEffect
                placeLookupMonth = mk
            }
            LaunchedEffect(placeLookupMonth, visibleImages) {
                val mk = placeLookupMonth ?: return@LaunchedEffect
                if (monthPlaceCache.containsKey(mk)) return@LaunchedEffect
                val img = visibleImages.firstOrNull { MonthTimelinePolicy.monthKey(it.dateModified) == mk }
                if (img == null) {
                    monthPlaceCache[mk] = ""
                } else {
                    val place = withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            val exif = com.tabula.v3.data.repository.MediaInfoReader.readImage(
                                context, img.uri, com.tabula.v3.ui.components.FileFacts(name = img.displayName)
                            ).first
                            com.tabula.v3.data.repository.MediaInfoReader.placeNameIfEnabled(
                                context, exif.latitude, exif.longitude
                            )
                        }.getOrNull()
                    }.let { p -> p ?: "" }
                    monthPlaceCache[mk] = place
                }
            }
            val scrollInfoVisible2 = scrollInfoVisible && currentMonthIndex >= 0
            Box(Modifier.weight(1f)) {
                if (viewMode == MediaViewMode.LIST) {
                    // r297：列表行几何与手机图集页 / 回收站逐项一致（横12 纵8 行距8 / 56dp 缩略图
                    // / 8dp 圆角 / 12dp 卡片圆角 / 8dp 内边距 / 12dp 图文间距 / 卡片色 / 选中圈门控）。
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = 8.dp + navBarHeight + if (isSelectionMode) 80.dp else 64.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .gridDragHandlerString(dragSelectState, isSelectionMode = isSelectionMode)
                    ) {
                        lazyItems(visibleImages, key = { it.key }) { image ->
                            val isSelected = image.key in selectedImageIds
                            Row(
                                Modifier
                                    .onGloballyPositioned { coordinates ->
                                        val position = coordinates.positionInWindow()
                                        val size = coordinates.size
                                        dragSelectState.registerItemBounds(
                                            image.key,
                                            ItemBounds(
                                                left = position.x,
                                                top = position.y,
                                                right = position.x + size.width,
                                                bottom = position.y + size.height
                                            )
                                        )
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDarkTheme) Color(0xFF1C1C1E) else Color.White)
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            if (isSelectionMode) toggleSelection(image.key)
                                            else {
                                                val index = visibleImages.indexOf(image).coerceAtLeast(0)
                                                viewerState = SwipeableViewerState(
                                                    images = visibleImages,
                                                    initialIndex = index,
                                                    sourceRect = SourceRect()
                                                )
                                            }
                                        },
                                        onLongClick = {
                                            HapticFeedback.heavyTap(context)
                                            if (!isSelectionMode) isSelectionMode = true
                                            selectedImageIds = selectedImageIds + image.key
                                        }
                                    )
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))) {
                                    AsyncImage(
                                        model = image.uri,
                                        contentDescription = image.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (image.isVideo) {
                                        Text(
                                            "▶",
                                            color = Color.White,
                                            fontSize = LqFont.Caption,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        image.displayName,
                                        fontSize = LqFont.Body,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        SystemAlbumSelectionPolicy.subtitle(image.size, image.dateModified),
                                        fontSize = LqFont.Caption,
                                        color = secondaryTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelectionMode) SelectionBadge(isSelected, Modifier)
                            }
                        }
                    }
                } else {
            com.tabula.v3.ui.components.PullRefreshGrid(
                refreshing = refreshing,
                onRefresh = { onRefresh?.invoke() },
                modifier = Modifier.fillMaxSize()
            ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = 4.dp,
                    // r278：底部给筛选 Dock 留位；r297：多选态让位给批量动作条。
                    bottom = 4.dp + navBarHeight + if (isSelectionMode) 80.dp else 64.dp
                ),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .gridDragHandlerString(dragSelectState, isSelectionMode = isSelectionMode)
            ) {
                // key 按 URI：照片与视频同号是必然，撞 key 会让整页崩在组合阶段。
                items(visibleImages, key = { it.key }) { image ->
                    Box(Modifier.onGloballyPositioned { coordinates ->
                        val position = coordinates.positionInWindow()
                        val size = coordinates.size
                        dragSelectState.registerItemBounds(
                            image.key,
                            ItemBounds(
                                left = position.x,
                                top = position.y,
                                right = position.x + size.width,
                                bottom = position.y + size.height
                            )
                        )
                    }) {
                    PhotoGridItem(
                        image = image,
                        showHdrBadge = showHdrBadges,
                        showMotionBadge = showMotionBadges,
                        onClick = { sourceRect ->
                            // 翻页范围 = 当前筛选结果，否则筛完只剩 3 张却能滑到第 200 张。
                            val index = visibleImages.indexOf(image).coerceAtLeast(0)
                            viewerState = SwipeableViewerState(
                                images = visibleImages,
                                initialIndex = index,
                                sourceRect = sourceRect
                            )
                        },
                        isSelectionMode = isSelectionMode,
                        isSelected = image.key in selectedImageIds,
                        onLongPress = {
                            HapticFeedback.heavyTap(context)
                            if (!isSelectionMode) {
                                isSelectionMode = true
                                selectedImageIds = setOf(image.key)
                            }
                        },
                        onToggleSelect = { toggleSelection(image.key) }
                    )
                    }
                }
            }
            }
                }

            // r278（方案三/六）：右侧月度时间轴（无分组头，月份 → visibleImages 序号直查）。
            // r297：多选态让位给批量动作条，与手机图集页同一口径。
            if (!isSelectionMode && timelineMonths.size >= 3) {
                MonthTimelineRail(
                    onScrub = { frac ->
                        // r297：列表模式也要能按时间轴比例拖动，两套滚动状态 mode-aware。
                        val total = if (viewMode == MediaViewMode.LIST) listState.layoutInfo.totalItemsCount
                        else gridState.layoutInfo.totalItemsCount
                        if (total > 0) {
                            val target = (frac * (total - 1)).toInt().coerceIn(0, total - 1)
                            pageScope.launch {
                                if (viewMode == MediaViewMode.LIST) listState.scrollToItem(target)
                                else gridState.scrollToItem(target)
                            }
                            val img = visibleImages.getOrNull(target)
                            if (img != null) {
                                val mk = MonthTimelinePolicy.monthKey(img.dateModified)
                                val place = monthPlaceCache[mk]?.takeIf { it.isNotBlank() }
                                scrubLines = listOf(
                                    MonthTimelinePolicy.label(mk, java.time.YearMonth.now().year)
                                ) + (place?.let { listOf(it) } ?: emptyList())
                            } else {
                                scrubLines = emptyList()
                            }
                        }
                    },
                    scrubLines = scrubLines,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxHeight()
                        .padding(top = 60.dp, bottom = 240.dp)
                )
            }

            // r278（方案五）：底部筛选 Dock（本页五维度，无分组）。
            // r297：多选态让位给批量动作条，与手机图集页 / 回收站同一口径。
            if (!isSelectionMode) {
            FilterDock(
                activeCount = listOf(
                    filter.kind != MediaFilter.ALL,
                    filter.size != SizeBucket.ALL,
                    filter.duration != DurationBucket.ALL,
                    filter.time != TimeBucket.ALL,
                    sort != CollectionSort.TIME_NEWEST,
                    timelineMonth != null
                ).count { it },
                sections = listOf(
                    FilterSectionSpec(
                        label = "类型",
                        optionLabels = MediaFilter.entries.map { MediaClassification.labelOf(it) },
                        selectedLabel = MediaClassification.labelOf(filter.kind)
                    ) { i -> filter = filter.copy(kind = MediaFilter.entries[i]) },
                    FilterSectionSpec(
                        label = "大小",
                        optionLabels = SizeBucket.entries.map { it.label },
                        selectedLabel = filter.size.label
                    ) { i -> filter = filter.copy(size = SizeBucket.entries[i]) },
                    FilterSectionSpec(
                        label = "时长",
                        optionLabels = DurationBucket.entries.map { it.label },
                        selectedLabel = filter.duration.label
                    ) { i -> filter = filter.copy(duration = DurationBucket.entries[i]) },
                    FilterSectionSpec(
                        label = "时间",
                        optionLabels = timelineMonth
                            ?.let { listOf("只看 ${it.monthValue} 月") + TimeBucket.entries.map { b -> b.label } }
                            ?: TimeBucket.entries.map { it.label },
                        selectedLabel = timelineMonth?.let { "只看 ${it.monthValue} 月" } ?: filter.time.label
                    ) { i ->
                        val activeMonth = timelineMonth
                        if (activeMonth != null) {
                            if (i == 0) return@FilterSectionSpec
                            val picked = TimeBucket.entries[i - 1]
                            filter = filter.copy(time = picked)
                            if (picked == TimeBucket.ALL) timelineMonth = null
                        } else {
                            filter = filter.copy(time = TimeBucket.entries[i])
                        }
                    },
                    FilterSectionSpec(
                        label = "排序",
                        optionLabels = CollectionSort.entries.map { it.label },
                        selectedLabel = sort.label
                    ) { i -> sort = CollectionSort.entries[i] }
                ),
                resultLine = "结果 ${visibleImages.size} 张 · 原共 ${images.size} 张",
                onReset = {
                    filter = CollectionFilter()
                    timelineMonth = null
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)  // r280：与首页「卡片/图库」胶囊同一放置（navigationBarsPadding+24）
            )
            }
            }
        }

        // r297：多选态底部批量动作条（复用全 App 同一份 BatchActionBar / BatchActionItem）。
        AnimatedVisibility(
            visible = SystemAlbumSelectionPolicy.showBulkBar(isSelectionMode, selectedImageIds.size),
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            BatchActionBar {
                if (onCopyToAlbum != null) {
                    BatchActionItem(
                        icon = Icons.Outlined.ContentCopy,
                        label = "复制到图集",
                        tint = Color(0xFF30D158),
                        onClick = { showAlbumPicker = true }
                    )
                }
                BatchActionItem(
                    icon = Icons.Outlined.Share,
                    label = "分享",
                    tint = LqColor.AccentBlue,
                    onClick = {
                        val keys = SystemAlbumSelectionPolicy.orderedKeys(selectedImageIds, visibleKeys)
                        share(visibleImages.filter { it.key in keys }
                            .map { ShareIntents.targetOf(it) })
                    }
                )
                if (onDeleteImages != null) {
                    BatchActionItem(
                        icon = Icons.Outlined.Delete,
                        label = "删除",
                        tint = Color(0xFFFF3B30),
                        onClick = { showDeleteImagesConfirm = true }
                    )
                }
            }
        }

        // r297：批量删除确认框（与手机图集页同一份文案；走 softDeleteToRecycleBin，可从回收站还原）。
        if (showDeleteImagesConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteImagesConfirm = false },
                containerColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White,
                title = {
                    Text(
                        text = "删除图片",
                        color = if (isDarkTheme) Color.White else Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "确定要把选中的 ${selectedImageIds.size} 张图片移入回收站吗？\n\n移入后可在回收站还原。",
                        color = secondaryTextColor
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val keys = SystemAlbumSelectionPolicy.orderedKeys(selectedImageIds, visibleKeys)
                        onDeleteImages?.invoke(visibleImages.filter { it.key in keys })
                        showDeleteImagesConfirm = false
                        exitSelectionMode()
                        HapticFeedback.mediumTap(context)
                    }) {
                        Text("删除", color = Color(0xFFFF3B30), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteImagesConfirm = false }) {
                        Text("取消", color = LqColor.AccentBlue)
                    }
                }
            )
        }

        // r297：批量复制到图集（复用 r179 下滑归类那一个弹窗构件，不新造）。
        if (showAlbumPicker) {
            AlbumPickerDialog(
                albums = albums,
                allImages = images,
                title = "复制到图集",
                onAlbumSelected = { targetAlbumId ->
                    val keys = SystemAlbumSelectionPolicy.orderedKeys(selectedImageIds, visibleKeys)
                    onCopyToAlbum?.invoke(keys, targetAlbumId)
                    showAlbumPicker = false
                    exitSelectionMode()
                    HapticFeedback.mediumTap(context)
                },
                onDismiss = { showAlbumPicker = false },
                isDarkTheme = isDarkTheme
            )
        }

        // 查看器 - 支持左右滑动切换图片 + r179 处置手势（上滑软删/下滑归类）
        viewerState?.let { state ->
            SwipeableViewerOverlay(
                viewerState = state,
                onDismiss = { viewerState = null },
                showHdr = showHdrBadges,
                showMotionPhoto = showMotionBadges,
                playMotionSound = playMotionSound,
                motionSoundVolume = motionSoundVolume,
                onShare = { image -> share(listOf(ShareIntents.targetOf(image))) },
                onDeleteImage = onDeleteImages?.let { callback ->
                    { image ->
                        callback(listOf(image))
                        // 从查看器列表摘除；删空了关查看器
                        val remaining = state.images.filterNot { it.key == image.key }
                        viewerState = if (remaining.isEmpty()) null else state.copy(images = remaining)
                    }
                },
                onClassifyImage = if (onCopyToAlbum != null) {
                    { image -> pendingClassifyImage = image; showClassifyPicker = true }
                } else null
            )
        }

        // r179：下滑归类的选图集弹窗
        if (showClassifyPicker && pendingClassifyImage != null) {
            AlbumPickerDialog(
                albums = albums,
                allImages = images,
                title = "归类到图集",
                onAlbumSelected = { targetAlbumId ->
                    pendingClassifyImage?.let { image ->
                        onCopyToAlbum?.invoke(listOf(image.key), targetAlbumId)
                    }
                    pendingClassifyImage = null
                    showClassifyPicker = false
                },
                onDismiss = { pendingClassifyImage = null; showClassifyPicker = false },
                isDarkTheme = isDarkTheme
            )
        }
    }
}

/**
 * 简单的照片网格项（复用）
 * 包含 HDR/Live 标识
 */
@Composable
private fun PhotoGridItem(
    image: ImageFile,
    showHdrBadge: Boolean,
    showMotionBadge: Boolean,
    onClick: (SourceRect) -> Unit,
    // r297：多选参数，默认值让查看器之外的旧调用点（如有）零改动。
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongPress: () -> Unit = {},
    onToggleSelect: () -> Unit = {}
) {
    val context = LocalContext.current
    val imageLoader = remember { CoilSetup.getImageLoader(context) }
    val coordinatesHolder = remember { SystemLayoutCoordinatesHolder() }

    // 占位符背景色 - 在图片加载前显示，避免空白闪烁
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    val placeholderColor = if (isDarkTheme) androidx.compose.ui.graphics.Color(0xFF2C2C2E) else androidx.compose.ui.graphics.Color(0xFFE5E5EA)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(4.dp))
            .onGloballyPositioned { coordinates ->
                coordinatesHolder.value = coordinates
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    HapticFeedback.lightTap(context)
                    if (isSelectionMode) {
                        onToggleSelect()
                    } else {
                        val rect = coordinatesHolder.value?.takeIf { it.isAttached }?.boundsInRoot()
                        val sourceRect = if (rect != null) {
                            SourceRect(
                                x = rect.left,
                                y = rect.top,
                                width = rect.width,
                                height = rect.height,
                                cornerRadius = 4f  // 与 RoundedCornerShape 一致
                            )
                        } else {
                            SourceRect()
                        }
                        onClick(sourceRect)
                    }
                },
                onLongClick = onLongPress
            )
    ) {
        // 缓存键按 URI —— 照片与视频两张表的 `_ID` 同号是必然，共用键会让视频拿到同号照片的缩略图。
        val cacheKey = remember(image.key) { "sys_grid_${image.key}" }
        
        // 先绘制占位符背景
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(placeholderColor)
        )
        
        if (image.isVideo) {
            // 系统相册页现在照片+视频同列：Coil 不解码视频 URI，走与相册详情页同一份首帧构件。
            VideoTileFrame(image.uri, image.displayName)
        } else AsyncImage(
            model = ImageRequest.Builder(context)
                .data(image.uri)
                .size(Size(240, 240))  // 缩略图只需要小尺寸，大幅减少解码压力
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.RGB_565)
                // 启用硬件位图加速（Android 8.0+）- 更快的渲染
                .allowHardware(true)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                // 禁用 crossfade 动画 - 直接显示，减少视觉延迟
                .crossfade(false)
                .build(),
            contentDescription = image.displayName,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        
        // HDR 标识 + 实况小徽标（r277 方案 B：Live 文字方签退役，改右下角同心圆）
        val badgeInfo = rememberImageBadges(
            image = image, 
            showHdr = showHdrBadge, 
            showMotion = showMotionBadge
        )
        val badges = badgeInfo.textBadges
        
        if (badges.isNotEmpty() && !isSelectionMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
            ) {
                badges.forEach { badge ->
                    Box(
                        modifier = Modifier
                            .background(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(3.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            color = Color.White,
                            fontSize = LqFont.Micro,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        
        // r277 方案 B：实况照片 → 右下角白描边同心圆小徽标（无文字）
        if (badgeInfo.isLive && !isSelectionMode) {
            com.tabula.v3.ui.components.LivePhotoMiniBadge(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )
        }

        // r297：多选态遮罩 + 勾选圈，与手机图集页宫格同一套；
        // 列表模式用的是 22dp 的 SelectionBadge，两边各自沿用既有构件，不混用。
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isSelected) Color.Black.copy(alpha = 0.3f) else Color.Transparent)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(24.dp)
                    .shadow(2.dp, CircleShape)
                    .background(
                        color = if (isSelected) LqColor.AccentBlue else Color.White.copy(alpha = 0.9f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "已选中",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.Transparent, CircleShape)
                            .clip(CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(2.dp)
                                .background(Color.White, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

private class SystemLayoutCoordinatesHolder(var value: LayoutCoordinates? = null)

/**
 * 记住照片网格项的标识
 * 使用 EXIF/XMP 数据进行真正的 HDR/Motion 检测
 */
@Composable
private fun rememberImageBadges(
    image: ImageFile,
    showHdr: Boolean,
    showMotion: Boolean
): com.tabula.v3.ui.components.MediaBadgeInfo {
    val features = com.tabula.v3.ui.util.rememberImageFeatures(
        image = image,
        enableHdr = showHdr,
        enableMotion = showMotion
    )
    
    // r277 方案 B：Live 不再进文字方签列表（改右下角同心圆小徽标），只留 HDR。
    val badges = mutableListOf<String>()
    if (showHdr && features?.isHdr == true) {
        badges.add("HDR")
    }
    
    return com.tabula.v3.ui.components.MediaBadgeInfo(
        textBadges = badges,
        isLive = showMotion && features?.isMotionPhoto == true
    )
}
