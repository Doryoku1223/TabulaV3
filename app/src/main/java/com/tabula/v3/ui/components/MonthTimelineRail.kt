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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * r284（用户拍板）：**常驻**滚动条——交互大简化。
 *
 * - 滚动条固定在右缘垂直居中，**始终可见**、不随宫格滚动移动（r283 的"滚动显影 1s 淡出"
 *   在几万张、同月滚几十页时等于消失——用户明确否定该逻辑）；
 * - **按住滚动条上下拖**才动：高亮月跟随手指、[onScrubTo] 实时跳月，滚动条本体跟随手指、
 *   旁边浮现**两行药丸**（第一行时间、第二行地点；[placeFor] null/空 = 无定位，
 *   **地点行整体省略、药丸只有时间一行**）；松手滚动条回居中、药丸消失；
 * - 命中区域只有滚动条本体（16×64dp），不挡宫格瓦片的点击。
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
    var dragY by remember { mutableFloatStateOf(0f) }
    var scrubJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun idxAtY(y: Float): Int? {
        val list = monthsState.value
        if (list.isEmpty() || railHeightPx <= 0f) return null
        val raw = (y / railHeightPx * list.size).toInt().coerceIn(0, list.size - 1)
        if (enabledForState.value(raw)) return raw
        var best: Int? = null
        var bestDist = Int.MAX_VALUE
        for (i in list.indices) {
            if (!enabledForState.value(i)) continue
            val d = kotlin.math.abs(i - raw)
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return best
    }

    Box(
        modifier
            .onSizeChanged { railHeightPx = it.height.toFloat() }
    ) {
        // 常驻滚动条：右缘垂直居中，拖动时跟随手指。
        val dragOffsetY = if (dragging) {
            // 手指 y 相对 rail 中心，夹在轨道范围内（留出半根滚动条）。
            val half = (railHeight - 64.dp) / 2
            (dragY.dp - railHeight / 2).coerceIn(-half, half)
        } else {
            0.dp
        }
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(y = dragOffsetY)
                .padding(end = 5.dp)
                .size(width = 16.dp, height = 64.dp)
                .alpha(if (dragging) 0.85f else 0.6f)
                .background(
                    Color(0xFF78787A).copy(alpha = if (dragging) 0.8f else 0.55f),
                    RoundedCornerShape(8.dp)
                )
                .pointerInput(months) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragY = offset.y
                            idxAtY(offset.y)?.let {
                                dragIndex = it
                                onScrubToState.value(it)
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragY = change.position.y
                            idxAtY(change.position.y)?.let {
                                if (it != dragIndex) {
                                    dragIndex = it
                                    // 拖动跳月走防抖：每月界只发一次（scrubJob 串行化）。
                                    scrubJob?.cancel()
                                    scrubJob = scope.launch {
                                        onScrubToState.value(it)
                                    }
                                }
                            }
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
            // 三道白色握点。
            repeat(3) { i ->
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = ((i - 1) * 6).dp)
                        .width(10.dp)
                        .height(2.5.dp)
                        .background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(2.dp))
                )
            }
        }

        // 拖动中的两行药丸（时间 / 地点；无定位 → 只有时间一行），跟随手指。
        if (dragging && dragIndex in monthsState.value.indices) {
            val mk = monthsState.value[dragIndex]
            val place = placeFor(mk)?.takeIf { it.isNotBlank() }
            val half = (railHeight - 64.dp) / 2
            val pillOffsetY = (dragY.dp - railHeight / 2).coerceIn(-half, half)
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = pillOffsetY)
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
