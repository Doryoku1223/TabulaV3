package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.padding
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 隔离区与手机独有清单共用的浏览视图。
 *
 * 两边原来是两套完全不同、都很简陋的列表；这里抽成一份，保证"网格 / 列表 + 多选"
 * 在两边表现一致 —— 用户不该为了同一件事学两种操作。
 */
enum class MediaViewMode { GRID, LIST }

/** 一条待浏览的媒体。缩略图由调用方注入（隔离区走 NAS，手机独有走本地 URI）。 */
data class BrowserItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isVideo: Boolean
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MediaBrowser(
    items: List<BrowserItem>,
    mode: MediaViewMode,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    /** 单击 = 打开大图；长按 = 进入选择模式并勾选（与系统相册一致）。 */
    onOpen: (String) -> Unit = {},
    /**
     * 选择模式。为真时**单击即勾选**，不再需要长按 —— 几百张的清单里
     * "每一项都要长按"是无法接受的节奏。长按任意一张进入该模式。
     */
    selectionMode: Boolean = false,
    /** 选择模式下按下并滑过就连续勾选（拖选）。 */
    onDragSelect: (String) -> Unit = {},
    tileColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
    thumbnail: @Composable (BrowserItem, Modifier) -> Unit
) {
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val paddingPx = with(density) { 12.dp.toPx() }
    val spacingPx = with(density) { 8.dp.toPx() }
    val columns = 3
    var dragVisited by remember { mutableStateOf(emptySet<Int>()) }

    /** 把视口内坐标换算成 items 的索引；网格的首项与滚动偏移都来自 LazyGridState。 */
    fun indexAt(x: Float, y: Float, viewportWidth: Float): Int? {
        val first = gridState.firstVisibleItemIndex
        val offset = gridState.firstVisibleItemScrollOffset.toFloat()
        return DragSelectHitTest.indexAt(
            x = x, y = y,
            viewportWidth = viewportWidth,
            columns = columns,
            paddingPx = paddingPx,
            spacingPx = spacingPx,
            firstVisibleIndex = first,
            firstVisibleOffset = offset,
            itemCount = items.size
        )
    }

    when (mode) {
        MediaViewMode.GRID -> LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            state = gridState,
            modifier = modifier
                .fillMaxSize()
                // 拖选：只有"已在选择模式"时才接管长按后的拖动，
                // 否则会和网格自身的滚动抢手势。
                .pointerInput(selectionMode, items, columns) {
                    val viewportWidth = size.width.toFloat()
                    if (!selectionMode) return@pointerInput
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            dragVisited = emptySet()
                            indexAt(offset.x, offset.y, viewportWidth)?.let { index ->
                                dragVisited = setOf(index)
                                items.getOrNull(index)?.let { onDragSelect(it.id) }
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            indexAt(change.position.x, change.position.y, viewportWidth)?.let { index ->
                                // 同一次拖动里每格只触发一次，避免反复切换勾选状态。
                                if (index !in dragVisited) {
                                    dragVisited = dragVisited + index
                                    items.getOrNull(index)?.let { onDragSelect(it.id) }
                                }
                            }
                        },
                        onDragEnd = { dragVisited = emptySet() },
                        onDragCancel = { dragVisited = emptySet() }
                    )
                }
        ) {
            items(items, key = { it.id }) { item ->
                val isSelected = item.id in selected
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tileColor)
                        .combinedClickable(
                            onClick = { if (selectionMode) onToggle(item.id) else onOpen(item.id) },
                            onLongClick = { onToggle(item.id) }
                        )
                ) {
                    thumbnail(item, Modifier.fillMaxSize())
                    if (item.isVideo) {
                        Text(
                            "▶",
                            color = Color.White,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    SelectionBadge(isSelected, Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
        }

        MediaViewMode.LIST -> LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier.fillMaxSize()
        ) {
            items(items, key = { it.id }) { item ->
                val isSelected = item.id in selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(tileColor)
                        .combinedClickable(
                            onClick = { if (selectionMode) onToggle(item.id) else onOpen(item.id) },
                            onLongClick = { onToggle(item.id) }
                        )
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    thumbnail(item, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)))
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SelectionBadge(isSelected, Modifier)
                }
            }
        }
    }
}

@Composable
private fun SelectionBadge(selected: Boolean, modifier: Modifier) {
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) Color(0xFF007AFF) else Color.Black.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = "已选中", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

/** 多选工具条：全选 / 计数 / 批量动作。放在列表上方，勾完立刻能看到入口。 */
@Composable
fun SelectionBar(
    total: Int,
    selectedCount: Int,
    textColor: Color,
    onToggleAll: () -> Unit,
    selectionMode: Boolean = false,
    onExitSelection: () -> Unit = {},
    actions: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (selectedCount == 0) {
                if (selectionMode) "已选 0 / $total（单击勾选）" else "未选择"
            } else {
                "已选 $selectedCount / $total"
            },
            color = textColor,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            modifier = Modifier.clickable { onToggleAll() }
        )
        Box(Modifier.weight(1f))
        actions()
        if (selectionMode) {
            Text(
                "完成",
                color = Color(0xFF0A84FF),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { onExitSelection() }
            )
        }
    }
}

/** 宫格 / 列表切换。两个界面共用一份，避免同一件事有两种样子。 */
@Composable
fun ViewModeToggle(current: MediaViewMode, textColor: Color, onChange: (MediaViewMode) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF8E8E93).copy(alpha = 0.16f))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ModeChip("宫格", current == MediaViewMode.GRID, textColor) { onChange(MediaViewMode.GRID) }
        ModeChip("列表", current == MediaViewMode.LIST, textColor) { onChange(MediaViewMode.LIST) }
    }
}

@Composable
private fun ModeChip(label: String, active: Boolean, textColor: Color, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 12.sp,
        color = if (active) Color(0xFF1C1C1E) else textColor,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) Color.White else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}
