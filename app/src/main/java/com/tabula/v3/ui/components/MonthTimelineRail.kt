package com.tabula.v3.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * r282（用户拍板 V4c）：宫格滚动指示小图标 + 拖动时两行时间/地点药丸。
 *
 * - **滚动宫格时**右缘浮现一枚**半透明小图标**（24dp 圆角方块 + 三道白握点），垂直位置 =
 *   当前可视月在全部月份里的比例；停止滚动 1s 后淡出（显隐由 [currentMonthIndex] 的变化驱动）；
 * - **按住小图标上下拖** → 高亮月跟随手指、[onScrubTo] 实时跳月，同时 thumb 旁浮现
 *   **两行药丸**：第一行时间、第二行地点（[placeFor] 返回 null = 该月无定位，**地点行整体省略、
 *   药丸只有时间一行**，不留空位）；
 * - 单击小图标任意位置 = 跳到对应比例的月份。
 *
 * 月份跨度 ≥3 才由调用方挂载；回调一律走 [rememberUpdatedState]——
 * pointerInput 的 key 放 lambda 会在拖动中被重组掐断（r281 教训）。
 */
@Composable
fun MonthTimelineRail(
    months: List<Int>,
    labelFor: (Int) -> String,
    enabledFor: (Int) -> Boolean,
    /** 当前可视月在 [months] 里的序号；-1 = 未知。 */
    currentMonthIndex: Int,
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
    var visibleTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var fadeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // 滚动中（currentMonthIndex 变化）→ 显影 1s 后淡出；拖动中常显。
    androidx.compose.runtime.LaunchedEffect(currentMonthIndex) {
        if (currentMonthIndex < 0 || dragging) return@LaunchedEffect
        visibleTick++
        fadeJob?.cancel()
        fadeJob = scope.launch {
            delay(1000)
            visibleTick++
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (dragging || visibleTick % 2 == 1) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "tl_icon_alpha"
    )

    fun idxAtFrac(frac: Float): Int? {
        val list = monthsState.value
        if (list.isEmpty()) return null
        val raw = (frac * list.size).toInt().coerceIn(0, list.size - 1)
        // 命中被筛掉的月份 → 找最近的可选月份。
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

    val activeIndex = if (dragging) dragIndex else currentMonthIndex
    val frac = if (activeIndex in months.indices) {
        (activeIndex + 0.5f) / months.size
    } else {
        0.5f
    }

    Box(
        modifier
            .onSizeChanged { railHeightPx = it.height.toFloat() }
    ) {
        // 小图标（拖动手柄 + 滚动指示）。
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(y = ((railHeight - 48.dp) * (frac - 0.5f)))
                .alpha(alpha)
                .padding(end = 6.dp)
                .size(24.dp)
                .background(
                    Color(0xFF78787A).copy(alpha = if (dragging) 0.6f else 0.42f),
                    RoundedCornerShape(8.dp)
                )
                .pointerInput(months) {
                    detectTapGestures { offset ->
                        val fracTap = (offset.y + 12f) / railHeightPx.coerceAtLeast(1f)
                        idxAtFrac(fracTap)?.let { onScrubToState.value(it) }
                    }
                }
                .pointerInput(months) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            fadeJob?.cancel()
                            val fracDown = (offset.y + 12f) / railHeightPx.coerceAtLeast(1f)
                            dragIndex = idxAtFrac(fracDown) ?: currentMonthIndex
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val fracDrag = (change.position.y + 12f) / railHeightPx.coerceAtLeast(1f)
                            idxAtFrac(fracDrag)?.let {
                                if (it != dragIndex) {
                                    dragIndex = it
                                    onScrubToState.value(it)
                                }
                            }
                        },
                        onDragEnd = {
                            dragging = false
                            visibleTick++
                            scope.launch {
                                delay(1000)
                                visibleTick++
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            visibleTick++
                        }
                    )
                }
        ) {
            // 三道白色握点。
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(12.dp)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(1.dp))
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(12.dp)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(1.dp))
                    .offset(y = (-5).dp)
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(12.dp)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(1.dp))
                    .offset(y = 5.dp)
            )
        }

        // 拖动中的两行药丸（时间 / 地点；无定位 → 只有时间一行）。
        if (dragging && activeIndex in months.indices) {
            val mk = months[activeIndex]
            val place = placeFor(mk)?.takeIf { it.isNotBlank() }
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = ((railHeight - 48.dp) * (frac - 0.5f)))
                    .padding(end = 40.dp)
                    .background(
                        Color(0xFFFFFFFF).copy(alpha = 0.94f),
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
