package com.tabula.v3.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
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

/**
 * 回收站屏幕 - 增强版 (重设计选中样式与弹窗)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun RecycleBinScreen(
    deletedImages: List<ImageFile>,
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
    val sheetState = rememberModalBottomSheetState()
    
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
    LaunchedEffect(deletedImages.size, autoExpire) {
        if (!autoExpire || purgeDone || deletedImages.isEmpty()) return@LaunchedEffect
        val expired = com.tabula.v3.data.repository.RecycleExpirePolicy.expired(
            deletedImages, System.currentTimeMillis()
        )
        if (expired.isNotEmpty()) {
            purgeDone = true
            onAutoExpire(expired)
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
    val share = com.tabula.v3.ui.components.rememberShareLauncher()
    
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
                    textColor = textColor,
                    onCancel = {
                        isSelectionMode = false
                        selectedImages = emptySet()
                    }
                )
            } else {
                RecycleBinTopBar(
                    itemCount = deletedImages.size,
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
                            if (next) "超 30 天自动清理：已开启（进本页时清理过期项）"
                            else "超 30 天自动清理：已关闭（过期项不再自动清理）",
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
                    columns = StaggeredGridCells.Fixed(3),
                    state = staggeredGridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .gridDragHandlerString(
                        dragSelectState,
                        isSelectionMode = isSelectionMode,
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
                            isSelectionMode = isSelectionMode,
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
                    images = sortedImages,
                    initialIndex = index.coerceIn(0, (sortedImages.size - 1).coerceAtLeast(0)),
                    sourceRect = viewerRect
                ),
                onDismiss = { viewerIndex = null },
                showHdr = showHdrBadges,
                showMotionPhoto = showMotionBadges,
                playMotionSound = playMotionSound,
                motionSoundVolume = motionSoundVolume,
                onShare = { image -> share(listOf(com.tabula.v3.ui.components.ShareIntents.targetOf(image))) },
                actions = { image ->
                    RecycleViewerActions(
                        onRestore = {
                            onRestore(image)
                            if (sortedImages.size <= 1) viewerIndex = null
                        },
                        onDelete = { imageToDelete = image }
                    )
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
                    label = "还原",
                    tint = TabulaColors.SuccessGreen,
                    onClick = { restoreSelected() }
                )
                BatchActionItem(
                    icon = Icons.Outlined.DeleteForever,
                    label = "彻底删除",
                    tint = TabulaColors.DangerRed,
                    onClick = { deleteSelected() }
                )
            }
        }
    }

    // ========== 弹窗区域 ==========
    
    // 1. 清空回收站确认
    if (showClearDialog) {
        // 按下"清空"前先说清这堆东西来自哪些相册（回收站是混装抽屉，不分相册就看不出丢了什么）。
        // 明细最多三行，超出的折叠成"另有 N 个相册"，项数守恒由 RecycleClearSummaryTest 守着。
        // r301：文案与另两个入口同源（`TrashConfirmCopy`）——去向 + 分相册明细 + 释放空间提示。
        val body = remember(deletedImages) { TrashConfirmCopy.clearBody(deletedImages) }
        TabulaDialog(
            title = "清空回收站",
            // 文案必须跟真实去向一致：现在这些照片是**移入系统相册的「最近删除」**（30 天内可捞回），
            // 不是"无法撤销"。旧文案写"彻底删除、无法撤销"，会让人以为点下去就没了。
            text = body,
            confirmText = "清空",
            cancelText = "取消",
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
        TabulaDialog(
            title = "移入系统最近删除",
            text = TrashConfirmCopy.singleBody(),
            confirmText = "删除",
            cancelText = "取消",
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
        TabulaDialog(
            title = TrashConfirmCopy.batchTitle(targets.size),
            text = TrashConfirmCopy.batchBody(targets.size),
            confirmText = "删除",
            cancelText = "取消",
            isDestructive = true,
            onConfirm = {
                onPermanentDeleteBatch(targets)
                pendingBatchDelete = null
            },
            onDismiss = { pendingBatchDelete = null }
        )
    }
}

// ========== 组件定义 ==========

/**
 * 优雅的自定义对话框
 * 自动适配液态玻璃主题
 */
