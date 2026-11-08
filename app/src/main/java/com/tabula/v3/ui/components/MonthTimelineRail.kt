package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqFont

/**
 * r285（用户拍板 V5）：**常驻**滚动条，停靠在右缘**靠上**（照片起始位置）。
 *
 * - 平时：深色胶囊（1C1C1E 65%，白握点）停在顶部——颜色够深、浅色/深色照片上都清楚，
 *   长度 80dp；**不随宫格滚动移动、不淡出**（r284 口径）；
 * - **按住上下拖**：滚动条跟随手指，高亮月实时变化、[onScrubTo] 跳月，旁边浮现
 *   **两行药丸**（时间 / 地点；[placeFor] 空 = 无定位 → 只有时间一行）；松手回停靠位、药丸消失；
 * - 手势区 = 整条右缘轨道（全高），但**只有拖动才消费**——轻触不消费，瓦片点击不受影响；
 *   从轨道任意位置按下即开始拖动（不必精确捏住胶囊）。
 *
 * 月份跨度 ≥3 才由调用方挂载；回调一律走 [rememberUpdatedState]——
 * pointerInput 的 key 放 lambda/每次重组重建的 List，都会在拖动中掐断手势（r281/r282 教训）。
 */
@Composable
fun MonthTimelineRail(
    months: List<Int>,
    labelFor: (Int) -> String,
    enabledFor: (Int) -> Boolean,
    /** 该月地点（页面缓存查询）；null / 空串 = 无定位 → 药丸只显示时间一行。 */
    placeFor: (Int) -> String?,
    onScrubTo: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val enabledForState = rememberUpdatedState(enabledFor)
    val onScrubToState = rememberUpdatedState(onScrubTo)
    val monthsState = rememberUpdatedState(months)

    var railHeightPx by remember { mutableFloatStateOf(0f) }
    val railHeight = with(LocalDensity.current) { railHeightPx.toDp() }
    var dragging by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableIntStateOf(-1) }
    var dragFrac by remember { mutableFloatStateOf(0f) }

    fun applyDrag(yPx: Float) {
        val frac = (yPx / railHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        dragFrac = frac
        val list = monthsState.value
        if (list.isEmpty()) return
        var idx = (frac * list.size).toInt().coerceIn(0, list.size - 1)
        if (!enabledForState.value(idx)) {
            var best: Int? = null
            var bestDist = Int.MAX_VALUE
            for (i in list.indices) {
                if (!enabledForState.value(i)) continue
                val d = kotlin.math.abs(i - idx)
                if (d < bestDist) {
                    bestDist = d
                    best = i
                }
            }
            idx = best ?: return
        }
        if (idx != dragIndex) {
            dragIndex = idx
            onScrubToState.value(idx)
        }
    }

    val thumbHeight = 54.dp
    // 拖动中胶囊跟随手指；平时停靠顶部。
    val thumbTop = if (dragging) {
        (railHeight - thumbHeight) * dragFrac
    } else {
        0.dp
    }
    // r286：首组合时 railHeightPx 尚未量出（=0），railHeight-60dp 为负 → coerceIn 空区间崩溃（真机实锤）。
    val pillTop = if (railHeightPx <= 0f) {
        0.dp
    } else {
        ((railHeight - 130.dp) * dragFrac).coerceIn(0.dp, railHeight - 130.dp)
    }

    Box(
        modifier
            .onSizeChanged { railHeightPx = it.height.toFloat() }
            .pointerInput(months) {
                detectDragGestures(
                    onDragStart = { offset ->
                        android.util.Log.d("r287drag", "start y=" + offset.y)
                        dragging = true
                        applyDrag(offset.y)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        android.util.Log.d("r287drag", "drag y=" + change.position.y)
                        applyDrag(change.position.y)
                    },
                    onDragEnd = {
                        dragging = false
                        dragIndex = -1
                    },
                    onDragCancel = {
                        dragging = false
                        dragIndex = -1
                    }
                )
            }
    ) {
        // 常驻滚动条：停靠顶部，拖动跟随手指。
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(y = thumbTop)
                .padding(end = 12.dp)
                .size(width = 16.dp, height = thumbHeight)
                .shadow(3.dp, RoundedCornerShape(8.dp))
                .background(
                    Color.White.copy(alpha = if (dragging) 0.92f else 0.78f),
                    RoundedCornerShape(8.dp)
                )
        ) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = ((i - 1) * 6).dp)
                        .width(10.dp)
                        .height(2.5.dp)
                        .background(Color(0xFF1C1C1E).copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                )
            }
        }

        // 拖动中的两行药丸（时间 / 地点；无定位 → 只有时间一行），跟随手指。
        if (dragging && dragIndex in monthsState.value.indices) {
            val mk = monthsState.value[dragIndex]
            val place = placeFor(mk)?.takeIf { it.isNotBlank() }
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = pillTop)
                    .padding(end = 30.dp)
                    .background(
                        Color(0xFFFFFFFF).copy(alpha = 0.95f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    labelFor(mk),
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1C1C1E)
                )
                if (place != null) {
                    Text(
                        place,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF1C1C1E).copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}
