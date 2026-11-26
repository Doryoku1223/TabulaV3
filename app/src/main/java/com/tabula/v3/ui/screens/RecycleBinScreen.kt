package com.tabula.v3.ui.screens

import androidx.activity.compose.BackHandler
import com.tabula.v3.ui.components.rememberImageBadges
import com.tabula.v3.ui.components.imageOrNull
import com.tabula.v3.ui.components.asViewerItem
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liangqing.photos.ui.MediaViewMode
import com.liangqing.photos.ui.ViewModeToggle
import com.tabula.v3.ui.util.itemDragReceiverString
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.components.lqGlassChip
import com.tabula.v3.ui.components.lqGlassChipColor
import com.tabula.v3.ui.components.LqConfirmDialog
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.MediaBadgeRow
import com.tabula.v3.ui.components.MotionPhotoPlayer
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.StringDragSelectState
import com.tabula.v3.ui.util.gridDragHandlerString
import com.tabula.v3.ui.util.gridDragHandlerLongPress
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.util.ItemBounds
import com.tabula.v3.ui.util.findActivity
import com.tabula.v3.ui.util.rememberImageFeatures
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.LqTopBarTitleAlignment

/**
 * 回收站屏幕 - 增强版 (重设计选中样式与弹窗)
 */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun RecycleBinScreen(
    // r807（性能审计 §五）：页面级入口签名吃不可变集合，调用点转换一次。
    deletedImages: ImmutableList<ImageFile>,
    onRestore: (ImageFile) -> Unit,
    onPermanentDelete: (ImageFile) -> Unit,
    onPermanentDeleteBatch: (List<ImageFile>) -> Unit,
    onClearAll: () -> Unit,
    onNavigateBack: () -> Unit,
    /** r250：自动过期开关（持久化在 AppPreferences）与触发回调（走 commitTrashDelete 链路）。 */
    autoExpireEnabled: Boolean = true,
    onAutoExpireChange: (Boolean) -> Unit = {},
    onAutoExpire: (List<ImageFile>) -> Unit = {},
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    playMotionSound: Boolean = true,
    motionSoundVolume: Int = 100
) {
    val context = LocalContext.current
    val imageLoader = CoilSetup.getImageLoader(context)

    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText(isDarkTheme)

    // 清空确认对话框
    var showClearDialog by remember { mutableStateOf(false) }
    
    // 全屏查看状态：与其它页面共用 SwipeableViewerOverlay（索引 + 源卡片位置给 Genie 入场）
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var viewerRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    
    // 多选模式状态
    var isSelectionMode by remember { mutableStateOf(false) }
    // 选择集用 URI 键而不是 MediaStore id：照片与视频两张表的 id 会重号，
    // 用 id 会让"勾中一个视频"同时选中同号照片，还原/彻底删除就打错对象。
    var selectedImages by remember { mutableStateOf<Set<String>>(emptySet()) }
    
    // 长按操作菜单
    // r520：sheetState 从未读取（长按菜单走了别的实现），删除。
    
    // 单项删除确认
    var imageToDelete by remember { mutableStateOf<ImageFile?>(null) }

    // r301：批量彻底删除的页面确认（此前批量直接跳到全局去向层，三个入口不一致）
    var pendingBatchDelete by remember { mutableStateOf<List<ImageFile>?>(null) }
    
    // 帮助提示对话框

    // 排序状态：true = 最新在前（倒序），false = 最早在前（正序）
    var sortDescending by remember { mutableStateOf(true) }

    // r250：自动过期——开关持久化在 AppPreferences；打开本页时把超 30 天的条目
    // 交给 onAutoExpire（commitTrashDelete 链路，去向走用户既定 recycleDeleteMode）。
    // 每次进入只触发一次（purgeDone 守卫），关页重进才会再判。
    val appPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    var autoExpire by remember { mutableStateOf(appPrefs.recycleAutoExpireEnabled) }
    var purgeDone by remember { mutableStateOf(false) }
    // r546：自动过期是**真删链路**，回调里带着调用方的作用域与 vm 引用。
    // 直接捕获 lambda 参数会让它停留在首次组合那份，这里取最新。
    val latestAutoExpire by androidx.compose.runtime.rememberUpdatedState(onAutoExpire)
    LaunchedEffect(deletedImages.size, autoExpire) {
        if (!autoExpire || purgeDone || deletedImages.isEmpty()) return@LaunchedEffect
        val expired = com.tabula.v3.data.repository.RecycleExpirePolicy.expired(
            deletedImages, System.currentTimeMillis()
        )
        if (expired.isNotEmpty()) {
            purgeDone = true
            latestAutoExpire(expired)
        }
    }

    // 按来源相册分组。回收站是"混装抽屉"，从不同相册删的东西堆在一起；
    // 想找回同一相册的几张时，分组比排序更省眼力。
    var groupByAlbum by remember { mutableStateOf(false) }

    // 网格滚动状态（以排序/分组方式为 key，切换时重建 state，直接从顶部开始）
    val staggeredGridState = remember(sortDescending, groupByAlbum) { LazyStaggeredGridState() }

    // r295b：宫格 / 列表双模式。宫格保留原来的 3 列瀑布流（用户要的是「能切换」，
    // 不是把宫格改成等高网格）；列表复用同一份 gridCells 与同一套拖选 / 选中 / 查看器链路，
    // 顶栏切换控件复用全 App 唯一的 ViewModeToggle 单图标构件。
    var viewMode by remember { mutableStateOf(MediaViewMode.GRID) }
    val listState = rememberLazyListState()

    // 排序后的图片列表（按移入回收站的时间排序）
    val sortedImages = remember(deletedImages, sortDescending) {
        if (sortDescending) {
            deletedImages.sortedByDescending { it.deletedAt }
        } else {
            deletedImages.sortedBy { it.deletedAt }
        }
    }

    /** 分组名：拿不到相册名的归进"未分类"，不猜。 */
    val gridCells = remember(sortedImages, groupByAlbum, sortDescending) {
        RecycleGrouping.cells(sortedImages, groupByAlbum, sortDescending)
    }

    // r231：查看器单张的系统分享。回收站的批量动作栏不加分享（那批的语义是"还原/彻底删除"，
    // 发一份没还原的副本出去只会让人以为已经还原了）。
    
    // 滑动多选状态
    val dragSelectState = remember(sortedImages) {
        StringDragSelectState(
            items = { sortedImages },
            itemKey = { it.key },
            selectedIds = { selectedImages },
            onSelectionChange = { newSelection ->
                selectedImages = newSelection
                // r293：拖选回退把选区减到空也不退出多选（只有返回键 / 顶栏取消 / 批量动作才退出）。
            },
            onEnterSelectionMode = {
                if (!isSelectionMode) {
                    isSelectionMode = true
                }
            }
        )
    }

    // 返回键处理
    BackHandler(enabled = viewerIndex != null || isSelectionMode) {
        when {
            viewerIndex != null -> viewerIndex = null
            isSelectionMode -> {
                isSelectionMode = false
                selectedImages = emptySet()
            }
        }
    }

    // 批量动作（底栏与其它页面同一形态：还原 / 彻底删除）
    fun restoreSelected() {
        selectedImages.forEach { key ->
            deletedImages.find { it.key == key }?.let { onRestore(it) }
        }
        isSelectionMode = false
        selectedImages = emptySet()
    }

    fun deleteSelected() {
        val imagesToDelete = selectedImages.mapNotNull { key ->
            deletedImages.find { it.key == key }
        }
        if (imagesToDelete.isNotEmpty()) {
            // r301：先弹页面确认（与单张 / 清空同一条），确认后才交给系统框。
            pendingBatchDelete = imagesToDelete
        }
        isSelectionMode = false
        selectedImages = emptySet()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
                .statusBarsPadding()
                // navigationBarsPadding 移到内容底部，实现沉浸式效果
        ) {
            // ========== 顶部栏 ==========
            if (isSelectionMode) {
                SelectionModeTopBar(
                    selectedCount = selectedImages.size,
                    // 全选即「当前排序下的全部项」——与手动逐条点出来的集合同一口径（都用 it.key）。
                    selectAllLabel = if (selectedImages.isNotEmpty() && selectedImages.size == sortedImages.size) {
                        context.getString(com.tabula.v3.R.string.common_deselect_all)
                    } else {
                        context.getString(com.tabula.v3.R.string.common_select_all)
                    },
                    onToggleSelectAll = {
                        selectedImages = if (selectedImages.size == sortedImages.size && sortedImages.isNotEmpty()) {
                            emptySet()
                        } else {
                            sortedImages.mapTo(HashSet()) { it.key }
                        }
                    },
                    textColor = textColor,
                    onCancel = {
                        isSelectionMode = false
                        selectedImages = emptySet()
                    }
                )
            } else {
                RecycleBinTopBar(
                    itemCount = deletedImages.size,
                    totalSizeBytes = deletedImages.sumOf { it.size },
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    viewMode = viewMode,
                    onViewModeChange = { viewMode = it },
                    sortDescending = sortDescending,
                    onToggleSort = { sortDescending = !sortDescending },
                    groupByAlbum = groupByAlbum,
                    onToggleGroup = { groupByAlbum = !groupByAlbum },
                    autoExpire = autoExpire,
                    onToggleAutoExpire = {
                        val next = !autoExpire
                        appPrefs.recycleAutoExpireEnabled = next
                        autoExpire = next
                        // 破坏性行为的开关要有当场可见的状态（§10）：点完直接报现在是哪一档。
                        Toast.makeText(
                            context,
                            if (next) context.getString(com.tabula.v3.R.string.recycle_auto_on_full)
                            else context.getString(com.tabula.v3.R.string.recycle_auto_off_full),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onBack = onNavigateBack,
                    onClearAll = {
                        if (deletedImages.isNotEmpty()) {
                            showClearDialog = true
                        }
                    }
                )
            }

            // r176：用户拍板删掉「系统最近删除自检」常驻诊断条（含「自检 / 重新检测」入口）。
            // 诊断能力本身保留在 SystemTrashCheck + CrashLog 的「诊断信息」导出里，只是不再占回收站首屏。

            // r255：自动过期开关从这一行挪进顶栏（用户报"长期占一行"）。
            // 行为不变：仍是 AppPreferences.recycleAutoExpireEnabled，进本页时对超 30 天条目生效。

            // ========== 内容区 ==========
            if (deletedImages.isEmpty()) {
                EmptyRecycleBin(
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor
                )
            } else {
                // 获取导航栏高度，实现沉浸式效果
                val navBarHeight = WindowInsets.navigationBars
                    .asPaddingValues().calculateBottomPadding()
                
                if (viewMode == MediaViewMode.GRID) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(
                        // r795：宽屏按相册宫格口径 +1 列（原来写死 3 列，720dp 上每格 236dp）。
                        com.tabula.v3.ui.components.LqResponsive.photoGridColumns(3)
                    ),
                    state = staggeredGridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .gridDragHandlerString(
                        dragSelectState,
                        autoScrollBy = { delta -> staggeredGridState.scrollBy(delta) }
                    ),
                    // r189：网格规格统一到相册宫格（4dp 边距、2dp 缝隙）——
                    // 此前 16dp 边距 + 12dp 间距让选中圆圈比其他页面偏离屏幕 12dp+，用户报不统一。
                    contentPadding = PaddingValues(
                        start = 4.dp,
                        end = 4.dp,
                        top = 4.dp,
                        bottom = 4.dp + navBarHeight  // 底部留出导航栏空间
                    ),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalItemSpacing = 2.dp
                ) {
                    items(
                        gridCells,
                        key = { cell ->
                            when (cell) {
                                is RecycleCell.Tile -> cell.image.key
                                is RecycleCell.Header -> "album:${cell.album}"
                            }
                        },
                        // 分组标题要横跨整行，否则会被塞进某一条瀑布流里，读起来像某张照片的名字。
                        span = { cell ->
                            if (cell is RecycleCell.Header) StaggeredGridItemSpan.FullLine
                            else StaggeredGridItemSpan.SingleLane
                        }
                    ) { cell ->
                        if (cell is RecycleCell.Header) {
                            RecycleAlbumHeader(cell.album, cell.count, secondaryTextColor)
                            return@items
                        }
                        val image = (cell as RecycleCell.Tile).image
                        val isSelected = selectedImages.contains(image.key)
                        
                        // 使用 Box 包装并注册位置：多选模式给拖拽勾选，其它时候给查看器的 Genie 入场
                        val tileCoordinates = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                        Box(
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                tileCoordinates.value = coordinates
                                if (isSelectionMode) {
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
                            }
                        ) {
                            val tileBadgeInfo = rememberImageBadges(image, showHdrBadges, showMotionBadges)
                            RecycleBinItem(
                                image = image,
                                imageLoader = imageLoader,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                badges = tileBadgeInfo.textBadges,
                                isLive = tileBadgeInfo.isLive,
                                onClick = {
                                    if (isSelectionMode) {
                                        // 在多选模式下切换选中
                                        if (!isSelected) HapticFeedback.lightTap(context)
                                        selectedImages = if (isSelected) {
                                            selectedImages - image.key
                                        } else {
                                            selectedImages + image.key
                                        }
                                    } else {
                                        // 打开全屏查看：源矩形给查看器做 Genie 入场
                                        val rect = tileCoordinates.value?.takeIf { it.isAttached }?.boundsInRoot()
                                        viewerRect = if (rect != null) {
                                            com.tabula.v3.ui.components.SourceRect(
                                                x = rect.left,
                                                y = rect.top,
                                                width = rect.width,
                                                height = rect.height
                                            )
                                        } else {
                                            com.tabula.v3.ui.components.SourceRect()
                                        }
                                        viewerIndex = sortedImages.indexOf(image)
                                    }
                                },
                                onLongClick = {
                                    if (!isSelectionMode) {
                                        // 进入多选模式，触发振动
                                        HapticFeedback.mediumTap(context)
                                        isSelectionMode = true
                                        selectedImages = setOf(image.key)
                                    }
                                }
                            )
                        }
                    }
                }
                } else {
                    // r295b：列表视图。同一份 gridCells（含分组标题）、同一套拖选 / 选中 /
                    // 查看器 / 长按进多选链路，只是把方形瓦片换成横排图文。
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .gridDragHandlerString(
                            dragSelectState,
                            autoScrollBy = { delta -> listState.scrollBy(delta) }
                        ),
                        // 列表视图几何与另两页列表一致（MediaBrowser.kt:409 /
                        // AlbumViewScreen.kt:1087 都是 12dp 横、8dp 纵、8dp 行间距）。
                        // 宫格分支仍是 4dp/2dp，因为宫格是密排、列表是卡片，两套几何本来就是分开的。
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = 8.dp + navBarHeight
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        lazyItems(
                            gridCells,
                            key = { cell ->
                                when (cell) {
                                    is RecycleCell.Tile -> cell.image.key
                                    is RecycleCell.Header -> "album:${cell.album}"
                                }
                            }
                        ) { cell ->
                            if (cell is RecycleCell.Header) {
                                RecycleAlbumHeader(cell.album, cell.count, secondaryTextColor)
                                return@lazyItems
                            }
                            val image = (cell as RecycleCell.Tile).image
                            val isSelected = selectedImages.contains(image.key)
                            RecycleListRow(
                                image = image,
                                imageLoader = imageLoader,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                cardColor = LqColor.card(isDarkTheme),
                                dragSelectState = dragSelectState,
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedImages = if (isSelected) {
                                            selectedImages - image.key
                                        } else {
                                            selectedImages + image.key
                                        }
                                    } else {
                                        // 列表行没有宫格卡片坐标，Genie 入场退化为中央展开。
                                        viewerRect = com.tabula.v3.ui.components.SourceRect()
                                        viewerIndex = sortedImages.indexOf(image)
                                    }
                                },
                                onLongClick = {
                                    if (!isSelectionMode) {
                                        HapticFeedback.mediumTap(context)
                                        isSelectionMode = true
                                        selectedImages = setOf(image.key)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // ========== 全屏图片查看器（全 App 统一 SwipeableViewerOverlay） ==========
        viewerIndex?.let { index ->
            com.tabula.v3.ui.components.SwipeableViewerOverlay(
                viewerState = com.tabula.v3.ui.components.SwipeableViewerState(
                    items = sortedImages.map { it.asViewerItem() },
                    initialIndex = index.coerceIn(0, (sortedImages.size - 1).coerceAtLeast(0)),
                    sourceRect = viewerRect
                ),
                onDismiss = { viewerIndex = null },
                showHdr = showHdrBadges,
                showMotionPhoto = showMotionBadges,
                playMotionSound = playMotionSound,
                motionSoundVolume = motionSoundVolume,

                actions = { item ->
                    item.imageOrNull?.let { image ->
                        RecycleViewerActions(
                            onRestore = {
                                onRestore(image)
                                if (sortedImages.size <= 1) viewerIndex = null
                            },
                            onDelete = { imageToDelete = image }
                        )
                    }
                }
            )
        }

        // 批量动作栏：与相册页/四清单/隔离区同一个外壳（渐变底 + 28dp 图标 + 13sp 文字纵排）
        AnimatedVisibility(
            visible = isSelectionMode && selectedImages.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            com.tabula.v3.ui.components.BatchActionBar {
                BatchActionItem(
                    icon = Icons.Outlined.Restore,
                    label = context.getString(com.tabula.v3.R.string.recycle_restore),
                    tint = TabulaColors.SuccessGreen,
                    onClick = { restoreSelected() }
                )
                BatchActionItem(
                    icon = Icons.Outlined.DeleteForever,
                    label = context.getString(com.tabula.v3.R.string.recycle_delete_forever),
                    tint = TabulaColors.DangerRed,
                    onClick = { deleteSelected() }
                )
            }
        }
    }

    // ========== 弹窗区域 ==========
    
    // 1. 清空回收站确认
    if (showClearDialog) {
        // 按下context.getString(com.tabula.v3.R.string.recycle_empty_action)前先说清这堆东西来自哪些相册（回收站是混装抽屉，不分相册就看不出丢了什么）。
        // 明细最多三行，超出的折叠成"另有 N 个相册"，项数守恒由 RecycleClearSummaryTest 守着。
        // r301：文案与另两个入口同源（`TrashConfirmCopy`）——去向 + 分相册明细 + 释放空间提示。
        val body = remember(deletedImages) { TrashConfirmCopy.clearBody(deletedImages) }
        LqConfirmDialog(
            title = context.getString(com.tabula.v3.R.string.recycle_empty_bin),
            // 文案必须跟真实去向一致：现在这些照片是**移入系统相册的「最近删除」**（30 天内可捞回），
            // 不是"无法撤销"。旧文案写"彻底删除、无法撤销"，会让人以为点下去就没了。
            text = body,
            confirmText = context.getString(com.tabula.v3.R.string.recycle_empty_action),
            cancelText = context.getString(com.tabula.v3.R.string.common_cancel),
            isDestructive = true,
            onConfirm = {
                onClearAll()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }

    // 2. 单张删除确认 (在全屏查看时)
    if (imageToDelete != null) {
        LqConfirmDialog(
            title = context.getString(com.tabula.v3.R.string.recycle_move_to_system),
            text = TrashConfirmCopy.singleBody(),
            confirmText = context.getString(com.tabula.v3.R.string.common_delete),
            cancelText = context.getString(com.tabula.v3.R.string.common_cancel),
            isDestructive = true,
            onConfirm = {
                imageToDelete?.let { image ->
                    onPermanentDelete(image)
                    if (deletedImages.size <= 1) {
                        viewerIndex = null
                    }
                }
                imageToDelete = null
            },
            onDismiss = { imageToDelete = null }
        )
    }

    // 3. 批量彻底删除确认（r301：三个入口统一在页面层确认一次，再去系统框）
    pendingBatchDelete?.let { targets ->
        LqConfirmDialog(
            title = TrashConfirmCopy.batchTitle(targets.size),
            text = TrashConfirmCopy.batchBody(targets.size),
            confirmText = context.getString(com.tabula.v3.R.string.common_delete),
            cancelText = context.getString(com.tabula.v3.R.string.common_cancel),
            isDestructive = true,
            onConfirm = {
                onPermanentDeleteBatch(targets)
                pendingBatchDelete = null
            },
            onDismiss = { pendingBatchDelete = null }
        )
    }
}

/**
 * r295b：回收站列表视图的一行。
 * 与宫格共用同一套 onClick / onLongClick / 拖选注册 / 查看器 / 批量动作链路，
 * 只是把方形瓦片换成「56dp 缩略图 + 文件名 + 大小·类型 + 选中圈」的横排，
 * 几何与 NAS 四清单的列表行保持一致（12dp 圆角、8dp 内边距、12dp 间距）。
 */
@Composable
private fun RecycleListRow(
    image: ImageFile,
    imageLoader: coil.ImageLoader,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    cardColor: Color,
    dragSelectState: StringDragSelectState<ImageFile>,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .itemDragReceiverString(dragSelectState, image.key)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LqColor.fillStrong(isDarkTheme)),
            contentAlignment = Alignment.Center
        ) {
            if (image.isVideo) {
                // 与宫格同一条视频首帧链路，避免列表里出现透明空格子。
                RecycleBinVideoThumb(image, 1f)
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = context.getString(com.tabula.v3.R.string.common_video),
                    tint = Color.White,
                    modifier = Modifier
                        .size(18.dp)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(image.uri)
                        .crossfade(100)
                        .build(),
                    contentDescription = image.displayName,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                image.displayName,
                color = textColor,
                fontSize = LqFont.Body,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                // r860（普查 A-1）：回收站主行是文件名，320dp + 字体 2.0 下会被硬裁且没有省略号。
                overflow = TextOverflow.Ellipsis
            )
            Text(
                // r304（用户 2026-11-09 拍板）：补「删除时间」，字段组合向 NAS 清单的
                // 「… · 大小 · 时间」靠。老账本迁移补的假时间戳（index+1）由纯函数挡掉。
                RecycleRowLabel.subtitle(
                    sizeText = android.text.format.Formatter.formatFileSize(context, image.size),
                    isVideo = image.isVideo,
                    deletedAtMillis = image.deletedAt
                ),
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                maxLines = 1,
                // r860：副行「大小 · 删除时间」同样会变长（MB/GB 位数），与主行一起省略。
                overflow = TextOverflow.Ellipsis
            )
        }
        // r290 同一取舍：选中圈只在多选模式出现。
        if (isSelectionMode) {
            Box(
                Modifier
                    .size(22.dp)
                    .background(
                        if (isSelected) LqColor.AccentBlue else Color.Black.copy(alpha = 0.28f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = context.getString(com.tabula.v3.R.string.recycle_selected),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * 回收站图片项 - 全新设计
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecycleBinItem(
    image: ImageFile,
    imageLoader: coil.ImageLoader,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    // r823：同上（实参同为 textBadges）。
    badges: ImmutableList<String>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    // r823：按 `ComposeParameterOrder` 真修 —— 带默认值的 isLive 原来排在两个无默认值回调之前
    //（既有违规，被 baseline 压着；本轮改类型后行号失位暴露）。调用点全命名参数，挪末尾零影响。
    /** r277 方案 B：实况照片 → 右下角同心圆小徽标（Live 不再进文字方签）。 */
    isLive: Boolean = false
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    val aspectRatio = if (image.height > 0) {
        image.width.toFloat() / image.height
    } else {
        1f
    }.coerceIn(0.5f, 2f)

    // 动画状态
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        label = "scale"
    )
    
    val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) 16.dp else 12.dp,
        label = "corner"
    )

    Box(
        modifier = Modifier,
        contentAlignment = Alignment.Center
    ) {
        // 图片主体
        Box(
            modifier = Modifier
                .scale(scale)
                .shadow(
                    elevation = if (isSelected) 4.dp else 0.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    spotColor = Color.Black.copy(alpha = 0.2f)
                )
                .clip(RoundedCornerShape(cornerRadius))
                .background(LqColor.fillStrong(isDarkTheme))
                .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            if (image.isVideo) {
                // Coil 不解码视频 URI：普通 AsyncImage 对视频会加载失败渲染成透明空格子，
                // 回收站里看起来就是"内容不全"。视频用 MediaMetadataRetriever 取首帧。
                RecycleBinVideoThumb(image = image, aspectRatio = aspectRatio)
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Filled.PlayArrow,
                    contentDescription = context.getString(com.tabula.v3.R.string.common_video),
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(image.uri)
                        .crossfade(100)
                        .build(),
                    contentDescription = image.displayName,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                )
            }
            
            // r396：LIVE 小圆点回到右下角，与左上角 24dp 选择勾选圈分处对角
            // ⇒ 不再需要「多选时隐藏」，选择模式下照常显示（与牌堆 / 相册宫格同口径）。
            if (isLive) {
                com.tabula.v3.ui.components.LivePhotoMiniBadge(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                )
            }

            // HDR 文字签仍在左上角，多选时继续让位给圆勾；撤销 r388 为 LIVE 留的 26dp 空隙。
            if (!isSelectionMode) {
                MediaBadgeRow(
                    badges = badges.toImmutableList(),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 6.dp, end = 6.dp)
                )
            }

            // 选中时的覆盖蒙版（与图库相册页同为 0.3）
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.3f))
                )
            }
        }

        // 选中指示器：统一到图库相册页 / NAS 清单宫格那套
        // （左上角 24dp 圆形，未选中白空圆 → 选中蓝圆白勾），不再是右下角圆点变方框。
        if (isSelectionMode) {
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
                        contentDescription = context.getString(com.tabula.v3.R.string.recycle_selected),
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

/**
 * 查看器底部的回收站动作：还原 / 彻底删除。
 * 查看器本身用全 App 统一的 SwipeableViewerOverlay，这里只是它的 actions 槽内容。
 */
@Composable
private fun RecycleViewerActions(
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.15f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    HapticFeedback.lightTap(context)
                    onRestore()
                }
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = context.getString(com.tabula.v3.R.string.common_restore),
                tint = TabulaColors.SuccessGreen,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = context.getString(com.tabula.v3.R.string.common_restore),
                color = Color.White,
                fontSize = LqFont.Caption
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.15f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    HapticFeedback.lightTap(context)
                    onDelete()
                }
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteForever,
                contentDescription = context.getString(com.tabula.v3.R.string.recycle_delete_forever),
                tint = TabulaColors.DangerRed,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = context.getString(com.tabula.v3.R.string.common_delete),
                color = Color.White,
                fontSize = LqFont.Caption
            )
        }
    }
}

