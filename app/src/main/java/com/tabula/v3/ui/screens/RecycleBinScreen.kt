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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.SwapVert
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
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
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    playMotionSound: Boolean = true,
    motionSoundVolume: Int = 100
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageLoader = CoilSetup.getImageLoader(context)

    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val cardColor = if (isDarkTheme) TabulaColors.CatBlackLight else Color.White
    val textColor = if (isDarkTheme) Color.White else TabulaColors.CatBlack
    val secondaryTextColor = if (isDarkTheme) Color(0xFFB0B0B0) else Color(0xFF666666)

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
    
    // 帮助提示对话框
    var showHelpDialog by remember { mutableStateOf(false) }

    // 系统最近删除自检的结果与进行中状态
    var trashCheck by remember { mutableStateOf<com.liangqing.photos.trash.SystemTrashCheck.Report?>(null) }
    var trashCheckRunning by remember { mutableStateOf(false) }
    var trashCheckExpanded by remember { mutableStateOf(false) }
    
    // 排序状态：true = 最新在前（倒序），false = 最早在前（正序）
    var sortDescending by remember { mutableStateOf(true) }

    // 按来源相册分组。回收站是"混装抽屉"，从不同相册删的东西堆在一起；
    // 想找回同一相册的几张时，分组比排序更省眼力。
    var groupByAlbum by remember { mutableStateOf(false) }

    // 网格滚动状态（以排序/分组方式为 key，切换时重建 state，直接从顶部开始）
    val staggeredGridState = remember(sortDescending, groupByAlbum) { LazyStaggeredGridState() }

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
    
    // 滑动多选状态
    val dragSelectState = remember(sortedImages) {
        StringDragSelectState(
            items = { sortedImages },
            itemKey = { it.key },
            selectedIds = { selectedImages },
            onSelectionChange = { newSelection ->
                selectedImages = newSelection
                // 如果取消选中所有项，退出多选模式
                if (newSelection.isEmpty() && isSelectionMode) {
                    isSelectionMode = false
                }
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
            onPermanentDeleteBatch(imagesToDelete)
        }
        isSelectionMode = false
        selectedImages = emptySet()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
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
                    sortDescending = sortDescending,
                    onToggleSort = { sortDescending = !sortDescending },
                    groupByAlbum = groupByAlbum,
                    onToggleGroup = { groupByAlbum = !groupByAlbum },
                    onBack = onNavigateBack,
                    onHelp = { showHelpDialog = true },
                    onClearAll = {
                        if (deletedImages.isNotEmpty()) {
                            showClearDialog = true
                        }
                    }
                )
            }

            // 系统最近删除自检：报障时"App 里没了、系统相册最近删除里也没有"有两种相反的解释
            // （其实进了系统回收站只是厂商相册不列 vs trash 根本没生效），必须能当场查、当场看。
            val trashReport = trashCheck
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            trashCheckRunning -> "正在查询系统回收站…"
                            else -> trashCheck?.headline()
                                ?: "「彻底删除 → 经系统最近删除」到底成没成，点右边查一下"
                        },
                        color = secondaryTextColor,
                        fontSize = LqFont.Caption,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    // 计数对不上时（厂商相册少列几项），要看的是具体是哪几项，所以清单可展开。
                    if (trashReport != null && trashReport.verdict ==
                        com.liangqing.photos.trash.SystemTrashCheck.Verdict.FOUND
                    ) {
                        Text(
                            text = if (trashCheckExpanded) "收起" else "展开清单",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = LqFont.Caption,
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { trashCheckExpanded = !trashCheckExpanded }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = if (trashCheck == null) "自检" else "重新检测",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !trashCheckRunning) {
                                trashCheckRunning = true
                                scope.launch {
                                    trashCheck = com.liangqing.photos.trash.SystemTrashCheck.run(
                                        context.contentResolver
                                    )
                                    trashCheckRunning = false
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                if (trashCheckExpanded && trashReport != null) {
                    Text(
                        text = trashReport.summary(),
                        color = secondaryTextColor,
                        fontSize = LqFont.Caption,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                    )
                }
            }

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
                
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(3),
                    state = staggeredGridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .gridDragHandlerString(dragSelectState, isSelectionMode = isSelectionMode),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 16.dp + navBarHeight  // 底部留出导航栏空间
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), // 增加间距
                    verticalItemSpacing = 12.dp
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
                            RecycleBinItem(
                                image = image,
                                imageLoader = imageLoader,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                badges = rememberImageBadges(image, showHdrBadges, showMotionBadges),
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
                com.tabula.v3.ui.components.BatchActionItem(
                    icon = Icons.Outlined.Restore,
                    label = "还原",
                    tint = TabulaColors.SuccessGreen,
                    onClick = { restoreSelected() }
                )
                com.tabula.v3.ui.components.BatchActionItem(
                    icon = Icons.Outlined.DeleteForever,
                    label = "彻底删除",
                    tint = TabulaColors.DangerRed,
                    onClick = { deleteSelected() }
                )
            }
        }
    }

    // ========== 弹窗区域 ==========
    
    // 0. 帮助提示对话框
    if (showHelpDialog) {
        TabulaDialog(
            title = "关于删除",
            text = "从回收站删除的照片会被直接删除，不会经过系统相册的「最近删除」。\n\n" +
                   "如果您开启了云同步（如 OPPO 云服务），系统相册中可能会显示灰色占位图，" +
                   "这是因为本地文件已删除，但云端仍保留元数据。这属于正常现象，照片已被正确删除。",
            confirmText = "知道了",
            cancelText = "",
            isDestructive = false,
            onConfirm = { showHelpDialog = false },
            onDismiss = { showHelpDialog = false }
        )
    }

    // 1. 清空回收站确认
    if (showClearDialog) {
        // 按下"清空"前先说清这堆东西来自哪些相册（回收站是混装抽屉，不分相册就看不出丢了什么）。
        // 明细最多三行，超出的折叠成"另有 N 个相册"，项数守恒由 RecycleClearSummaryTest 守着。
        val breakdown = remember(deletedImages) { RecycleClearSummary.lines(deletedImages) }
        TabulaDialog(
            title = "清空回收站",
            // 文案必须跟真实去向一致：现在这些照片是**移入系统相册的「最近删除」**（30 天内可捞回），
            // 不是"无法撤销"。旧文案写"彻底删除、无法撤销"，会让人以为点下去就没了。
            text = buildString {
                append("把回收站里这 ${deletedImages.size} 项移入系统相册的「最近删除」？")
                if (breakdown.isNotEmpty()) {
                    append("\n\n")
                    append(breakdown.joinToString("\n"))
                }
                append("\n\n之后 30 天内还能在系统相册里恢复。")
            },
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
            text = "要允许两清把这张照片移入系统相册的「最近删除」吗？30 天内还能捞回。",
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
        val backgroundColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
        // 液态玻璃模式下使用更不透明的背景
        val effectiveBgColor = if (isLiquidGlassEnabled) {
            backgroundColor.copy(alpha = 0.98f)
        } else {
            backgroundColor
        }
        val textColor = if (isDarkTheme) Color.White else Color.Black
        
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
                                containerColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                contentColor = if (isDarkTheme) Color.White else Color.Black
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
                .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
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
            
            // 多选时让位给左上角圆勾（与图库相册页 / NAS 清单宫格同一取舍）。
            if (!isSelectionMode) {
                MediaBadgeRow(
                    badges = badges,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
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
                        color = if (isSelected) Color(0xFF007AFF) else Color.White.copy(alpha = 0.9f),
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
    Text(
        text = "$album · $count",
        fontSize = LqFont.Body,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun RecycleBinTopBar(
    itemCount: Int,
    textColor: Color,
    secondaryTextColor: Color,
    sortDescending: Boolean,
    onToggleSort: () -> Unit,
    groupByAlbum: Boolean,
    onToggleGroup: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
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
            Spacer(modifier = Modifier.width(8.dp))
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
                        tint = if (groupByAlbum) MaterialTheme.colorScheme.primary else secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 帮助按钮
            IconButton(onClick = onHelp) {
                Icon(
                    imageVector = Icons.Outlined.HelpOutline,
                    contentDescription = "帮助",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(22.dp)
                )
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
): List<String> {
    val features = rememberImageFeatures(
        image = image,
        enableHdr = showHdr,
        enableMotion = showMotion
    )

    val badges = mutableListOf<String>()
    if (showHdr && features?.isHdr == true) {
        badges.add("HDR")
    }
    if (showMotion && features?.isMotionPhoto == true) {
        badges.add("Live")
    }

    return badges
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
