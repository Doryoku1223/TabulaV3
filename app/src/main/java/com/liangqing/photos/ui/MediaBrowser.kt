package com.liangqing.photos.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.DragSelectPathState
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import com.tabula.v3.ui.components.rememberReduceMotion
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius

private val EDGE_SCROLL_ZONE = 64.dp
private val EDGE_SCROLL_MAX = 18.dp

/**
 * 隔离区、NAS 独有、手机独有共用的浏览视图。
 *
 * 这几处原来是各自一套、都很简陋的列表；这里抽成一份，保证"网格 / 列表 + 多选 + 拖选"
 * 处处一致 —— 用户不该为了同一件事学两种操作。
 */
enum class MediaViewMode { GRID, LIST }

/** 一条待浏览的媒体。缩略图由调用方注入（隔离区走 NAS，手机独有走本地 URI）。 */
data class BrowserItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isVideo: Boolean,
    /** 右上角文字方签（"录屏"）。空 = 不画。见 [CollectionEntry.badgeLabels]。 */
    val badges: List<String> = emptyList(),
    /**
     * r542：实况照片 → 右下角同心圆小徽标（与手机图集宫格同款、同位置）。
     * 以前 NAS 四清单把「Live」画成右上角文字方签，与手机侧两套语言；统一后不再出文字。
     */
    val isLive: Boolean = false,
    /** r189：时间分组标题项。为真时整行渲染标题文字，不渲染瓦片、不可点选。 */
    val isHeader: Boolean = false,
    /**
     * r643（用户报障「列表里第二行的文件路径显示不全」）：列表行副标题最多显示几行。
     * 默认 1 行（手机侧副标题是日期/大小，够了）；NAS 重复清单的副标题是**文件全路径**，
     * 取舍就看这一行，那边传 `Int.MAX_VALUE` 让它整段折行，不再截断。
     */
    val subtitleMaxLines: Int = 1,
    /**
     * r764：宫格 HDR 角标探针（只有手机侧清单有）。null = 不判 HDR。
     * 见 [CollectionEntry.hdrProbe] —— 只放 id + URI 字符串，理由在那边。
     */
    val hdrProbe: HdrProbe? = null
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
// r549：`thumbnail` 出现在「宫格 / 列表」两条互斥分支里，同一时刻只组合一个 —— 不是重复发射。
@Suppress("ContentSlotReused")
fun MediaBrowser(
    items: List<BrowserItem>,
    mode: MediaViewMode,
    selected: Set<String>,
    /**
     * 单击/长按的勾选。**必须是切换**：选择模式下单击已勾选的项要能取消。
     * 长按不走这里，见 [onSelect]。
     */
    onToggle: (String) -> Unit,
    /**
     * 单击 = 打开大图；长按 = 勾选（与系统相册一致）。
     * 回调带上被点格子的根坐标矩形 —— 查看器用它做从卡片展开的 Genie 入场动画
     * （相册页/牌堆都有，四清单页此前没有，用户反馈"没有动画效果"）。
     */
    onOpen: (String, com.tabula.v3.ui.components.SourceRect) -> Unit = { _, _ -> },
    /**
     * 选择模式。为真时**单击即勾选**，不再需要长按 —— 几百张的清单里
     * "每一项都要长按"是无法接受的节奏。长按任意一张进入该模式。
     */
    selectionMode: Boolean = false,
    /**
     * 勾上这一项（**幂等**，不做切换）。长按和拖选都走这里：
     * 长按时格子的 `onLongClick` 与父层拖选会同时触发同一个起点，只有幂等才不会互相抵消。
     */
    onSelect: (String) -> Unit = {},
    /**
     * r293：取消这一项。拖选「原路回退」时用来撤销本轮新增的项；
     * 拖动前就已选中的项不会走到这里（见 [DragSelectPathState]）。
     * 单项点击的取消走 [onToggle]，不经过这里。
     */
    onDeselect: (String) -> Unit,
    /** 宫格列数。调用方持有它，才能让"捏合放大"跨筛选、跨重扫保持住。 */
    columns: Int = 3,
    /**
     * r294：滚动状态由调用方注入，浏览页才能读「第一个可见项」做顶部逐日信息、
     * 点顶部回最新、以及月度时间轴的比例拖动。默认值保持其它潜在调用点不变。
     */
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState =
        androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
    listState: androidx.compose.foundation.lazy.LazyListState =
        androidx.compose.foundation.lazy.rememberLazyListState(),
    /** 双指捏合后应当显示的新列数（已夹在 [GridZoom.MIN_COLUMNS]..[GridZoom.MAX_COLUMNS]）。 */
    onColumnsChange: (Int) -> Unit = {},
    tileColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
    /** 下拉刷新：由调用方给真实的重载（重扫 NAS / 重查 MediaStore），null 表示这页不支持刷新。 */
    onRefresh: (() -> Unit)? = null,
    /** 刷新进行中（指示器转圈）。 */
    refreshing: Boolean = false,
    thumbnail: @Composable (BrowserItem, Modifier) -> Unit
) {
    // r764：宫格 HDR 角标跟全 App 同一个偏好（手机图集/牌堆/回收站都读它）。
    // 不从形参传：这个函数的参数列表有历史 lint baseline 条目，改签名会把 baseline 顶掉。
    val showHdrBadges = com.tabula.v3.data.preferences.rememberAppPreferences().showHdrBadges
    // task: a11y-dock —— 调用方（四清单页）底部挂筛选胶囊；宽屏档胶囊会被抬到「状态栏高 + 8dp」，
    // 网格/列表的底部预留同步 +Δ，否则滚到尽头时最后一行压在胶囊下面。
    // 手机档 Δ 恒 0dp：grid 的 4dp / list 的 8dp 与改造前逐像素一致。
    val dockExtra = com.tabula.v3.ui.components.LqResponsive.bottomDockBottomPadding() - 24.dp
    // r294：gridState / listState 改为调用方注入（见参数），这里不再各自 remember 一份。
    val slackPx = with(LocalDensity.current) { 6.dp.toPx() }
    val columnsState by rememberUpdatedState(columns)
    // 捏合是连续的，列数却是离散的：先累计，跨过一档再落一次，避免"捏一下就跳三档"。
    var pendingZoom by remember { mutableFloatStateOf(1f) }

    // 手势协程里要读最新的回调与清单，但**不能**把它们（尤其 selectionMode）当 pointerInput 的 key：
    // 长按刚把 selectionMode 置真时重启协程，这一次手势就断了 —— 拖选恰好从第一下开始失效。
    // r472 / iOS 27 N7③：减弱动态（系统动画缩放全关）——函数级读一次，items 内共用。
    val reduceMotion = rememberReduceMotion()
    val currentItems by rememberUpdatedState(items)
    val selectState by rememberUpdatedState(onSelect)
    val deselectState by rememberUpdatedState(onDeselect)
    val selectedState by rememberUpdatedState(selected)
    val modeState by rememberUpdatedState(mode)
    val edgeScrollPx = with(LocalDensity.current) { EDGE_SCROLL_ZONE.toPx() }
    val maxScrollPx = with(LocalDensity.current) { EDGE_SCROLL_MAX.toPx() }
    // r293：路径栈取代「每格只勾一次」的 dragVisited —— 支持原路回退撤销与重做。
    val dragPath = remember { DragSelectPathState() }

    /** 拖到边缘时的自动滚动：手指不动、内容在滚，所以位置要单独记下来给滚动循环用。 */
    var autoScrollSpeed by remember { mutableFloatStateOf(0f) }
    var lastDragPos by remember { mutableStateOf<Offset?>(null) }

    /** 命中判定：宫格靠 LazyGrid 自己算好的可见项矩形，列表按下标行高算。 */
    fun hit(pos: Offset): Int? = when (modeState) {
        MediaViewMode.GRID -> DragSelectHitTest.indexAt(
            x = pos.x,
            y = pos.y,
            cells = gridState.layoutInfo.visibleItemsInfo.map { info ->
                CellBounds(
                    index = info.index,
                    left = info.offset.x.toFloat(),
                    top = info.offset.y.toFloat(),
                    right = (info.offset.x + info.size.width).toFloat(),
                    bottom = (info.offset.y + info.size.height).toFloat()
                )
            },
            slackPx = slackPx
        )
        MediaViewMode.LIST -> listState.layoutInfo.visibleItemsInfo
            .firstOrNull { pos.y >= it.offset && pos.y <= it.offset + it.size }
            ?.index
    }

    /** r293：按路径栈算出「加 / 减」，再落到调用方的多选状态里。 */
    fun applyDrag(id: String) {
        val delta = dragPath.apply(id)
        delta.added.forEach { itemId -> selectState(itemId) }
        delta.removed.forEach { itemId -> deselectState(itemId) }
    }

    fun dragStart(index: Int?) {
        // 只在起点取一次外部选区；之后同一帧里的连续 pointer 事件都由状态机维护快照。
        dragPath.begin(selectedState)
        val item = index?.let { currentItems.getOrNull(it) } ?: return
        // r323：分组标题不是可选条目（点击分支也直接忽略它），拖选划过时同样跳过，
        // 否则 "header:…" 会混进选区——顶栏「已选 N 项」虚高、批量动作收到无效 id。
        if (item.isHeader) return
        applyDrag(item.id)
    }

    fun dragMove(index: Int?) {
        val item = index?.let { currentItems.getOrNull(it) } ?: return
        if (item.isHeader) return
        val id = item.id
        if (dragPath.head == id) return // 手指还停在同一格，不重复处理
        applyDrag(id)
    }

    fun endDrag() {
        dragPath.reset()
        lastDragPos = null
        autoScrollSpeed = 0f
    }

    // 边缘自动滚动循环。手指停在边上不动时不会有新的事件，只能靠这个循环持续滚，
    // 每滚一帧再把手指下方那一格补勾一次 —— 否则滚进来的新照片要等手指抖一下才被选中。
    LaunchedEffect(mode) {
        val scrollable = if (mode == MediaViewMode.GRID) gridState else listState
        while (true) {
            val speed = autoScrollSpeed
            if (speed != 0f) {
                scrollable.scrollBy(speed)
                lastDragPos?.let { dragMove(hit(it)) }
            }
            delay(16)
        }
    }


    // 下拉刷新包住整个网格/列表：四份清单页都从这里走，改一处就全覆盖。
    // modifier 必须透传：调用方用 `weight(1f)` 给底部批量动作栏留位置。
    com.tabula.v3.ui.components.PullRefreshGrid(
        refreshing = refreshing,
        onRefresh = { onRefresh?.invoke() },
        modifier = modifier
    ) {
    // r479：调用方 modifier 只透传上面一处（weight 等单节点语义）。
    // 内部网格/列表绝不能再复用它——r458 起调用方 modifier 可能带玻璃 backdrop 的
    // 内容录制层，同实例挂父子两个节点 = 同一 GraphicsLayer 嵌套录制，真机进清单页即
    // IllegalStateException: Recording currently in progress（r479 真机实锤）。
    when (mode) {
        MediaViewMode.GRID -> {
            LazyVerticalGrid(
                columns = GridCells.Fixed(com.tabula.v3.ui.components.LqResponsive.photoGridColumns(columns)),
                // 与图集/系统相册页同一套几何：4dp 外边距、2dp 格间距、4dp 圆角。
                // 这几处原来各写各的（12dp 外边距 + 8dp 间距 + 10dp 圆角），
                // 从「图库」点进来会明显感觉换了一个 App。
                // task: a11y-dock —— 底部 +dockExtra（手机档 0dp ⇒ 仍是 4dp 四边等距）。
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = 4.dp,
                    bottom = 4.dp + dockExtra
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectPinchToZoom { scale ->
                            pendingZoom *= scale
                            if (GridZoom.crossedStep(pendingZoom)) {
                                onColumnsChange(GridZoom.columnsAfter(columnsState, pendingZoom))
                                pendingZoom = 1f
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        val viewportHeight = size.height.toFloat()
                        detectSelectionDrag(
                            onStart = {
                                lastDragPos = it
                                autoScrollSpeed = 0f
                                dragStart(hit(it))
                            },
                            onDrag = {
                                lastDragPos = it
                                dragMove(hit(it))
                                autoScrollSpeed = DragAutoScroll.speedFor(it.y, viewportHeight, edgeScrollPx, maxScrollPx)
                            },
                            onEnd = { endDrag() }
                        )
                    }
            ) {
                items(items, key = { it.id }, span = { item ->
                    // r320（B11）：maxLineSpan 在本版本实测求值无效 ⇒ header 宽 0 完全不可见
                    // （r180「MaxLineSpan 不可解析」同源）。改用调用方注入的列数横跨整行。
                    // 注意 LazyGrid 还会按首可见项 key 锚定滚动：切分组后 header 可能停在
                    // 视口上方，滚一下就出来——「切分组自动回顶」是交互拍板项，未代做。
                    if (item.isHeader) GridItemSpan(columns) else GridItemSpan(1)
                }) { item ->
                    if (item.isHeader) {
                        // r189：时间分组标题（按天/月/年），占满整行、不可点选。
                        // r322/r328：相册页组头同款（r278 方案一），共用 GroupHeaderRow。
                        com.tabula.v3.ui.components.GroupHeaderRow(
                            label = item.title,
                            countText = item.subtitle,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor
                        )
                        return@items
                    }
                    val isSelected = item.id in selected
                    // 选中态三件套与相册页宫格（ImageGridItem）完全一致：
                    // ① 勾选时格子缩小到 0.85（spring 弹性动画）② 选中遮罩 ③ 左上圆形勾选。
                    // r472 / iOS 27 N7③：系统减弱动态（动画缩放全关）⇒ 选中缩放瞬时（无弹性）。
                    val selectionScale by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (isSelected) 0.85f else 1f,
                        animationSpec = if (reduceMotion) {
                            androidx.compose.animation.core.snap()
                        } else {
                            androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                            )
                        },
                        label = "gridSelectionScale"
                    )
                    // 格子的根坐标：点开查看器时回传，入场动画从这张卡片展开。
                    var itemCoords by remember(item.id) { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .scale(selectionScale)
                            .clip(RoundedCornerShape(LqRadius.Thumbnail))
                            .background(tileColor)
                            .onGloballyPositioned { itemCoords = it }
                            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                                onClick = {
                                    if (selectionMode) onToggle(item.id)
                                    else onOpen(item.id, rectOf(itemCoords))
                                },
                                onLongClick = { onSelect(item.id) }
                            )
                    ) {
                        thumbnail(item, Modifier.fillMaxSize())
                        if (item.isVideo) {
                            Text(
                                "▶",
                                color = Color.White,
                                fontSize = LqFont.Title,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        // r764（用户报障：手机独有宫格没有 HDR 标注）：HDR 走与手机图集
                        // **同一个检测、同一份缓存**（`rememberHdrBadge`），只是并发受限。
                        val probe = item.hdrProbe
                        val tileBadges = if (
                            probe != null &&
                            com.tabula.v3.ui.util.rememberHdrBadge(
                                imageId = probe.id,
                                uri = probe.uri,
                                showHdr = showHdrBadges
                            )
                        ) {
                            item.badges + "HDR"
                        } else {
                            item.badges
                        }
                        if (tileBadges.isNotEmpty() && !selectionMode) {
                            // 右上角文字方签：样式与相册页宫格逐项一致（黑底 0.6 / 3dp 圆角 / Micro 粗体白字）。
                            // 选择模式让位给左上圆勾，与相册页同一取舍。
                            // r542：只剩「录屏」走这里——实况已改右下角同心圆（见下）。
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                tileBadges.forEach { badge ->
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                color = Color.Black.copy(alpha = 0.6f),
                                                // r977：3dp 收进 LqRadius.MicroTag（与 PhotoGridItem 角标共两个消费者）。
                                                // 仍不能并进 Thumbnail(4dp)：方签只有 3dp 高约 20dp，并档会改像素。
                                                shape = LqRadius.shape(LqRadius.MicroTag)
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
                        // r542（跨页一致性）：实况徽标与手机图集宫格完全同款——右下角同心圆、
                        // 5dp 内边距、选择模式下照常显示（与 PhotoGridItem 同一取舍）。
                        if (item.isLive) {
                            com.tabula.v3.ui.components.LivePhotoMiniBadge(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(5.dp)
                            )
                        }
                        if (selectionMode) {
                            // 选中遮罩（与相册页同款）
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(if (isSelected) Color.Black.copy(alpha = 0.3f) else Color.Transparent)
                            )
                            // 左上 24dp 圆形勾选（与相册页同款）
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
                                        contentDescription = stringResource(R.string.albums_view_selected),
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MediaViewMode.LIST -> {
            LazyColumn(
                // task: a11y-dock —— 底部 +dockExtra（手机档 0dp ⇒ 上下仍各 8dp）。
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 8.dp + dockExtra
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                state = listState,
                // r479：同上——调用方 modifier 已透传 PullRefreshGrid，此处不能再复用。
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val viewportHeight = size.height.toFloat()
                        detectSelectionDrag(
                            onStart = {
                                lastDragPos = it
                                autoScrollSpeed = 0f
                                dragStart(hit(it))
                            },
                            onDrag = {
                                lastDragPos = it
                                dragMove(hit(it))
                                autoScrollSpeed = DragAutoScroll.speedFor(it.y, viewportHeight, edgeScrollPx, maxScrollPx)
                            },
                            onEnd = { endDrag() }
                        )
                    }
            ) {
                items(items, key = { it.id }) { item ->
                    if (item.isHeader) {
                        // r189：列表模式同样渲染分组标题。r322/r328：共用 GroupHeaderRow
                        // （列表行水平 4dp 与宫格 12dp 不同，r306 口径各自维持）。
                        com.tabula.v3.ui.components.GroupHeaderRow(
                            label = item.title,
                            countText = item.subtitle,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            horizontalPadding = 4.dp
                        )
                        return@items
                    }
                    val isSelected = item.id in selected
                    var itemCoords by remember(item.id) { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LqRadius.Tile))
                            .background(tileColor)
                            .onGloballyPositioned { itemCoords = it }
                            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                                onClick = {
                                    if (selectionMode) onToggle(item.id)
                                    else onOpen(item.id, rectOf(itemCoords))
                                },
                                onLongClick = { onSelect(item.id) }
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        thumbnail(item, Modifier.size(56.dp).clip(RoundedCornerShape(LqRadius.Inset)))
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryTextColor,
                                maxLines = item.subtitleMaxLines,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // r290：选中圈只在多选模式下出现。
                        if (selectionMode) SelectionBadge(isSelected, Modifier)
                    }
                }
            }
        }
    }
    }
}

/**
 * 长按后拖选。
 *
 * 必须在 **Initial 阶段**看事件：格子自己的 `combinedClickable` 会在 Main 阶段把长按吃掉，
 * 父层用常规的 `detectDragGesturesAfterLongPress` 永远等不到，这就是"拖不动"的根因。
 * 走 Initial，事件还没到格子，长按判定就已经完成；之后把移动 consume 掉，网格也不会跟着滚。
 */
private suspend fun PointerInputScope.detectSelectionDrag(
    onStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onEnd: () -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

        // r333（用户报障回滚 r325 的 alreadySelecting 门）：选择模式下必须能**自由滚动**——
        // down 即升级拖选会把所有滑动变成拖选并消费掉，列表再也滚不动。
        // 恢复长按门控：超时前抬起或滑动 = 不是长按，老老实实让网格滚动；
        // 长按停住超时后才升级拖选（r291 原设计「长按拖框」）。
        val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                // 第二根手指落下 = 用户要捏合缩放，不是拖选。
                if (event.changes.size > 1) break
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUpIgnoreConsumed()) break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
            true
        }
        if (interrupted != null) return@awaitEachGesture

        onStart(down.position)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.changedToUpIgnoreConsumed()) break
            // r325：只消费真正超过 slop 的移动——无移动的轻点必须让 up 完整落到
            // 瓦片的 combinedClickable 上（选择模式下单击 = 勾选/取消）。
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                change.consume()
            }
            // 同一格重复事件由 DragSelectPathState 的路径栈去重。
            onDrag(change.position)
        }
        onEnd()
    }
}

