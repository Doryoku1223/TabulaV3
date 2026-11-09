package com.tabula.v3.ui.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback

class StringDragSelectState<T>(
    private val items: () -> List<T>,
    private val itemKey: (T) -> String,
    private val selectedIds: () -> Set<String>,
    private val onSelectionChange: (Set<String>) -> Unit,
    private val onEnterSelectionMode: () -> Unit
) {
    internal val itemBounds = mutableMapOf<String, ItemBounds>()
    internal var gridPositionInWindow: Offset = Offset.Zero

    internal var isDragging by mutableStateOf(false)
    internal var dragStartId: String? = null
    internal var lastHoveredId: String? = null
    // r293：两套浏览页共用的「回退即取消」路径栈，取代 r292 的只加选。
    private val dragPath = DragSelectPathState()
    private var pendingStartId: String? = null
    /** 只有手指真正跨到另一格，这一轮才升级成「拖选」。 */
    private var dragActivated = false

    fun registerGridPosition(position: Offset) {
        gridPositionInWindow = position
    }

    fun registerItemBounds(id: String, bounds: ItemBounds) {
        itemBounds[id] = bounds
    }

    fun onDragStart(startPosition: Offset, haptic: HapticFeedback) {
        val windowPosition = startPosition + gridPositionInWindow
        val hitItem = findItemAt(windowPosition)
        if (hitItem != null) {
            isDragging = true
            dragStartId = hitItem
            lastHoveredId = hitItem
            pendingStartId = hitItem
            dragActivated = false
            // r293 设备实测：同一格内的「单击」不在这里改选区，完全交给列表项的
            // combinedClickable.onClick 做 toggle（取消 / 增加）。否则点一下未选中项会
            // 被父层先加选、再被 onClick 取消，净效果为零 —— 点选增加就失效了。
        }
    }

    fun onDrag(position: Offset, haptic: HapticFeedback) {
        if (!isDragging) return
        val windowPosition = position + gridPositionInWindow
        val hitItem = findItemAt(windowPosition)
        if (hitItem == null || hitItem == lastHoveredId) return
        lastHoveredId = hitItem
        if (!dragActivated) {
            // 第一次真正跨格：此刻才用点击前的真实选区初始化路径栈并补上起点。
            dragActivated = true
            dragPath.begin(selectedIds())
            onEnterSelectionMode()
            pendingStartId?.let { startId ->
                if (dragPath.apply(startId).changed) {
                    onSelectionChange(dragPath.selection)
                }
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (dragPath.apply(hitItem).changed) {
            onSelectionChange(dragPath.selection)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun onDragEnd() {
        isDragging = false
        dragStartId = null
        lastHoveredId = null
        pendingStartId = null
        dragActivated = false
        dragPath.reset()
    }

    fun onDragCancel() {
        onDragEnd()
    }

    private fun findItemAt(position: Offset): String? {
        for ((id, bounds) in itemBounds) {
            if (bounds.contains(position)) {
                return id
            }
        }
        return null
    }
}

/**
 * 创建并记住 StringDragSelectState
 *
 * 使用 rememberUpdatedState 确保回调和数据始终指向最新值，
 * 而 State 对象本身只创建一次，不会因 selectedIds 变化而重建。
 * 这样 itemBounds 不会丢失，拖动手势也不会被中断。
 */
@Composable
fun <T> rememberStringDragSelectState(
    items: List<T>,
    itemKey: (T) -> String,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onEnterSelectionMode: () -> Unit
): StringDragSelectState<T> {
    val updatedItems = rememberUpdatedState(items)
    val updatedSelectedIds = rememberUpdatedState(selectedIds)
    val updatedOnSelectionChange = rememberUpdatedState(onSelectionChange)
    val updatedOnEnterSelectionMode = rememberUpdatedState(onEnterSelectionMode)

    return remember {
        StringDragSelectState(
            items = { updatedItems.value },
            itemKey = itemKey,
            selectedIds = { updatedSelectedIds.value },
            onSelectionChange = { updatedOnSelectionChange.value(it) },
            onEnterSelectionMode = { updatedOnEnterSelectionMode.value() }
        )
    }
}

@Composable
fun <T> Modifier.gridDragHandlerString(
    dragSelectState: StringDragSelectState<T>,
    isSelectionMode: Boolean = false
): Modifier {
    val haptic = LocalHapticFeedback.current

    return if (isSelectionMode) {
        this
            .onGloballyPositioned { coordinates ->
                dragSelectState.registerGridPosition(coordinates.positionInWindow())
            }
            .pointerInput(dragSelectState, isSelectionMode) {
                awaitEachGesture {
                    // r333/r334（用户报障整体修复）：选择模式下必须能**自由滚动**。
                    // r292 的无条件 down.consume + 全量消费移动把 LazyGrid/LazyColumn 滚动
                    // 全部挡死。改为长按门控（与四清单 r333 同款）：
                    // 普通滑动（超时内移动/抬起）= 不消费，交给网格自己滚；
                    // 停住超过 longPressTimeout 才升级拖选（r291「长按拖框」原设计）。
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            // 第二根手指落下 = 捏合缩放，不是拖选。
                            if (event.changes.size > 1) break
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                        true
                    }
                    if (interrupted != null) return@awaitEachGesture

                    dragSelectState.onDragStart(down.position, haptic)
                    dragSelectState.onDrag(down.position, haptic)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val changes = event.changes.firstOrNull() ?: break
                        if (!changes.pressed) break
                        // 只消费真正超过 slop 的移动（挡住滚动、接管拖选），
                        // 轻点让 up 完整落到瓦片的 combinedClickable（选择模式单击 = 勾选/取消）。
                        if ((changes.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            changes.consume()
                        }
                        dragSelectState.onDrag(changes.position, haptic)
                    }
                    dragSelectState.onDragEnd()
                }
            }
    } else {
        this
    }
}

fun <T> Modifier.itemDragReceiverString(
    dragSelectState: StringDragSelectState<T>,
    itemId: String
): Modifier {
    return this.onGloballyPositioned { coordinates ->
        val position = coordinates.positionInWindow()
        val size = coordinates.size
        dragSelectState.registerItemBounds(
            itemId,
            ItemBounds(
                left = position.x,
                top = position.y,
                right = position.x + size.width,
                bottom = position.y + size.height
            )
        )
    }
}