/**
 * 多选模式顶部栏：只留取消与计数。批量动作在底部栏（与相册页/四清单同一形态）。
 */
@Composable
private fun SelectionModeTopBar(
    selectedCount: Int,
    selectAllLabel: String,
    onToggleSelectAll: () -> Unit,
    textColor: Color,
    onCancel: () -> Unit
) {
    // r842（用户实操痛点）：r750 当时定的是「本页无全选」—— 回收站里要清 10 项只能一条条点。
    // 共享顶栏 `LqSelectionTopBar` 本来就支持全选，这里接上即可（不是新造控件）。
    com.tabula.v3.ui.components.LqSelectionTopBar(
        selectedCount = selectedCount,
        onCancel = onCancel,
        textColor = textColor,
        selectAllLabel = selectAllLabel,
        onToggleSelectAll = onToggleSelectAll,
        titleFontSize = LqFont.Callout,
        closeIcon = Icons.Outlined.Close,
        closeIconOffset = 0.dp,
        centerCount = true
    )
}

/**
 * 回收站顶部栏
 */
@Composable
private fun RecycleAlbumHeader(album: String, count: Int, color: Color) {
    // r278（方案一）：与相册详情组头同一层级——大标题左、张数右。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = album,
            fontSize = LqFont.Title,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = "$count",
            fontSize = LqFont.Caption,
            color = color
        )
    }
}