/**
 * 双指捏合。**只在两根手指都落下后才认**：单指事件一概不碰，
 * 否则会跟宫格滚动、长按拖选抢手势。缩放值交给调用方累计，这里只报每一次的增量。
 */
internal suspend fun PointerInputScope.detectPinchToZoom(onZoom: (Float) -> Unit) {
    awaitEachGesture {
        var zooming = false
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } >= 2) {
                val scale = event.calculateZoom()
                if (scale != 1f) {
                    zooming = true
                    event.changes.forEach { it.consume() }
                    onZoom(scale)
                }
            } else if (zooming) {
                // 松到只剩一根手指：本次缩放结束，后面的移动不算缩放。
                zooming = false
            }
        } while (event.changes.any { it.pressed })
    }
}

@Composable
internal fun SelectionBadge(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) LqColor.AccentBlue else Color.Black.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.albums_view_selected), tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

/**
 * 宫格 / 列表切换。r295（用户 2026-11-08 22:1x 拍板）：文字 chip → **单图标按钮**。
 * r298（用户 2026-11-09 拍板）：**去掉白底方框** —— 深色下那块白太突兀；图标改用
 * 与同一行其它图标一致的 24dp，颜色跟随 `textColor`（深浅主题都读得清）。
 * 全 App 共用这一份，4 个调用点（手机图集 / NAS 四清单+隔离区 / 回收站 / 系统相册）
 * 覆盖 7 页，改这里一处即全改。
 *
 * - 图标表示**当前模式**，点一下切到另一种（[ViewModeTogglePolicy.next]）；
 * - 点击后给一句短暂 Toast 提示「已切到列表 / 已切到宫格」，弥补单图标不易看出可切；
 * - 保留 34dp 的透明点击区（无底色、无圆角框），保证手指好点。
 *
 * `textColor` 现在是图标着色来源，签名不变，所有调用点一行都不用改。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun ViewModeToggle(
    current: MediaViewMode,
    textColor: Color,
    /**
     * r303（用户 2026-11-09）：「切换图标太大了」，要与所在顶栏的其他图标同尺寸。
     * 传**同一行 Material 图标所在的盒子尺寸**（回收站/四清单 20dp、手机图集页 24dp），
     * ModeIcon 内部再按 Material 的 83% 光学尺寸内缩，视觉上才会和旁边图标一样大。
     */
    iconSize: Dp = 20.dp,
    onChange: (MediaViewMode) -> Unit
) {
    val context = LocalContext.current
    // task: i18n-tail-3：semantics 的 lambda 不是 @Composable，描述先在这里取好。
    val toggleDescription = stringResource(ViewModeTogglePolicy.contentDescriptionRes(current))
    Box(
        Modifier
            .size(34.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                val next = ViewModeTogglePolicy.next(current)
                onChange(next)
                Toast.makeText(
                    context,
                    context.getString(ViewModeTogglePolicy.switchMessageRes(next)),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .semantics {
                contentDescription = toggleDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        ModeIcon(current, textColor, iconSize)
    }
}

/**
 * 自绘图标：项目只依赖 `material3` 核心图标集，没有 GridView / ViewList，
 * 所以按项目既有惯例用 Canvas + drawRoundRect 画 2×2 方块（宫格）/ 两行图文（列表），
 * 不引入 `material-icons-extended`。
 */
@Composable
private fun ModeIcon(mode: MediaViewMode, tint: Color, iconSize: Dp) {
    // r303：Material 图标在 iconSize 盒子里只画到约 83%（四周留白），自绘图形原先铺满整盒
    // 24dp ⇒ 视觉比旁边图标大一圈（用户报「切换图标太大了」）。这里画在 83% 的内盒里，
    // 外盒仍由 34dp 点击区保证好点。
    Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(iconSize * 0.83f)) {
            val s = size.minDimension
            val gap = s * 0.12f
            val radius = CornerRadius(s * 0.08f)
            when (mode) {
                MediaViewMode.GRID -> {
                    val cell = (s - gap) / 2f
                    for (row in 0..1) {
                        for (col in 0..1) {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                                size = Size(cell, cell),
                                cornerRadius = radius
                            )
                        }
                    }
                }
                MediaViewMode.LIST -> {
                    val rowH = (s - gap) / 2f
                    val boxW = s * 0.32f
                    val lineX = boxW + gap
                    for (row in 0..1) {
                        val top = row * (rowH + gap)
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(0f, top),
                            size = Size(boxW, rowH),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(lineX, top + rowH * 0.16f),
                            size = Size(s - lineX, rowH * 0.24f),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = tint.copy(alpha = 0.55f),
                            topLeft = Offset(lineX, top + rowH * 0.58f),
                            size = Size((s - lineX) * 0.72f, rowH * 0.20f),
                            cornerRadius = radius
                        )
                    }
                }
            }
        }
    }
}

/** 格子根坐标 → 查看器入场动画的源矩形；取不到就退默认（中央展开）。 */
private fun rectOf(coords: LayoutCoordinates?): com.tabula.v3.ui.components.SourceRect {
    val r = coords?.takeIf { it.isAttached }?.boundsInRoot()
        ?: return com.tabula.v3.ui.components.SourceRect()
    return com.tabula.v3.ui.components.SourceRect(
        x = r.left, y = r.top, width = r.width, height = r.height, cornerRadius = 4f
    )
}
