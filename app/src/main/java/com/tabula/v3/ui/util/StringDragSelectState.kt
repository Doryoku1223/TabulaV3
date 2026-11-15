package com.tabula.v3.ui.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.liangqing.photos.ui.DragAutoScroll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
    // r335：拖选中的手指位置与边缘自动滚动速度，供修饰符层的自动续滚循环读取
    //（拖到屏幕上/下边缘时列表自动续滚并补选新露出的格子，r293 从四清单移植）。
    internal var lastDragPos: Offset? = null
    internal var autoScrollSpeed: Float = 0f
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

    // r521（detekt UnusedParameter）：haptic 参数从未使用——拖选触感在 MediaBrowser 的
    // onDragEnd/单击 toggle 处直接发（HapticFeedback.lightTap），onDragStart 不发。
    fun onDragStart(startPosition: Offset) {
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
    isSelectionMode: Boolean = false,
    autoScrollBy: (suspend (Float) -> Unit)? = null
): Modifier {
    val haptic = LocalHapticFeedback.current
    val edgeScrollPx = with(LocalDensity.current) { 64.dp.toPx() }
    val maxScrollPx = with(LocalDensity.current) { 18.dp.toPx() }

    if (autoScrollBy != null) {
        // r335：拖选中手指停在上/下边缘时自动续滚并补选新露出的格子
        //（r293 从四清单 DragAutoScroll 移植——相册/回收站此前没有这套，
        // 长拖只能选中一屏内的格子，用户报障「只能抬手重新滑动」）。
        LaunchedEffect(dragSelectState, autoScrollBy) {
            while (true) {
                val pos = dragSelectState.lastDragPos
                val speed = dragSelectState.autoScrollSpeed
                if (speed != 0f && pos != null) {
                    autoScrollBy(speed)
                    dragSelectState.onDrag(pos, haptic)
                }
                delay(16)
            }
        }
    }

    // r339（用户报障「第一次选中不成功」）：与四清单 MediaBrowser 对齐——手势处理器
    // **常驻**，不再以 isSelectionMode 为挂载条件、也不进 pointerInput key。
    // 旧写法（仅在多选时挂载 + key 带 isSelectionMode）下，第一次长按瓦片由瓦片自身
    // onLongClick 进多选 ⇒ key 变化 ⇒ pointerInput 当场重启 ⇒ 正在进行的手势丢失，
    // 后续拖动无人接收，只能抬手重来。常驻后长按门控贯穿整个手势：
    // 普通滑动（超时内移动/抬起）= 不消费，交给网格自己滚；
    // 停住超过 longPressTimeout 才升级拖选（r291「长按拖框」原设计）。
    return this
        .onGloballyPositioned { coordinates ->
            dragSelectState.registerGridPosition(coordinates.positionInWindow())
        }
        .pointerInput(dragSelectState) {
            awaitEachGesture {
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

                dragSelectState.lastDragPos = down.position
                dragSelectState.onDragStart(down.position)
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
                    dragSelectState.lastDragPos = changes.position
                    dragSelectState.autoScrollSpeed = DragAutoScroll.speedFor(
                        changes.position.y, size.height.toFloat(), edgeScrollPx, maxScrollPx
                    )
                    dragSelectState.onDrag(changes.position, haptic)
                }
                dragSelectState.onDragEnd()
                dragSelectState.autoScrollSpeed = 0f
                dragSelectState.lastDragPos = null
            }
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
