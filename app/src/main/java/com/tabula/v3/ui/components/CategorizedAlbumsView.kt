package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.rememberAppPreferences
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.util.StringDragSelectState
import com.tabula.v3.ui.util.gridDragHandlerString
import com.tabula.v3.ui.util.itemDragReceiverString
import com.tabula.v3.ui.util.rememberStringDragSelectState
import com.tabula.v3.ui.util.toggleSelection
import kotlin.math.roundToInt
import com.tabula.v3.ui.components.rememberReduceMotion
import com.tabula.v3.ui.theme.LqColor

/**
 * 图库页的分类相册视图。
 *
 * 两类数据源分区渲染：
 * 1. App 图集 —— 应用内自建/置顶的图集，支持拖拽排序。
 * 2. 系统相册桶 —— 按 BUCKET_DISPLAY_NAME 聚合的 MediaStore 目录。
 *
 * 顶部还承载 NAS 清单四瓦片（0 项清单收成瓦片区下的小字，见 r505）。
 */
@Composable
fun CategorizedAlbumsView(
    // r808（性能审计 §五）：图库主页入口的 7 个集合参数改不可变类型 —— 这一层重组一次会牵动
    // 整页图集/瓦片，父层（DeckGalleryGrid）改传 ImmutableList/Set 后这些子树可跳过。
    appAlbums: ImmutableList<Album>?,
    systemBuckets: ImmutableList<LocalImageRepository.SystemBucket>?,
    allImages: ImmutableList<ImageFile>,
    onAppAlbumClick: (Album) -> Unit,
    onSystemBucketClick: (String) -> Unit,
    /** r577：收藏虚拟相册瓦片（手机图集最后面）。 */
    favoritesAlbum: Album?,
    /** r577：收藏瓦片封面 = 最新一张收藏照片。null 时退回 emoji 占位。 */
    favoritesCover: com.tabula.v3.data.model.ImageFile?,
    onReorderAlbums: (List<String>) -> Unit,
    // ????????????
    isSelectionMode: Boolean,
    selectedIds: ImmutableSet<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onEnterSelectionMode: (initialId: String) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onCreateAlbumClick: (() -> Unit)? = null,
    hideHeaders: Boolean = false,
    // ????????????
    listState: LazyListState = rememberLazyListState(),
    topPadding: Dp = 100.dp,
    // ????????
    headerContent: (@Composable () -> Unit)? = null,
    userScrollEnabled: Boolean = true,
    disableImageLoading: Boolean = false,
    // ???????????????????????????????
    /** r578：往年今天条数（>0 才在图库顶出入口卡）。调用方用 memoriesOf 现算。 */
    memoriesCount: Int = 0,
    onMemoriesClick: () -> Unit = {},
    otherAlbums: ImmutableList<Album> = persistentListOf(),
    onFavoritesClick: () -> Unit = {},
    // ????"????"?????
    onOtherAlbumsClick: () -> Unit = {},
    // ??"????"?????
    /**
     * 「图库 → NAS 清单」的四行。null = 没启用 NAS 同步，整段不出现 ——
     * 不用 NAS 的人不该在图库里看到四个永远为 0 的入口。
     */
    nasRows: ImmutableList<com.liangqing.photos.deck.NasGalleryRow>? = null,
    onNasRowClick: (com.liangqing.photos.deck.DeckListKind) -> Unit = {},
    /** NAS 侧封面加载（路径 → URL / Basic 头）。null 时 NAS 封面退回图标占位。 */
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    /**
     * 「滚到 NAS 清单」信号：计数器，每加一次就从列表顶部滚到「NAS 清单」段头。
     * 「NAS 同步」页的两个图库入口用它 —— 跳进图库后 NAS 清单就在眼前，不用再滚半屏去找。
     */
    scrollToNasSignal: Int = 0,
    /** 图库把列表分成两大类时的第一段段头（手机图集）。null = 不加（其他调用方维持原样）。 */
    phoneSectionTitle: String? = null,
    /** NAS 清单段头的说明文字（如"同步差异 · 10:32 更新"）。null 退回"同步差异"。 */
    nasSyncNote: String? = null,
    /** NAS 清单段头的手动刷新按钮。null = 不显示。 */
    onNasRefresh: (() -> Unit)? = null,
    /** 整页下拉刷新：真的重读 MediaStore + 重扫 NAS。null = 不支持。 */
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false) {
    val context = LocalContext.current
    // r821：图集 id → 图片 的查找表（整库级），在**源头**转成不可变，下游三个宫格组件
    // （DraggableAlbumsGridInternal / SimpleAlbumsGridInternal / 封面取值）都不用各自再转。
    val imageMap = remember(allImages) { allImages.associateBy { it.id }.toImmutableMap() }

    // 「NAS 清单」段头在 LazyColumn 里的序号。item 的出现顺序是确定的，按同一套条件数出来；
    // 改动上面的 item 结构时必须同步改这里（两边都有注释互指）。
    val nasHeaderIndex = remember(
        appAlbums, systemBuckets, otherAlbums, nasRows, headerContent, hideHeaders, phoneSectionTitle, memoriesCount
    ) {
        var index = 0
        if (memoriesCount > 0) index += 1        // r578：往年今天入口卡（图库顶）
        if (headerContent != null) index += 1
        if (appAlbums != null) {
            if (!hideHeaders || phoneSectionTitle != null) index += 1 // 段头（App 图集 / 手机图集）
            index += 1                            // 空态 / 拖拽网格 / 横向列表，三选一恰好一个 item
            if (systemBuckets != null) index += 1 // 段后间隔
        }
        if (otherAlbums.isNotEmpty()) index += 1  // 「其他相册」卡
        // r587：收藏并入手机图集网格（同一个 item 内），不再单独占 item，这里不 +1。
        // 返回值就是「NAS 清单」段头的索引（= 它前面所有 item 的数量）；r650 段可能整段
        // 不渲染（五份清单全空），跳转那边自己判存在性，这里不用动。
        index                                     // nas_section_header
    }
    LaunchedEffect(scrollToNasSignal) {
        if (scrollToNasSignal > 0) {
            // r650：NAS 段在五份清单全为 0 时不渲染，此时没有可滚的目标（滚过去会越界）。
            if (nasRows == null || nasRows.none { it.count > 0 }) return@LaunchedEffect
            // 刚组合时列表可能还没完成首次布局，此时滚动会被布局重置：等 totalItemsCount>0 再滚。
            while (listState.layoutInfo.totalItemsCount == 0) {
                kotlinx.coroutines.delay(50)
            }
            if (nasHeaderIndex < listState.layoutInfo.totalItemsCount) {
                listState.animateScrollToItem(nasHeaderIndex)
            }
        }
    }
    val selectableIds = remember(appAlbums, systemBuckets) {
        buildList {
            appAlbums?.forEach { add(it.id) }
            systemBuckets?.forEach { add(it.name) }
        }
    }
    val dragSelectState = rememberStringDragSelectState(
        items = selectableIds,
        itemKey = { it },
        selectedIds = selectedIds,
        onSelectionChange = onSelectionChange,
        onEnterSelectionMode = {}
    )
    val startSelectionForId: (String) -> Unit = { id ->
        if (isSelectionMode) {
            onSelectionChange(toggleSelection(selectedIds, id))
        } else {
            onEnterSelectionMode(id)
        }
    }
    
    // ??????????????? LazyColumn ????
    var isDraggingAlbum by remember { mutableStateOf(false) }
    
    // ========== ?????????? ==========
    // ??????????????????????????500ms ??????????????
    // ?????????????"??????"???????????????????????????
    var enableDragging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500)
        enableDragging = true
    }

    // task: P2 底部胶囊压内容
    // 底部「卡片 / 图库」胶囊（DeckScreen 里那枚 ModeToggle）会随系统字号自己长高，而这里的
    // 底部内边距原先写死 100dp ⇒ 字号 2.0 时最后一行瓦片被胶囊压住。
    // 胶囊高度构成（ModeToggle.kt：外层 Box padding 4dp ×2 + 每段 Box vertical 8dp ×2 + 一行文字）：
    //   4 + 8 + 行高 24 + 8 + 4 = 48dp @ fontScale 1.0
    // 其中「行高 24dp」来自 MaterialTheme.typography.bodyLarge 的行高——
    // ModeToggle 的 Text 只覆盖了字号（未改行高），所以行高仍按 bodyLarge 走、跟着系统字号缩放。
    // 真机 r513 量到胶囊 [360,2454][600,2598] = 144px = 48dp（@3x），与上式逐 dp 对得上。
    // 这 48dp 里只有 24dp 那行文字随字号缩放，其余 24dp（4+8+8+4）是固定内边距 ⇒
    // 每 +1.0 倍字号胶囊正好长高 24dp。内容底距按同量跟上，间隙才和 1.0 倍时一样：
    // fontScale = 1.0 时增量为 0 ⇒ 仍是逐字的 100.dp（正常字号零变化）。
    val fontScale = LocalDensity.current.fontScale
    val galleryBottomInset = 100.dp + ((fontScale - 1f).coerceAtLeast(0f) * 24).dp

    // 图库主页也要能下拉刷新：整页重读（图集 + 系统相册 + NAS 清单一起）。
    // 顶栏是叠在这个框上的，指示器不往下让就会被标题栏压住 —— 用调用方量到的真实顶栏高。
    PullRefreshGrid(
        refreshing = refreshing,
        onRefresh = { onRefresh?.invoke() },
        modifier = modifier,
        indicatorTopInset = topPadding
    ) {
    // r519：这里原来复用调用方的同一 modifier 实例——外层 PullRefreshGrid 已挂一次，
    // 内层 LazyColumn 再挂一次 = 同帧两个节点共享同一 Modifier 链（r479 出货级崩溃
    // 「Recording currently in progress」的同款模式，本仓库实测过会闪退）。改用新实例
    // 保留布局意图（fillMaxSize + 拖选 handler），modifier 单点只挂 PullRefreshGrid。
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .gridDragHandlerString(
            dragSelectState,
            autoScrollBy = { delta -> listState.scrollBy(delta) }
        ),
        contentPadding = PaddingValues(top = topPadding, bottom = galleryBottomInset),
        userScrollEnabled = userScrollEnabled && !isDraggingAlbum  // ???????????
    ) {
        // r578：往年今天入口卡（图库顶）——N>0 才出现；点进虚拟相册（AlbumViewScreen，
        // 宫格/查看器/收藏心形与其他相册全一致）。视觉与 OtherAlbumsCard 同语言。
        if (memoriesCount > 0) {
            item(key = "memories_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onMemoriesClick
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📅",
                        fontSize = LqFont.Title,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.albums_view_memories_title),
                            color = textColor,
                            fontSize = LqFont.Callout,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.albums_view_memories_subtitle, memoriesCount),
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption
                        )
                    }
                    Text(
                        text = "›",
                        color = secondaryTextColor,
                        fontSize = LqFont.Title
                    )
                }
            }
        }
        if (headerContent != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    headerContent()
                }
            }
        }
        // App ??????? (???? appAlbums ??? null ????)
        if (appAlbums != null) {
            if (!hideHeaders) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.albums_view_app_section_title),
                        subtitle = stringResource(R.string.albums_view_section_count, appAlbums.size),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor
                    )
                }
            } else if (phoneSectionTitle != null) {
                // 图库分两大类时的第一段段头（手机图集）；序号被 nasHeaderIndex 复刻计算。
                item(key = "phone_section_header") {
                    SectionHeader(
                        title = phoneSectionTitle,
                        subtitle = stringResource(R.string.albums_view_phone_section_subtitle, appAlbums.size),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor
                    )
                }
            }

            if (appAlbums.isEmpty()) {
                // ??????????????????
                item {
                    if (onCreateAlbumClick != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CreateAlbumCard(
                                onClick = onCreateAlbumClick,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                            // ????????????????????
                            Spacer(modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    } else {
                        EmptyAlbumHint(
                            text = stringResource(R.string.albums_view_empty_albums),
                            textColor = secondaryTextColor
                        )
                    }
                }
            } else if (hideHeaders) {
                // ??????? 3 ????????
                // ??????????????????????500ms ??????????????
                item {
                    if (enableDragging) {
                        // ???2??????????????????
                        DraggableAlbumsGridInternal(
                            albums = appAlbums,
                            allImages = allImages,
                            imageMap = imageMap,
                            onAlbumClick = onAppAlbumClick,
                            onReorder = onReorderAlbums,
                            onCreateAlbumClick = onCreateAlbumClick,
                            isSelectionMode = isSelectionMode,
                            selectedIds = selectedIds,
                            onSelectionChange = onSelectionChange,
                            onStartSelection = startSelectionForId,
                            dragSelectState = dragSelectState,
                            onDraggingChange = { dragging -> isDraggingAlbum = dragging },
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            isDarkTheme = isDarkTheme,
                            lazyListState = listState,
                            favoritesAlbum = favoritesAlbum,
                            favoritesCover = favoritesCover,
                            onFavoritesClick = onFavoritesClick,
                            disableImageLoading = disableImageLoading
                        )
                    } else {
                        // ???1???????????????????????????
                        SimpleAlbumsGridInternal(
                            albums = appAlbums,
                            imageMap = imageMap,
                            onAlbumClick = onAppAlbumClick,
                            onCreateAlbumClick = onCreateAlbumClick,
                            isSelectionMode = isSelectionMode,
                            selectedIds = selectedIds,
                            onSelectionChange = onSelectionChange,
                            onStartSelection = startSelectionForId,
                            dragSelectState = dragSelectState,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            isDarkTheme = isDarkTheme,
                            favoritesAlbum = favoritesAlbum,
                            favoritesCover = favoritesCover,
                            onFavoritesClick = onFavoritesClick,
                            disableImageLoading = disableImageLoading
                        )
                    }
                }
            } else {
                item {
                    // 图集瓦片：与下方「NAS 清单」四格同一套栅格 —— 一行三个、封面自适应铺满。
                    // 之前这里是固定 140dp 的横滑条，两段并排看格子大小对不齐。
                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        val tileCover = GalleryTiles.coverSize(maxWidth)
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            maxItemsInEachRow = GalleryTiles.COLUMNS,
                            horizontalArrangement = Arrangement.spacedBy(GalleryTiles.spacing),
                            verticalArrangement = Arrangement.spacedBy(GalleryTiles.spacing)
                        ) {
                            if (onCreateAlbumClick != null) {
                                CreateAlbumCardHorizontal(
                                    onClick = onCreateAlbumClick,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    coverSize = tileCover
                                )
                            }
                            appAlbums.forEach { album ->
                                val coverImage = album.coverImageId?.let { imageMap[it] }
                                AppAlbumCard(
                                    album = album,
                                    coverImage = coverImage,
                                    onClick = {
                                        if (isSelectionMode) {
                                            onSelectionChange(toggleSelection(selectedIds, album.id))
                                        } else {
                                            onAppAlbumClick(album)
                                        }
                                    },
                                    onLongClick = { startSelectionForId(album.id) },
                                    isSelectionMode = isSelectionMode,
                                    isSelected = album.id in selectedIds,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    disableImageLoading = disableImageLoading,
                                    coverSize = tileCover
                                )
                            }
                        }
                    }
                }
            }

            // ??? (??????????????)
            if (systemBuckets != null) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        // "????"??????????????????
        if (otherAlbums.isNotEmpty()) {
            item(key = "other_albums_card") {
                OtherAlbumsCard(
                    count = otherAlbums.size,
                    totalImages = otherAlbums.sumOf { it.imageCount },
                    onClick = onOtherAlbumsClick,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isDarkTheme = isDarkTheme,
                    // r505：收纳图集的前 3 张封面叠瓦预览（与 AppAlbumCard 同一条 coverImageId→URI 通路）。
                    // r818：最多 3 张，直接转（不必 remember）。
                    coverUris = otherAlbums.mapNotNull { album ->
                        album.coverImageId?.let {
                            android.net.Uri.parse("content://media/external/images/media/$it")
                        }
                    }.take(3).toImmutableList()
                )
            }
        }

        // r587：收藏瓦片不再单独占 item —— 它现在是手机图集网格的最后一格
        // （Draggable / Simple 双分支都在 orderedAlbums 末尾渲染），孤行与两套栅格一并消失。

        // NAS 四份清单：呈现方式与 App 图集瓦片统一 —— 方块封面在上、名称/计数在下。
        // r650（用户报障：「NAS 清单里面如果有相册没有内容，就直接不显示，目前还显示一行文字，
        // 不美观」）：r505 把 0 项清单收成了瓦片区下面的一行小字，实测那行灰字既没信息量又
        // 像故障提示。现在**0 项直接不渲染**；五份清单全空时整段（标题 + 瓦片）一起收掉，
        // 不留孤零零的「NAS 清单」标题。
        if (nasRows != null && nasRows.any { it.count > 0 }) {
            // 序号被 nasHeaderIndex 复刻计算（见上）；改这里必须同步改那边。
            item(key = "nas_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.albums_view_nas_section_title),
                        color = textColor,
                        fontSize = LqFont.Title,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = nasSyncNote ?: stringResource(R.string.albums_view_nas_scan_pending),
                            color = secondaryTextColor,
                            fontSize = LqFont.Body
                        )
                        if (onNasRefresh != null) {
                            IconButton(
                                onClick = onNasRefresh,
                                modifier = Modifier
                                    .size(32.dp)
                                    .offset(x = PageInsets.NAS_REFRESH_OFFSET)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.albums_view_nas_refresh),
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            // r587（用户拍板全页统一）：NAS 瓦片改用与手机图集**完全相同**的行栅格 ——
            // Row + weight(1f)、12dp 边距、8dp 列距、12dp 圆角。以前 FlowRow + coverSize
            // 带 2dp 防掉行余量，封面比图集瓦片窄约 7dp，两段并排看格子对不齐。
            item(key = "nas_tiles") {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // r505（图库优化③用户勾选）：0 项清单不再占一格瓦片——
                    // 「大小不同 0 项 · 对齐中」长期灰在格子里像坏了；收成瓦片区
                    // 下面的一行小字，清单非 0 自动回到瓦片区。
                    val tiles = nasRows.filter { it.count > 0 }
                    for (rowStart in tiles.indices step GalleryTiles.COLUMNS) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(GalleryTiles.spacing)
                        ) {
                            for (col in 0 until GalleryTiles.COLUMNS) {
                                val i = rowStart + col
                                if (i < tiles.size) {
                                    val row = tiles[i]
                                    Box(modifier = Modifier.weight(1f)) {
                                        NasGalleryTile(
                                            row = row,
                                            onClick = { onNasRowClick(row.kind) },
                                            textColor = textColor,
                                            secondaryTextColor = secondaryTextColor,
                                            isDarkTheme = isDarkTheme,
                                            modifier = Modifier.fillMaxWidth(),
                                            nasUrlFor = nasUrlFor,
                                            nasAuthHeader = nasAuthHeader
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    // r650：0 项清单不再单独占一行小字（用户报障「还显示一行文字，不美观」）。
                    // 它们在上面 `filter { it.count > 0 }` 时就被过滤掉了；五份全空时整段
                    // （含「NAS 清单」标题）都不渲染，见外层条件。
                }
            }
        }

        // r298（用户拍板恢复入口）：系统相册段现在真的会渲染，段头必须无条件给 ——
        // 图库页传 hideHeaders=true，此前连这段段头一起被藏掉，只剩一堆无名列表行。
        // 本构件唯一调用点就是图库页（hideHeaders 恒为 true），所以这里去掉门控。
        if (systemBuckets != null) {
            item {
                SectionHeader(
                    title = stringResource(R.string.albums_view_system_section_title),
                    subtitle = stringResource(R.string.albums_view_section_count, systemBuckets.size),
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor
                )
            }

            if (systemBuckets.isEmpty()) {
                item {
                    EmptyAlbumHint(
                        text = stringResource(R.string.albums_view_empty_system_albums),
                        textColor = secondaryTextColor
                    )
                }
            } else {
                items(systemBuckets, key = { it.name }) { bucket ->
                    val coverImage = bucket.coverImageId?.let { imageMap[it] }
                    SystemBucketRow(
                        bucket = bucket,
                        coverImage = coverImage,
                        onClick = {
                            if (isSelectionMode) {
                                onSelectionChange(toggleSelection(selectedIds, bucket.name))
                            } else {
                                onSystemBucketClick(bucket.name)
                            }
                        },
                        onLongClick = { startSelectionForId(bucket.name) },
                        isSelectionMode = isSelectionMode,
                        isSelected = bucket.name in selectedIds,
                        dragSelectState = dragSelectState,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        isDarkTheme = isDarkTheme
                    )
                }
            }
        }

        // ???????
        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
    }
}

/**
 * ????????
 */
@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // r587：段头左缘与网格瓦片同一条线（全页 12dp）；NAS 段头同款。
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = textColor,
            fontSize = LqFont.Title,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            color = secondaryTextColor,
            fontSize = LqFont.Body
        )
    }
}

