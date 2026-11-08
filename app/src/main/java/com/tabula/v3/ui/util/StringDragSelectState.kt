package com.tabula.v3.ui.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
    internal var initialSelected: Boolean = false
    internal var lastHoveredId: String? = null
    internal var selectedDuringDrag = mutableSetOf<String>()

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
            // r292：拖选一律「只加选」——原语义是「起点已选中就取消它」，
            // 于是从已选中的那张起手拖会把选区清空、多选模式当场退出，看起来像"拖选没反应"。
            // 单项取消仍走点击 toggle；拖动只做累加，行为可预期。
            initialSelected = false
            lastHoveredId = hitItem
            selectedDuringDrag.clear()
            selectedDuringDrag.add(hitItem)

            onEnterSelectionMode()

            if (hitItem !in selectedIds()) {
                onSelectionChange(selectedIds() + hitItem)
            }

            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun onDrag(position: Offset, haptic: HapticFeedback) {
        if (!isDragging) return
        val windowPosition = position + gridPositionInWindow
        val hitItem = findItemAt(windowPosition)
        if (hitItem != null && hitItem != lastHoveredId) {
            lastHoveredId = hitItem
            if (hitItem !in selectedDuringDrag) {
                selectedDuringDrag.add(hitItem)
                val newSelection = if (initialSelected) {
                    selectedIds() - hitItem
                } else {
                    selectedIds() + hitItem
                }
                onSelectionChange(newSelection)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    fun onDragEnd() {
        isDragging = false
        dragStartId = null
        lastHoveredId = null
        selectedDuringDrag.clear()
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
                    // r292：requireUnconsumed = false——列表项 combinedClickable 消费了 down，
                    // 默认 true 会让父级看不到 down → 拖选死。主动消费 down 阻断 LazyColumn 滚动。
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragSelectState.onDragStart(down.position, haptic)
                    dragSelectState.onDrag(down.position, haptic)
                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes.firstOrNull() ?: break
                        if (!changes.pressed) break
                        changes.consume()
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