@Composable
private fun RecycleBinTopBar(
    itemCount: Int,
    textColor: Color,
    secondaryTextColor: Color,
    /** r295b：与手机图集页 / NAS 四清单同一枚单图标切换构件。 */
    viewMode: MediaViewMode,
    onViewModeChange: (MediaViewMode) -> Unit,
    sortDescending: Boolean,
    onToggleSort: () -> Unit,
    groupByAlbum: Boolean,
    onToggleGroup: () -> Unit,
    /** r255：超 30 天自动清理的当前状态与切换（开关从内容区那行挪到这里）。 */
    autoExpire: Boolean,
    onToggleAutoExpire: () -> Unit,
    onBack: () -> Unit,
    /** r537（①回收站占用提醒）：选中项之外的总占用（软删文件仍在盘上占空间）。r540 挪位：compose-lint ComposeParameterOrder 要求带默认值参数排在回调后。 */
    totalSizeBytes: Long = 0L,
    onClearAll: () -> Unit
) {
    // r879：顶栏也要取资源字符串（清空/更多/自动清理状态）。
    val context = androidx.compose.ui.platform.LocalContext.current
    // r601：统一顶栏口径（56dp 下限高 / 左右 12dp / 标题 20sp 粗体 / 副标题 Caption）。
    val subtitleText = if (itemCount > 0) {
        // r537（①回收站占用提醒）：软删文件仍在盘上占空间——把占用亮出来，
        // 用户判断「要不要清空」时不必猜。GB/MB 用 Locale.US 固定小数点。
        val sizeText = if (totalSizeBytes >= 1_000_000_000L)
            "%.1f GB".format(java.util.Locale.US, totalSizeBytes / 1e9)
        else "%.0f MB".format(java.util.Locale.US, totalSizeBytes / 1e6)
        context.getString(com.tabula.v3.R.string.recycle_pending, itemCount, sizeText)
    } else {
        null
    }

    // r884（真机 P1-2，320dp × font_scale 2.0）：原来三枚控件直接塞进 LqTopBar 的 trailing。
    // LqTopBar 的 START 分支里文本列是 `Column(align(CenterStart).padding(start = 44.dp))`，**没有 weight**——
    // 它和 trailing 是同一个 Box 的两个子节点，互相不知道对方占了多少：文本列按「整屏可用宽」量测，
    // 副标题「N 项待处理 · 约 M MB」一路铺到 236dp，就压住了右侧三件套
    // （实测：副标题右缘 988px，宫格切换左缘 456px，⋮ 642px，清空 810px）。
    // 仓库护栏 `LqTopBarConsistencyTest` 明令本页不许手写顶栏（连 ArrowBack 都不许出现），
    // 所以这里不复制顶栏，而是**把文字区装进一个已知宽度的格子**：外层 Row 先按内容宽摆好右侧控件，
    // 左侧用 weight(1f) 拿到真实剩余宽再交给 LqTopBar —— 它内部 Column 量到的 maxWidth 就是这块
    // 剩余宽，放不下就是省略号，永远不会盖到控件上。
    // 宽度账（屏宽 − 24dp 顶栏内边距 − 44dp 返回 − 三件套）：320dp×1.0 时「清空」只要 60dp，
    // 文字列还剩 98dp（标题 60dp 放得下），所以只有「窄屏 + 大字号」这一组才把它收进 ⋮：
    // 320dp×2.0 时「清空」要 88dp，文字列只剩 70dp —— 标题会被压成「回…」，挪进菜单后是 158dp。
    val clearInMenu = com.tabula.v3.ui.components.LqResponsive.isCompact() &&
        com.tabula.v3.ui.theme.FontScalePolicy.isCompact(
            androidx.compose.ui.platform.LocalDensity.current.fontScale
        )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 右端 12dp 与 LqTopBar 自己的 horizontal padding 同一条基线（原来三件套就压在这条线上）。
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 文字区（返回 + 标题 + 副标题）仍走共享顶栏，只是不再由它托管右侧控件。
        Box(modifier = Modifier.weight(1f)) {
            LqTopBar(
                title = context.getString(com.tabula.v3.R.string.recycle_title),
                textColor = textColor,
                onBack = onBack,
                subtitle = subtitleText,
                secondaryTextColor = secondaryTextColor,
                titleAlignment = LqTopBarTitleAlignment.START
            )
        }

        // r295b：宫格/列表切换，复用全 App 唯一的 ViewModeToggle 单图标构件（34dp，不占地方）。
        ViewModeToggle(viewMode, textColor) { onViewModeChange(it) }

        // r591（用户报障「回收站顶部太挤，清空按钮都看不到了」）：
        // 根因是 r537 把副标题扩成「N 项待处理 · 约 M MB」后，右侧 5 个控件
        // （宫格切换 + 自动清理 + 排序 + 分组 + 清空）总宽超出屏幕约 43dp，
        // Row 不换行，最右的「清空」被裁到屏外。
        // 处置（用户拍板）：清空是这一页唯一高频动作，必须常驻；自动清理/排序/分组
        // 都是低频设置，收进这枚「⋮」。宫格切换仍在外面（切视图比进菜单更常用）。
        var menuOpen by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = context.getString(com.tabula.v3.R.string.recycle_more),
                    tint = secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            // r759（用户报障「回收站「⋮」菜单样式没和手机图集统一」）：改用全 App 唯一的
            // LqDropdownMenu —— 16dp 圆角 + 主题卡片底色，与相册浏览页那枚同观感。
            com.tabula.v3.ui.components.LqDropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            if (autoExpire) context.getString(com.tabula.v3.R.string.recycle_auto_on) else context.getString(com.tabula.v3.R.string.recycle_auto_off),
                            color = textColor,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = if (autoExpire) LqColor.AccentBlue else secondaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onToggleAutoExpire()
                    }
                )
                if (itemCount > 1) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (sortDescending) context.getString(com.tabula.v3.R.string.recycle_sort_newest) else context.getString(com.tabula.v3.R.string.recycle_sort_oldest),
                                color = textColor,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.SwapVert,
                                contentDescription = null,
                                tint = secondaryTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleSort()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (groupByAlbum) context.getString(com.tabula.v3.R.string.recycle_group_album) else context.getString(com.tabula.v3.R.string.recycle_group_none),
                                color = textColor,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = if (groupByAlbum) LqColor.AccentBlue else secondaryTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleGroup()
                        }
                    )
                }
                // r884（窄屏 + 大字号收纳，配合顶栏注释里的宽度账）：320dp×2.0 时文字区实得约 158dp
                // （320 − 左右内边距 24 − 返回 44 − 宫格切换 34 − ⋮ 48 − LqTopBar 自带右边距 12），
                // 再塞 88dp 的「清空」就只剩 70dp（标题 3 字要 120dp，会被压成「回…」）。
                // 这里把「清空」收进本菜单：仍是一次点按可达、危险红语义不变，
                // 批量路径（全选 + 彻底删除）也仍然在；常规字号/宽屏（≥400dp 或 字号默认）保持常驻按钮原样。
                if (clearInMenu && itemCount > 0) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = context.getString(com.tabula.v3.R.string.recycle_empty_action),
                                color = TabulaColors.DangerRed,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = TabulaColors.DangerRed,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onClearAll()
                        }
                    )
                }
            }
        }

        if (!clearInMenu && itemCount > 0) {
            // r401（液态玻璃续收，r400 队列①）：玻璃主题下「清空」从红色半透明实心块
            // 换成 GlassControls 同套的「白玻璃 + 细边」，危险语义由红字承载
            // （与确认框内 isDestructive 红字同一语言）；非玻璃主题维持旧红色淡底零改动。
            val isGlass = LocalLiquidGlassEnabled.current
            Button(
                onClick = onClearAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isGlass) lqGlassChipColor(TabulaColors.DangerRed)
                                     else TabulaColors.DangerRed.copy(alpha = 0.1f),
                    contentColor = TabulaColors.DangerRed
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(20.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                modifier = if (isGlass) {
                    Modifier.lqGlassChip(RoundedCornerShape(20.dp))
                } else {
                    Modifier
                }
            ) {
                Text(
                    text = context.getString(com.tabula.v3.R.string.recycle_empty_action),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}


/**
 * 空回收站状态
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun EmptyRecycleBin(
    textColor: Color,
    secondaryTextColor: Color
) {
    // r879：空态文案进资源后需要 context。
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            com.tabula.v3.ui.components.EmptyStateView(
                icon = Icons.Outlined.Delete,
                title = context.getString(com.tabula.v3.R.string.recycle_empty_title),
                description = context.getString(com.tabula.v3.R.string.recycle_empty_sub)
            )
        }
    }
}

/** 回收站视频首帧。本地 URI 用 MediaMetadataRetriever（Coil 不解码视频 URI）。失败退回占位。 */
@Composable
private fun RecycleBinVideoThumb(image: ImageFile, aspectRatio: Float) {
    val context = LocalContext.current
    var frame by remember(image.key) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(image.key) {
        // r753：收编到共享 VideoPoster —— 带字节计量缓存 + 4K 帧降采样（33MB/帧的堆风险）
        frame = com.tabula.v3.ui.util.VideoPoster.load(context, image.uri)
    }
    val decoded = frame
    if (decoded != null) {
        Image(
            bitmap = decoded.asImageBitmap(),
            contentDescription = image.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
        )
    }
}
