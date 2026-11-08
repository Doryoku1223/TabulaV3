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
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF1C1C1E)
    val secondaryTextColor = LqColor.secondaryText()

    var viewerState by remember { mutableStateOf<SwipeableViewerState?>(null) }
    // r179：下滑归类的待归类图与选图集弹窗开关
    var pendingClassifyImage by remember { mutableStateOf<ImageFile?>(null) }
    var showClassifyPicker by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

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

    // 副标题的量词按这批条目里到底有什么来写。
    val videoCount = remember(images) { images.count { it.isVideo } }
    val photoCount = images.size - videoCount

    // r231：查看器单张的系统分享（本地张）。
    val share = rememberShareLauncher()

    // 筛选/排序换了就回到顶部：停在第 400 行看一份只剩 3 张的结果，看起来像"筛坏了"。
    LaunchedEffect(filter, sort, timelineMonth) { gridState.scrollToItem(0) }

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
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = textColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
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
            }

            // 获取导航栏高度，实现沉浸式效果
            val navBarHeight = WindowInsets.navigationBars
                .asPaddingValues().calculateBottomPadding()
            
            // r278：宫格容器包一层 Box——右侧月度时间轴与底部筛选 Dock 都是宫格的悬浮层。
            val timelineMonths = remember(images) { MonthTimelinePolicy.distinctMonthsDesc(images.map { it.dateModified }) }
            val gridScope = rememberCoroutineScope()

            // r281：当前可视月（thumb 停位用）。
            val currentMonthIndex by remember(visibleImages, timelineMonths) {
                derivedStateOf {
                    val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull()
                        ?: return@derivedStateOf -1
                    val img = visibleImages.getOrNull(info.index) ?: return@derivedStateOf -1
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
                    // r278：底部给筛选 Dock 留位。
                    bottom = 4.dp + navBarHeight + 64.dp
                ),
                state = gridState,
                modifier = Modifier.fillMaxSize()
            ) {
                // key 按 URI：照片与视频同号是必然，撞 key 会让整页崩在组合阶段。
                items(visibleImages, key = { it.key }) { image ->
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
                        }
                    )
                }
            }
            }

            // r278（方案三/六）：右侧月度时间轴（无分组头，月份 → visibleImages 序号直查）。
            if (timelineMonths.size >= 3) {
                MonthTimelineRail(
                    onScrub = { frac ->
                        val total = gridState.layoutInfo.totalItemsCount
                        if (total > 0) {
                            val target = (frac * (total - 1)).toInt().coerceIn(0, total - 1)
                            gridScope.launch { gridState.scrollToItem(target) }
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
    onClick: (SourceRect) -> Unit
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
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                HapticFeedback.lightTap(context)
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
        
        if (badges.isNotEmpty()) {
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
        if (badgeInfo.isLive) {
            com.tabula.v3.ui.components.LivePhotoMiniBadge(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )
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