@Composable
fun TabulaDialog(
    title: String,
    text: String,
    confirmText: String,
    cancelText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        val isDarkTheme = LocalIsDarkTheme.current
        val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
        val backgroundColor = LqColor.card(isDarkTheme)
        // 液态玻璃模式下使用更不透明的背景
        // r390：玻璃下不再把 alpha 顶回 0.98（那等于一块不透明白板），走统一弹层色
        val effectiveBgColor = if (isLiquidGlassEnabled) {
            com.tabula.v3.ui.components.lqSheetColor(isDarkTheme)
        } else {
            backgroundColor
        }
        val textColor = LqColor.primaryText(isDarkTheme)
        
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = effectiveBgColor,
            tonalElevation = 6.dp,
            modifier = Modifier
                .width(320.dp)
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Title
                    ),
                    textAlign = TextAlign.Center,
                    color = textColor
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = LqFont.Body,
                        lineHeight = 22.sp
                    ),
                    textAlign = TextAlign.Center,
                    color = textColor.copy(alpha = 0.8f)
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (cancelText.isNotEmpty()) Arrangement.SpaceBetween else Arrangement.Center
                ) {
                    // 取消按钮（仅当 cancelText 不为空时显示）
                    if (cancelText.isNotEmpty()) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LqColor.fillOnCard(isDarkTheme),
                                contentColor = LqColor.primaryText(isDarkTheme)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                        ) {
                            Text(
                                text = cancelText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    
                    // 确认按钮
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDestructive) TabulaColors.DangerRed else TabulaColors.EyeGold,
                            contentColor = if (isDestructive) Color.White else TabulaColors.CatBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .then(if (cancelText.isNotEmpty()) Modifier.weight(1f) else Modifier.fillMaxWidth())
                            .height(48.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                    ) {
                        Text(
                            text = confirmText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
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
            .clip(RoundedCornerShape(12.dp))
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
                    contentDescription = "视频",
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
                maxLines = 1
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
                maxLines = 1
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
                        contentDescription = "已选中",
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
    badges: List<String>,
    /** r277 方案 B：实况照片 → 右下角同心圆小徽标（Live 不再进文字方签）。 */
    isLive: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit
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
                    contentDescription = "视频",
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
                    badges = badges,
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
                contentDescription = "恢复",
                tint = TabulaColors.SuccessGreen,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "恢复",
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
                contentDescription = "彻底删除",
                tint = TabulaColors.DangerRed,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "删除",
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
    textColor: Color,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onCancel) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "取消",
                tint = textColor
            )
        }

        Text(
            text = "已选 $selectedCount 项",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )

        // 与左侧图标等宽的占位，让计数真正居中
        Spacer(Modifier.width(48.dp))
    }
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
    onClearAll: () -> Unit
) {
    // 与设置 / 整理范围 / 相册页同一套顶栏几何：56dp 行高、8dp 横向内边距、20sp 左对齐标题。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 把返回按钮和标题放在一起，使其对齐
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor
                )
            }
            // r306（用户报障「顶部小字的左右页边距不统一」）：这里原本多一个 8dp Spacer，
            // 让「回收站 / 6 项待处理」落在 8+48+8 = 64dp，而 NAS 清单页 / 相册页是 8+48 = 56dp。
            // 删掉后三页标题与小字回到同一条竖线（实测 61.1dp → 53.5dp，差的就是这 8dp）。
            Column {
                Text(
                    text = "回收站",
                    color = textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold
                )
                if (itemCount > 0) {
                    Text(
                        text = "$itemCount 项待处理",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryTextColor
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            // r295b：宫格/列表切换，复用全 App 唯一的 ViewModeToggle 单图标构件（34dp，不占地方）。
            ViewModeToggle(viewMode, textColor) { onViewModeChange(it) }

            // r255：自动清理开关。形态与旁边排序/分组完全一致（20dp 图标 + 状态色 +
            // contentDescription 写当前状态），只是少了一整行常驻。
            IconButton(onClick = onToggleAutoExpire) {
                Icon(
                    imageVector = Icons.Outlined.Timer,
                    contentDescription = if (autoExpire) "超 30 天自动清理：已开启" else "超 30 天自动清理：已关闭",
                    // r256：开=accent 蓝，不用 MaterialTheme.colorScheme.primary。
                    // 真机浅色实测 primary 是近黑 rgb(55,55,56)，与"已关闭"的灰 rgb(104,104,104)
                    // 几乎分不开 —— 这枚图标唯一的开关信号就是颜色，颜色分不开等于没状态。
                    // 蓝是 App 里"生效态"一直在用的颜色（FilterChipMenu 激活、整理范围分段选中）。
                    tint = if (autoExpire) LqColor.AccentBlue else secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            // 排序按钮
            if (itemCount > 1) {
                IconButton(onClick = onToggleSort) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.SwapVert,
                            contentDescription = if (sortDescending) "当前：最新在前" else "当前：最早在前",
                            tint = secondaryTextColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            
            // 分组按钮：与排序按钮同一位置同一形态，只是换一种看法，不是新交互。
            if (itemCount > 1) {
                IconButton(onClick = onToggleGroup) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = if (groupByAlbum) "当前：按相册分组" else "当前：不分组",
                        tint = if (groupByAlbum) LqColor.AccentBlue else secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (itemCount > 0) {
                Button(
                    onClick = onClearAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TabulaColors.DangerRed.copy(alpha = 0.1f),
                        contentColor = TabulaColors.DangerRed
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Text(
                        text = "清空",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}


/**
 * 空回收站状态
 */
@Composable
private fun EmptyRecycleBin(
    textColor: Color,
    secondaryTextColor: Color
) {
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
                title = "回收站空空如也",
                description = "暂无被删除的照片"
            )
        }
    }
}

@Composable
private fun rememberImageBadges(
    image: ImageFile,
    showHdr: Boolean,
    showMotion: Boolean
): com.tabula.v3.ui.components.MediaBadgeInfo {
    val features = rememberImageFeatures(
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

/** 回收站视频首帧。本地 URI 用 MediaMetadataRetriever（Coil 不解码视频 URI）。失败退回占位。 */
@Composable
private fun RecycleBinVideoThumb(image: ImageFile, aspectRatio: Float) {
    val context = LocalContext.current
    var frame by remember(image.key) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(image.key) {
        frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, image.uri)
                    retriever.frameAtTime
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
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