/**
 * ???????
 */
@Composable
private fun EmptyAlbumHint(
    text: String,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = LqFont.Body,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * ???????
 */
@Composable
internal fun SelectionIndicator(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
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
                contentDescription = stringResource(R.string.albums_view_selected),
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(Color.White, CircleShape)
                    .clip(CircleShape)
            )
        }
    }
}

/**
 * 图库页「一行三个」栅格的尺寸算法。
 *
 * 图集瓦片与 NAS 四格必须同宽，否则两段并排看格子对不齐 —— 所以公式只写这一处，
 * 两边都调它。以前图集固定 140dp、NAS 自适应约 117dp，就是这么漂开的。
 */
object GalleryTiles {
    const val COLUMNS = 3
    /** r587：与手机图集网格列距同值（全页一套栅格 12dp 边距 / 8dp 列距 / 12dp 圆角）。 */
    val spacing = 8.dp

    /** 减 2dp 余量：px/dp 取整误差可能让第三个差一两个像素掉行。 */
    fun coverSize(rowWidth: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp =
        ((rowWidth - spacing * (COLUMNS - 1)) / COLUMNS - 2.dp).coerceAtLeast(80.dp)
}

@Composable
internal fun AppAlbumCard(
    album: Album,
    coverImage: ImageFile?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    disableImageLoading: Boolean = false,  // ????????????????????
    /** 封面边长由外层栅格按「一行 3 个铺满」算出传入，与 NAS 四格同源。 */
    coverSize: androidx.compose.ui.unit.Dp = 140.dp
) {
    val context = LocalContext.current

    // ??? coverImage ? null ???? coverImageId??????? ID ???? URI ??? fallback
    val coverUri = coverImage?.uri 
        ?: album.coverImageId?.let { android.net.Uri.parse("content://media/external/images/media/$it") }
    
    // ????????????
    var loadFailed by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(coverSize)
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                onClick = {
                    HapticFeedback.lightTap(context)
                    onClick()
                },
                onLongClick = {
                    HapticFeedback.lightTap(context)
                    onLongClick()
                }
            )
    ) {
        // ????
        Box(
            modifier = Modifier
                .size(coverSize)
                .clip(RoundedCornerShape(16.dp))
                .background(LqColor.card(isDarkTheme))
        ) {
            if (disableImageLoading) {
                // ????????????????????????
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LqColor.fillStrong(isDarkTheme))
                )
            } else if (coverUri != null && !loadFailed) {
                // ??????? - ?????????????????????????
                val coverCacheKey = remember(album.id) { "album_thumb_${album.id}" }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverUri)
                        .size(coil.size.Size(180, 180))  // ???????????????
                        .precision(coil.size.Precision.INEXACT)
                        .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)  // ???????
                        .memoryCacheKey(coverCacheKey)
                        .diskCacheKey(coverCacheKey)
                        .allowHardware(true)
                        .crossfade(false)  // ?????????????
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { loadFailed = true }
                )
            } else {
                // 无封面时用应用图标占位（纯装饰，不参与 TalkBack 播报）。
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(R.drawable.logo)
                        .crossfade(80)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (isSelected) Color(0x33007AFF) else Color.Transparent)
                )
                SelectionIndicator(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 标题
        Text(
            text = album.name,
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // 数量
        Text(
            text = stringResource(R.string.albums_view_photo_count, album.imageCount),
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
    }
}

/**
 * App????????????????????????
 */
@Composable
private fun AppAlbumGridCard(
    album: Album,
    coverImage: ImageFile?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    /** 拖动抬起中：阴影只跟封面方块，不罩住下方名称/张数（r166 用户报障） */
    isDragging: Boolean = false,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    disableImageLoading: Boolean = false  // ????????????????????
) {
    val context = LocalContext.current
    
    // ??? coverImage ? null ???? coverImageId??????? ID ???? URI ??? fallback
    val coverUri = coverImage?.uri 
        ?: album.coverImageId?.let { android.net.Uri.parse("content://media/external/images/media/$it") }
    
    // ????????????
    var loadFailed by remember { mutableStateOf(false) }

    // 按下反馈只留触感：Material 默认水波纹画在整列（封面+名称+张数）的矩形边界上，
    // 会从圆角封面溢到下面的文字，看起来就是一块灰色矩形。
    val tileInteractionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = tileInteractionSource,
            indication = null,
            onClick = {
                HapticFeedback.lightTap(context)
                onClick()
            },
            onLongClick = {
                HapticFeedback.lightTap(context)
                onLongClick()
            }
        )
    } else {
        Modifier.clickable(
            interactionSource = tileInteractionSource,
            indication = null
        ) {
            HapticFeedback.lightTap(context)
            onClick()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.then(clickModifier)
    ) {
        // ???? - ??????????????????????????
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    // 抬起时阴影只跟封面方块的圆角。
                    // 放在外层（整列 = 封面+名称+张数）会在浅色模式画成一个罩住文字的灰色矩形框（r166）。
                    shape = RoundedCornerShape(12.dp)
                    shadowElevation = if (isDragging) 16f else 0f
                }
                .clip(RoundedCornerShape(12.dp))  // 3???????????
                .background(LqColor.card(isDarkTheme))
        ) {
            if (disableImageLoading) {
                // ????????????????????????
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LqColor.fillStrong(isDarkTheme))
                )
            } else if (coverUri != null && !loadFailed) {
                // ??????? - ?????????????????????????
                val coverCacheKey = remember(album.id) { "album_thumb_grid_${album.id}" }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverUri)
                        .size(coil.size.Size(150, 150))  // ????????3????????
                        .precision(coil.size.Precision.INEXACT)
                        .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)  // ???????
                        .memoryCacheKey(coverCacheKey)
                        .diskCacheKey(coverCacheKey)
                        .allowHardware(true)
                        .crossfade(false)  // ?????????????
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { loadFailed = true }
                )
            } else {
                // 无封面时用应用图标占位（纯装饰，不参与 TalkBack 播报）。
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(R.drawable.logo)
                        .crossfade(80)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (isSelected) Color(0x33007AFF) else Color.Transparent)
                )
                SelectionIndicator(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ???? - 3????????????
        Text(
            text = album.name,
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        // 数量
        Text(
            text = stringResource(R.string.albums_view_photo_count, album.imageCount),
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
    }
}

/**
 * NAS 清单瓦片。呈现方式与 App 图集卡片统一：方块封面在上、名称/计数在下。
 * 封面用真实缩略图（手机侧 content:// 或 NAS 侧 WebDAV），没有才退回图标占位。
 */
@Composable
internal fun NasGalleryTile(
    row: com.liangqing.photos.deck.NasGalleryRow,
    onClick: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    /** r587：宽度由外层 Row 的 weight(1f) 决定（与图集瓦片同源）；圆角 12dp 与图集卡一致。 */
    modifier: Modifier = Modifier,
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null
) {
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                HapticFeedback.lightTap(context)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(LqColor.fillStrong(isDarkTheme))
        ) {
            val coverLocalUri = row.coverLocalUri
            val coverNasPath = row.coverNasPath
            // r485：远端封面取不到（缓存清单里的文件已在 NAS 上删/移走 ⇒ 404）时，
            // 退回图标占位。以前这里什么都不画，瓦片是一块**空白方格**，看起来像坏了。
            var remoteFailed by remember(coverNasPath) { mutableStateOf(false) }
            val placeholder: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (row.kind) {
                            com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> Icons.Outlined.CloudDone
                            com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> Icons.Outlined.Smartphone
                            com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> Icons.AutoMirrored.Outlined.Rule
                            // r642：重复副本 —— 与「大小不同」的 Rule 区分开，用复制图标。
                            com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE -> Icons.Outlined.ContentCopy
                            com.liangqing.photos.deck.DeckListKind.QUARANTINE -> Icons.Outlined.Lock
                        },
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            when {
                coverLocalUri != null -> AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverLocalUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                coverNasPath != null && nasUrlFor != null && nasAuthHeader != null && !remoteFailed -> {
                    // r505：上次成功封面的记忆——第一帧就命中，候选链只在它失效时才逐条退让。
                    val appPrefs = rememberAppPreferences()
                    NasRowRemoteThumb(
                        nasPaths = row.nasCoverCandidates,
                        urlFor = nasUrlFor,
                        authHeader = nasAuthHeader,
                        preferredPath = appPrefs.nasCoverLastHit(row.kind.name),
                        onHit = { path -> appPrefs.recordNasCoverHit(row.kind.name, path) },
                        onFailed = { remoteFailed = true }
                    )
                }
                else -> placeholder()
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(row.kind.labelRes),
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when {
                !row.actionable -> stringResource(R.string.albums_view_nas_row_count_tripped, row.count)
                row.fromCache -> stringResource(R.string.albums_view_nas_row_count_aligning, row.count)
                else -> stringResource(R.string.albums_view_nas_row_count, row.count)
            },
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * NAS 远端封面：图片取缩略图、视频取首帧，复用隔离区/牌堆那条管线（限流 + 按字节缓存）。
 * 加载失败静默退回占位 —— 封面只是装饰，不该让这一行报错。
 */
/** r485：按扩展名判断是否值得走「抽视频首帧」那条慢路径。 */
private fun looksLikeVideo(path: String): Boolean {
    val ext = path.substringAfterLast('.', "").lowercase()
    return ext in setOf("mp4", "mov", "m4v", "3gp", "mkv", "avi", "webm", "ts", "mts")
}

@Composable
internal fun NasRowRemoteThumb(
    /** r485：候选链（按时间从新到旧）。逐个试，第一个取到的就是封面。 */
    nasPaths: List<String>,
    urlFor: (String) -> String,
    authHeader: () -> String,
    /** r505：上次成功取到图的那条路径（prefs 记忆）；在候选链里时第一条就试它，冷缓存秒出图。 */
    preferredPath: String? = null,
    /** r505：封面真的取到图时回调（调用方写 prefs 记忆，永远指向最近一次可用的路径）。 */
    onHit: ((String) -> Unit)? = null,
    /** 全部候选都取不到（404 / 超限 / 解码失败）时回调，调用方退图标占位。 */
    onFailed: (() -> Unit)? = null
) {
    val key = nasPaths.joinToString("|")
    var bitmap by remember(key) { mutableStateOf<android.graphics.Bitmap?>(null) }
    // r546：NAS 地址/账号可能被用户改过；这两个 provider 每次重组都是新 lambda，
    // 不取最新的话封面会一直用旧地址去拉（改了配置也刷不出来）。
    val latestUrlFor by androidx.compose.runtime.rememberUpdatedState(urlFor)
    val latestAuthHeader by androidx.compose.runtime.rememberUpdatedState(authHeader)
    LaunchedEffect(key) {
        // r505：记忆路径优先，其余按候选链原序。
        val ordered = if (preferredPath != null && preferredPath in nasPaths) {
            listOf(preferredPath) + nasPaths.filter { it != preferredPath }
        } else nasPaths
        for (path in ordered) {
            // r481：瓦片封面排查日志——与 NasSyncViewModel 的 refreshed 日志对读，
            // 看路径变没变、加载有没有跟上。
            android.util.Log.i("LqCover", "tile load path=$path")
            // r505：超时分层——图片缩略图正常几百毫秒，6s 足够；视频抽帧那条慢路径
            // 保持 12s（r485 实测它才是会卡 20s+ 的）。以前统一 12s，串行候选链最坏
            // 12s×N，灰格几十秒就是这么来的。
            val timeoutMs = if (looksLikeVideo(path)) 12_000L else 6_000L
            val loaded = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                com.liangqing.photos.ui.loadImageThumbnail(
                    url = latestUrlFor(path),
                    authHeader = latestAuthHeader(),
                    targetPx = 160,
                    prefixOnly = false
                ) ?: if (looksLikeVideo(path)) {
                    // 只有视频才去抽首帧。图片路径取不到时若也走 MediaMetadataRetriever，
                    // 404/网络异常会卡到超时（r485 实测 20s+ 不返回，封面一直空白，
                    // 候选链根本轮不到下一张）。
                    com.liangqing.photos.ui.loadVideoFrame(
                        url = latestUrlFor(path),
                        authHeader = latestAuthHeader(),
                        targetPx = 160
                    )
                } else null
            }
            if (loaded != null) {
                onHit?.invoke(path)
                bitmap = loaded
                return@LaunchedEffect
            }
        }
        onFailed?.invoke()
    }
    val decoded = bitmap
    if (decoded != null) {
        androidx.compose.foundation.Image(
            bitmap = decoded.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * ????????????????
 */
@Composable
internal fun SystemBucketRow(
    bucket: LocalImageRepository.SystemBucket,
    coverImage: ImageFile?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    dragSelectState: StringDragSelectState<String>,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelectionMode) {
                    Modifier.itemDragReceiverString(dragSelectState, bucket.name)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onClick()
                },
                onLongClick = {
                    HapticFeedback.lightTap(context)
                    onLongClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ?????
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LqColor.fillStrong(isDarkTheme))
        ) {
            if (coverImage != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverImage.uri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "🖼️", fontSize = LqFont.Headline)
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // ?????????
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bucket.name,
                color = textColor,
                fontSize = LqFont.Callout,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.albums_view_photo_count, bucket.imageCount),
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }

        // ???
        if (isSelectionMode) {
            SelectionIndicator(
                isSelected = isSelected,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = secondaryTextColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * ??????????????????
 */
@Composable
private fun CreateAlbumCard(
    onClick: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                HapticFeedback.lightTap(context)
                onClick()
            }
    ) {
        // ???? - ??? + ??
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(LqColor.fillStrong(isDarkTheme)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                color = LqColor.secondaryText(),
                fontSize = LqFont.Hero,
                fontWeight = FontWeight.Light
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 标题
        Text(
            text = stringResource(R.string.albums_view_create_album),
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        // ??????????????????????????
        Text(
            text = " ",
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
    }
}

/**
 * ????????????????????
 */
@Composable
internal fun CreateAlbumCardHorizontal(
    onClick: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    /** 与图集瓦片同宽，否则「新建图集」那一格会比旁边的相册小一圈。 */
    coverSize: androidx.compose.ui.unit.Dp = 140.dp
) {
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(coverSize)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                HapticFeedback.lightTap(context)
                onClick()
            }
    ) {
        // ???? - ??? + ??
        Box(
            modifier = Modifier
                .size(coverSize)
                .clip(RoundedCornerShape(16.dp))
                .background(LqColor.fillStrong(isDarkTheme)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                color = LqColor.secondaryText(),
                fontSize = LqFont.Hero,
                fontWeight = FontWeight.Light
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 标题
        Text(
            text = stringResource(R.string.albums_view_create_album),
            color = textColor,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // ??????????????????????????
        Text(
            text = " ",
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
    }
}

/**
 * "????"????
 *
 * ??????????????"????"????
 */
@Composable
internal fun OtherAlbumsCard(
    count: Int,
    totalImages: Int,
    onClick: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    /** r505（图库优化④用户勾选）：收纳图集的前几张封面（content:// URI，最多 3 张），空 = 维持文件夹图标。 */
    coverUris: ImmutableList<android.net.Uri> = persistentListOf()
) {
    val context = LocalContext.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LqColor.card(isDarkTheme))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                HapticFeedback.lightTap(context)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // r505：有封面时画 iOS 文件夹卡同款的叠瓦预览（3 张、每张左移 28dp 重叠），
        // 白描边把层与层分开；没有封面维持原文件夹 emoji。
        if (coverUris.isEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LqColor.fillStrong(isDarkTheme)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "\uD83D\uDCC1",  // folder emoji (📁)
                    fontSize = LqFont.Title
                )
            }
        } else {
            Box(modifier = Modifier.size(width = (44.dp + 28.dp * (coverUris.size - 1)), height = 44.dp)) {
                coverUris.forEachIndexed { index, uri ->
                    coil.compose.AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = 28.dp * index)
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                2.dp,
                                LqColor.card(isDarkTheme),
                                RoundedCornerShape(10.dp)
                            )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.albums_view_other_albums_title),
                color = textColor,
                fontSize = LqFont.Body,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = stringResource(
                    R.string.albums_view_other_albums_subtitle,
                    count,
                    totalImages
                ),
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * ?????????????????????????
 * 
 * ?????????????3?????????????????????
 * ???????????????????
 * ??????????????????????????????
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun DraggableAlbumsGridInternal(
    // r821：四个集合入参改不可变（实参早已是 Immutable*，调用点不用改）。
    albums: ImmutableList<Album>,
    allImages: ImmutableList<ImageFile>,
    imageMap: ImmutableMap<Long, ImageFile>,
    onAlbumClick: (Album) -> Unit,
    onReorder: (List<String>) -> Unit,
    onCreateAlbumClick: (() -> Unit)?,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onStartSelection: (String) -> Unit,
    dragSelectState: StringDragSelectState<String>,
    onDraggingChange: (Boolean) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    lazyListState: LazyListState,
    /** r587：收藏虚拟相册，渲染为网格最后一格；不参与拖拽排序与多选。 */
    favoritesAlbum: Album? = null,
    favoritesCover: ImageFile? = null,
    onFavoritesClick: () -> Unit = {},
    disableImageLoading: Boolean = false  // ????????????????????
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    
    // ========== ?????????? ==========
    // ??????????????????????????????? StateFlow ??????? UI "????"
    var orderedAlbums by remember { mutableStateOf(albums) }
    
    // ?????? albums ?????????????????????????????????
    // ??? albums ?? ID ?????? key??????? order ??????????????
    val albumIds = remember(albums) { albums.map { it.id }.toSet() }
    LaunchedEffect(albumIds) {
        // ?? albums ????????????????/?????????????
        orderedAlbums = albums
    }
    
    // ?????
    var draggingAlbumId by remember { mutableStateOf<String?>(null) }
    var draggingStartIndex by remember { mutableIntStateOf(-1) }
    var currentTargetIndex by remember { mutableIntStateOf(-1) }  // ????????????
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    
    // ========== ????? ==========
    var hasDragged by remember { mutableStateOf(false) }  // ??????????????????????????????
    
    // ?????????
    val itemWidth = remember { mutableFloatStateOf(0f) }
    val itemHeight = remember { mutableFloatStateOf(0f) }
    val itemSpacing = with(density) { 8.dp.toPx() }  // ??????
    // r884（拍板）：320dp + 大字号（≥1.5）时 3 列降 2 列。3 列在 320dp 下每格仅 93dp，
    // 30sp 字号只放得下 4 个字形 ⇒ 图集名全变「Cam…」「Scre…」，用户认不出。
    // 2 列每格 144dp，「Camera」完整、「Screenshots」→「Screens…」可辨。其余情况仍是 3 列不变。
    val columnsPerRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) 2 else 3
    
    // ========== ???????????? ==========
    // ????????????? Y ???????????
    var currentTouchScreenY by remember { mutableFloatStateOf(0f) }
    // ??????????????
    var isAutoScrolling by remember { mutableStateOf(false) }
    // ???????????????????- ?????????????????????
    // ????? 50dp????????????????????????
    val edgeThresholdPx = with(density) { 50.dp.toPx() }
    // ???????????????????? 24-32dp????????????????
    val topSafeArea = with(density) { 40.dp.toPx() }
    // ????????????????????????????????????????????????
    val bottomSafeArea = with(density) { 24.dp.toPx() }
    // ??????????????/???
    val maxScrollSpeedPx = with(density) { 18.dp.toPx() }
    // ???????????????/???
    val minScrollSpeedPx = with(density) { 4.dp.toPx() }
    // ????????????????????????????????????
    var scrollCompensation by remember { mutableFloatStateOf(0f) }
    
    // ?????????
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    
    // ?????????? - ?????????????
    LaunchedEffect(draggingAlbumId) {
        if (draggingAlbumId != null) {
            // ???????????
            scrollCompensation = 0f
            // ??????????????????????
            android.util.Log.d("DragScroll", "=== ?????? ===")
            android.util.Log.d("DragScroll", "??????: $screenHeightPx, ?????????: $topSafeArea, ????????: $bottomSafeArea, ??????: $edgeThresholdPx")
            while (draggingAlbumId != null) {
                val touchY = currentTouchScreenY
                
                // ?????????????????
                // ????????????????????????? edgeThreshold ???????????????
                val topEdgeStart = topSafeArea
                val topEdgeEnd = topSafeArea + edgeThresholdPx
                // ????????????????? bottomSafeArea + edgeThreshold ??????????????????
                val bottomEdgeStart = screenHeightPx - bottomSafeArea - edgeThresholdPx
                val bottomEdgeEnd = screenHeightPx - bottomSafeArea
                
                when {
                    touchY > topEdgeStart && touchY < topEdgeEnd -> {
                        // ???????????? - ?????????????????????????
                        // ????? topEdgeStart?????????
                        val distanceFromEdgeStart = topEdgeEnd - touchY
                        val intensity = (distanceFromEdgeStart / edgeThresholdPx).coerceIn(0f, 1f)
                        val speed = minScrollSpeedPx + (maxScrollSpeedPx - minScrollSpeedPx) * intensity
                        val actualScrolled = lazyListState.scrollBy(-speed)
                        // ??????????????????????
                        // scrollBy ???????????????????????????????????????
                        scrollCompensation += actualScrolled
                        dragOffsetY += actualScrolled
                        isAutoScrolling = true
                        android.util.Log.d("DragScroll", "????????: touchY=$touchY, ????=[$topEdgeStart, $topEdgeEnd], intensity=$intensity, scrolled=$actualScrolled")
                    }
                    touchY > bottomEdgeStart && touchY < bottomEdgeEnd -> {
                        // ??????????? - ?????????????????????????
                        // ????? bottomEdgeEnd?????????
                        val distanceFromEdgeStart = touchY - bottomEdgeStart
                        val intensity = (distanceFromEdgeStart / edgeThresholdPx).coerceIn(0f, 1f)
                        val speed = minScrollSpeedPx + (maxScrollSpeedPx - minScrollSpeedPx) * intensity
                        val actualScrolled = lazyListState.scrollBy(speed)
                        // ??????????????????????
                        // scrollBy ???????????????????????????????????????
                        scrollCompensation += actualScrolled
                        dragOffsetY += actualScrolled
                        isAutoScrolling = true
                        android.util.Log.d("DragScroll", "???????: touchY=$touchY, ????=[$bottomEdgeStart, $bottomEdgeEnd], intensity=$intensity, scrolled=$actualScrolled")
                    }
                    else -> {
                        if (isAutoScrolling) {
                            android.util.Log.d("DragScroll", "??????: touchY=$touchY, ????????=[$topEdgeStart, $topEdgeEnd], ???????=[$bottomEdgeStart, $bottomEdgeEnd]")
                        }
                        isAutoScrolling = false
                    }
                }
                delay(16L)  // ? 60fps
            }
            isAutoScrolling = false
            scrollCompensation = 0f
            android.util.Log.d("DragScroll", "=== ??????? ===")
        }
    }
    
    // ????????????????????? + ?????- ???????????????????????
    val hasCreateButton = onCreateAlbumClick != null
    // ?????????????????????albumIndex ??? +1 ???????????????
    val gridOffset = if (hasCreateButton) 1 else 0
    
    // ????????????????????? albumIndex?????? gridIndex??
    fun getTargetIndex(startAlbumIndex: Int, offsetX: Float, offsetY: Float): Int {
        if (itemWidth.floatValue <= 0 || itemHeight.floatValue <= 0) return startAlbumIndex
        
        // ?????????????????
        val startGridIndex = startAlbumIndex + gridOffset
        val startRow = startGridIndex / columnsPerRow
        val startCol = startGridIndex % columnsPerRow
        
        // ????????????????????????????
        val cellWidth = itemWidth.floatValue + itemSpacing
        val cellHeight = itemHeight.floatValue + with(density) { 12.dp.toPx() }  // ??????
        
        val colOffset = (offsetX / cellWidth).roundToInt()
        val rowOffset = (offsetY / cellHeight).roundToInt()
        
        // ??????????????
        var newCol = startCol + colOffset
        var newRow = startRow + rowOffset
        
        // ????????????????????????????- ?????????????
        val totalGridItems = orderedAlbums.size + gridOffset
        val maxRow = (totalGridItems - 1) / columnsPerRow
        
        // ????????
        newRow = newRow.coerceIn(0, maxRow)
        
        // ???????????????
        var newGridIndex = newRow * columnsPerRow + newCol
        
        // ??????????????????????gridIndex = 0??
        if (hasCreateButton && newGridIndex < 1) {
            newGridIndex = 1
        }
        
        // ??????????????????????? - ?????????????
        // ????????? lastIndex ? -1 ???? coerceIn ????
        val maxGridIndex = orderedAlbums.lastIndex.coerceAtLeast(0) + gridOffset
        newGridIndex = newGridIndex.coerceIn(gridOffset, maxGridIndex)
        
        // ????? albumIndex
        return newGridIndex - gridOffset
    }
    
    // ??????????????????????????
    fun calculateDisplacement(albumIndex: Int): Pair<Float, Float> {
        if (draggingStartIndex < 0 || currentTargetIndex < 0) return 0f to 0f
        if (albumIndex == draggingStartIndex) return 0f to 0f  // ???????????????????
        
        val cellWidth = itemWidth.floatValue + itemSpacing
        val cellHeight = itemHeight.floatValue + with(density) { 12.dp.toPx() }
        
        // ???????????????????
        val fromIdx = draggingStartIndex
        val toIdx = currentTargetIndex
        
        if (fromIdx < toIdx) {
            // ????????fromIdx ?? toIdx ??????????????????
            if (albumIndex in (fromIdx + 1)..toIdx) {
                // ???????????????????????????
                val currentGridIndex = albumIndex + gridOffset
                val currentRow = currentGridIndex / columnsPerRow
                val currentCol = currentGridIndex % columnsPerRow
                
                val prevGridIndex = currentGridIndex - 1
                val prevRow = prevGridIndex / columnsPerRow
                val prevCol = prevGridIndex % columnsPerRow
                
                val dx = (prevCol - currentCol) * cellWidth
                val dy = (prevRow - currentRow) * cellHeight
                return dx to dy
            }
        } else if (fromIdx > toIdx) {
            // ????????toIdx ?? fromIdx ??????????????????
            if (albumIndex in toIdx until fromIdx) {
                // ???????????????????????????
                val currentGridIndex = albumIndex + gridOffset
                val currentRow = currentGridIndex / columnsPerRow
                val currentCol = currentGridIndex % columnsPerRow
                
                val nextGridIndex = currentGridIndex + 1
                val nextRow = nextGridIndex / columnsPerRow
                val nextCol = nextGridIndex % columnsPerRow
                
                val dx = (nextCol - currentCol) * cellWidth
                val dy = (nextRow - currentRow) * cellHeight
                return dx to dy
            }
        }
        
        return 0f to 0f
    }
    
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // ??????? - ?????????????
        val totalItems = (if (hasCreateButton) orderedAlbums.size + 1 else orderedAlbums.size) +
            (if (favoritesAlbum != null) 1 else 0)
        val rowCount = (totalItems + columnsPerRow - 1) / columnsPerRow
        
        for (rowIndex in 0 until rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (colIndex in 0 until columnsPerRow) {
                    val itemIndex = rowIndex * columnsPerRow + colIndex
                    
                    val createClick = onCreateAlbumClick
                    if (createClick != null && itemIndex == 0) {
                        // ?????????????????
                        CreateAlbumCard(
                            onClick = createClick,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        // ?????? - ?????????????
                        val albumIndex = if (hasCreateButton) itemIndex - 1 else itemIndex
                        
                        if (albumIndex in orderedAlbums.indices) {
                            val album = orderedAlbums[albumIndex]
                            
                            // ??? key ?? Compose ??????????????????????????????????????
                            androidx.compose.runtime.key(album.id) {
                                val isDragging = draggingAlbumId == album.id
                                val coverImage = album.coverImageId?.let { imageMap[it] }
                                
                                // ??????????
                                val (displacementX, displacementY) = calculateDisplacement(albumIndex)
                                
                                // ???????
                                val animatedDisplacementX by androidx.compose.animation.core.animateFloatAsState(
                                    targetValue = displacementX,
                                    animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
                                        androidx.compose.animation.core.snap()
                                    } else androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                    ),
                                    label = "displacement_x"
                                )
                                val animatedDisplacementY by androidx.compose.animation.core.animateFloatAsState(
                                    targetValue = displacementY,
                                    animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
                                        androidx.compose.animation.core.snap()
                                    } else androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                    ),
                                    label = "displacement_y"
                                )
                                
                                // ????????????????????
                                var cardScreenY by remember { mutableFloatStateOf(0f) }
                                // ???????????????????? Y ????
                                var touchStartScreenY by remember { mutableFloatStateOf(0f) }
                                // ??????????????????????????????????
                                var rawDragOffsetY by remember { mutableFloatStateOf(0f) }
                                // 长按1秒自动进入多选模式的定时器
                                var selectionTimerTriggered by remember { mutableStateOf(false) }
                                var selectionTimerJob by remember { mutableStateOf<Job?>(null) }
                                
                                Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        // 这一层只负责位移/缩放/层级。阴影**不要**放这里：
                                        // 本层边界是「封面 + 名称 + 张数」整列，浅色模式下会画成
                                        // 一个罩住文字的灰色矩形框（r166 用户报障）。阴影交给封面 Box。
                                        if (isDragging) {
                                            // ??????????????????
                                            translationX = dragOffsetX
                                            translationY = dragOffsetY
                                            scaleX = 1.05f
                                            scaleY = 1.05f
                                        } else {
                                            // ????????????????
                                            translationX = animatedDisplacementX
                                            translationY = animatedDisplacementY
                                        }
                                    }
                                    .onGloballyPositioned { coordinates ->
                                        if (itemWidth.floatValue == 0f) {
                                            itemWidth.floatValue = coordinates.size.width.toFloat()
                                            itemHeight.floatValue = coordinates.size.height.toFloat()
                                        }
                                        // ?????????????? Y ????
                                        cardScreenY = coordinates.positionInRoot().y
                                    }
                                    .then(
                                        if (isSelectionMode) {
                                            Modifier.itemDragReceiverString(dragSelectState, album.id)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .pointerInput(isSelectionMode, album.id) {
                                        if (!isSelectionMode) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { startOffset ->
                                                    HapticFeedback.heavyTap(context)
                                                    draggingAlbumId = album.id
                                                    draggingStartIndex = albumIndex
                                                    currentTargetIndex = albumIndex
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                    rawDragOffsetY = 0f
                                                    hasDragged = false  // ??????????
                                                    selectionTimerTriggered = false
                                                    // ???????????????????? Y ????
                                                    touchStartScreenY = cardScreenY + startOffset.y
                                                    currentTouchScreenY = touchStartScreenY
                                                    android.util.Log.d("DragScroll", "onDragStart: cardScreenY=$cardScreenY, startOffset.y=${startOffset.y}, touchStartScreenY=$touchStartScreenY")
                                                    onDraggingChange(true)
                                                    // 启动长按1秒自动进入多选模式的定时器
                                                    // detectDragGesturesAfterLongPress 约在400ms后触发 onDragStart，
                                                    // 再等600ms达到约1秒总时长
                                                    selectionTimerJob?.cancel()
                                                    selectionTimerJob = coroutineScope.launch {
                                                        delay(600L)
                                                        if (!hasDragged && !selectionTimerTriggered) {
                                                            selectionTimerTriggered = true
                                                            HapticFeedback.heavyTap(context)
                                                            onStartSelection(album.id)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    // ?????????
                                                    selectionTimerJob?.cancel()
                                                    selectionTimerJob = null
                                                    currentTouchScreenY = 0f
                                                    if (selectionTimerTriggered) {
                                                        // 已通过定时器进入多选模式，仅做清理
                                                    } else if (!hasDragged) {
                                                        HapticFeedback.lightTap(context)
                                                        onStartSelection(album.id)
                                                    } else {
                                                        val targetIdx = currentTargetIndex
                                                        val startIdx = draggingStartIndex
                                                        HapticFeedback.lightTap(context)
                                                        if (targetIdx != startIdx && targetIdx >= 0) {
                                                            val newList = orderedAlbums.toMutableList()
                                                            val item = newList.removeAt(startIdx)
                                                            newList.add(targetIdx, item)
                                                            // r821：本地顺序状态跟着参数变成 ImmutableList，赋值处转一次。
                                                            orderedAlbums = newList.toImmutableList()
                                                            onReorder(newList.map { it.id })
                                                        }
                                                    }
                                                    // ?????????????
                                                    draggingAlbumId = null
                                                    draggingStartIndex = -1
                                                    currentTargetIndex = -1
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                    rawDragOffsetY = 0f
                                                    hasDragged = false
                                                    selectionTimerTriggered = false
                                                    onDraggingChange(false)
                                                },
                                                onDragCancel = {
                                                    // ?????????
                                                    selectionTimerJob?.cancel()
                                                    selectionTimerJob = null
                                                    currentTouchScreenY = 0f
                                                    draggingAlbumId = null
                                                    draggingStartIndex = -1
                                                    currentTargetIndex = -1
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                    rawDragOffsetY = 0f
                                                    hasDragged = false
                                                    selectionTimerTriggered = false
                                                    onDraggingChange(false)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    // 定时器已触发多选，忽略后续拖动
                                                    if (selectionTimerTriggered) {
                                                        change.consume()
                                                        return@detectDragGesturesAfterLongPress
                                                    }
                                                    change.consume()
                                                    dragOffsetX += dragAmount.x
                                                    dragOffsetY += dragAmount.y
                                                    // ??????????????????????????????????
                                                    rawDragOffsetY += dragAmount.y
                                                    // 拖动阈值：40像素，避免手指微小抖动误判为拖动
                                                    val dragThreshold = 40f
                                                    if (!hasDragged && (kotlin.math.abs(dragOffsetX) > dragThreshold || kotlin.math.abs(dragOffsetY) > dragThreshold)) {
                                                        hasDragged = true
                                                        // 用户确实在拖动，取消多选定时器
                                                        selectionTimerJob?.cancel()
                                                    }
                                                    // ??????????????? Y ??????????????????
                                                    // ??????????????????????????
                                                    currentTouchScreenY = touchStartScreenY + rawDragOffsetY
                                                    // ??????????????????????????
                                                    val newTarget = getTargetIndex(draggingStartIndex, dragOffsetX, dragOffsetY)
                                                    if (newTarget != currentTargetIndex) {
                                                        currentTargetIndex = newTarget
                                                        HapticFeedback.lightTap(context)
                                                    }
                                                }
                                            )
                                        }
                                    }
                            ) {
                                AppAlbumGridCard(
                                    album = album,
                                    coverImage = coverImage,
                                    onClick = {
                                        if (isSelectionMode) {
                                            onSelectionChange(toggleSelection(selectedIds, album.id))
                                        } else if (!isDragging) {
                                            onAlbumClick(album)
                                        }
                                    },
                                    isSelectionMode = isSelectionMode,
                                    isSelected = album.id in selectedIds,
                                    isDragging = isDragging,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    modifier = Modifier.fillMaxWidth(),
                                    disableImageLoading = disableImageLoading
                                )
                            }
                            }  // ??? key ??
                        } else if (favoritesAlbum != null && albumIndex == orderedAlbums.size) {
                            // r587：收藏格 = 网格最后一格。不挂拖拽 pointerInput / 多选接收器，
                            // getTargetIndex 的上限仍按 orderedAlbums 算 ⇒ 它永远不是放置目标。
                            Box(modifier = Modifier.weight(1f)) {
                                AppAlbumGridCard(
                                    album = favoritesAlbum,
                                    coverImage = favoritesCover,
                                    onClick = onFavoritesClick,
                                    onLongClick = null,
                                    isSelectionMode = false,
                                    isSelected = false,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    modifier = Modifier.fillMaxWidth(),
                                    disableImageLoading = disableImageLoading
                                )
                            }
                        } else {
                            // ?????
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleAlbumsGridInternal(
    // r821：同上。
    albums: ImmutableList<Album>,
    imageMap: ImmutableMap<Long, ImageFile>,
    onAlbumClick: (Album) -> Unit,
    onCreateAlbumClick: (() -> Unit)?,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onStartSelection: (String) -> Unit,
    dragSelectState: StringDragSelectState<String>,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    /** r587：与 Draggable 分支同款收藏末格（前 500ms 走这里，漏改就会闪回孤行）。 */
    favoritesAlbum: Album? = null,
    favoritesCover: ImageFile? = null,
    onFavoritesClick: () -> Unit = {},
    disableImageLoading: Boolean = false
) {
    val context = LocalContext.current
    // r884（拍板）：320dp + 大字号（≥1.5）时 3 列降 2 列。3 列在 320dp 下每格仅 93dp，
    // 30sp 字号只放得下 4 个字形 ⇒ 图集名全变「Cam…」「Scre…」，用户认不出。
    // 2 列每格 144dp，「Camera」完整、「Screenshots」→「Screens…」可辨。其余情况仍是 3 列不变。
    val columnsPerRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) 2 else 3
    
    // ????????????????????? + ?????
    val hasCreateButton = onCreateAlbumClick != null
    val totalItems = (if (hasCreateButton) albums.size + 1 else albums.size) +
        (if (favoritesAlbum != null) 1 else 0)
    val rowCount = (totalItems + columnsPerRow - 1) / columnsPerRow
    
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        for (rowIndex in 0 until rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (colIndex in 0 until columnsPerRow) {
                    val itemIndex = rowIndex * columnsPerRow + colIndex
                    
                    val createClick = onCreateAlbumClick
                    if (createClick != null && itemIndex == 0) {
                        // ?????????????????
                        CreateAlbumCard(
                            onClick = createClick,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        // ??????
                        val albumIndex = if (hasCreateButton) itemIndex - 1 else itemIndex
                        
                        if (albumIndex in albums.indices) {
                            val album = albums[albumIndex]
                            val coverImage = album.coverImageId?.let { imageMap[it] }
                            
                            Box(modifier = Modifier.weight(1f)) {
                                AppAlbumGridCard(
                                    album = album,
                                    coverImage = coverImage,
                                    onClick = {
                                        if (isSelectionMode) {
                                            onSelectionChange(toggleSelection(selectedIds, album.id))
                                        } else {
                                            onAlbumClick(album)
                                        }
                                    },
                                    onLongClick = { onStartSelection(album.id) },
                                    isSelectionMode = isSelectionMode,
                                    isSelected = album.id in selectedIds,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isSelectionMode) {
                                                Modifier.itemDragReceiverString(dragSelectState, album.id)
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    disableImageLoading = disableImageLoading
                                )
                            }
                        } else if (favoritesAlbum != null && albumIndex == albums.size) {
                            // r587：收藏末格，与 Draggable 分支完全同款（不可拖拽 / 不可多选）。
                            Box(modifier = Modifier.weight(1f)) {
                                AppAlbumGridCard(
                                    album = favoritesAlbum,
                                    coverImage = favoritesCover,
                                    onClick = onFavoritesClick,
                                    onLongClick = null,
                                    isSelectionMode = false,
                                    isSelected = false,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    modifier = Modifier.fillMaxWidth(),
                                    disableImageLoading = disableImageLoading
                                )
                            }
                        } else {
                            // ?????
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
