package com.tabula.v3.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberUpdatedState
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * r281（T2 触摸显影 + T1 素轴，用户拍板）：宫格右侧月度时间轴的最终形态。
 *
 * - **看照片时零遮挡**：整列隐藏，右缘只留一条 3dp 细滑轨 + thumb（停在当前可视月的比例位置）；
 * - **按住右缘** → 整列淡入（素轴：无底衬纯文字，拖到的月蓝色加粗、其余半透明白 + 深色投影）；
 * - **拖动** = 实时跳月（[onScrubTo]，调用方即时滚动宫格）；
 * - **按住不动**（长按后未拖）→ 「只看这月」气泡，松手回调 [onPickMonth]（调用方落成月份筛选）；
 * - 松手 0.6s 后整列淡出。
 *
 * 月份跨度 ≥3 才由调用方挂载；被筛掉的月份 [enabledFor] = false，淡显且不可选。
 */
@Composable
fun MonthTimelineRail(
    labels: List<String>,
    enabledFor: (Int) -> Boolean,
    /** 当前可视月在轴上的序号；-1 = 未知（thumb 居中兜底）。 */
    currentMonthIndex: Int,
    onScrubTo: (Int) -> Unit,
    onPickMonth: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var revealed by remember { mutableStateOf(false) }
    var highlight by remember { mutableStateOf(-1) }
    var pickMode by remember { mutableStateOf(false) }
    var itemTop by remember { mutableStateOf<List<Float>>(emptyList()) }
    var railHeight by remember { mutableStateOf(0f) }
    var fadeJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    // r281 教训：pointerInput 的 key 不能放 lambda——拖动中每次重组（滚动→currentMonthIndex 变）
    // 都会让手势检测重启、拖动被掐断。回调一律走 rememberUpdatedState。
    val enabledForState = rememberUpdatedState(enabledFor)
    val onScrubToState = rememberUpdatedState(onScrubTo)
    val onPickMonthState = rememberUpdatedState(onPickMonth)
    val labelAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "timeline_reveal"
    )

    fun cancelFade() {
        fadeJob?.cancel()
        fadeJob = null
    }

    fun scheduleFade() {
        cancelFade()
        fadeJob = scope.launch {
            delay(600)
            revealed = false
            pickMode = false
            highlight = -1
        }
    }

    fun idxAtY(y: Float): Int? {
        if (labels.isEmpty() || itemTop.size != labels.size) return null
        val midpoints = itemTop.mapIndexed { i, top ->
            val bottom = itemTop.getOrNull(i + 1) ?: railHeight
            (top + bottom) / 2f
        }
        return midpoints.count { it <= y }.coerceIn(0, labels.size - 1)
    }

    fun applyAt(y: Float, scrub: Boolean) {
        val idx = idxAtY(y) ?: return
        if (!enabledForState.value(idx)) return
        highlight = idx
        if (scrub) onScrubToState.value(idx)
    }

    Box(
        modifier
            .onSizeChanged { railHeight = it.height.toFloat() }
            .pointerInput(labels) {
                // 任何按下先显影并掐掉淡出；抬起由各手势回调收尾（这里兜底安排淡出）。
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    revealed = true
                    cancelFade()
                    while (true) {
                        val ev = currentEvent
                        if (ev.changes.all { !it.pressed }) break
                        awaitPointerEvent()
                    }
                    scheduleFade()
                }
            }
            .pointerInput(labels) {
                detectTapGestures { offset ->
                    val idx = idxAtY(offset.y) ?: return@detectTapGestures
                    if (enabledForState.value(idx)) onScrubToState.value(idx)
                }
            }
            .pointerInput(labels) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        revealed = true
                        cancelFade()
                        pickMode = true
                        applyAt(offset.y, scrub = false)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        pickMode = false
                        applyAt(change.position.y, scrub = true)
                    },
                    onDragEnd = {
                        highlight.takeIf { it >= 0 }?.let { if (pickMode) onPickMonthState.value(it) }
                        pickMode = false
                        scheduleFade()
                    },
                    onDragCancel = {
                        pickMode = false
                        scheduleFade()
                    }
                )
            }
    ) {
        // 素轴文字列（平时 alpha 0，按住右缘淡入）。
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .alpha(labelAlpha)
                .padding(end = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            labels.forEachIndexed { idx, label ->
                val enabled = enabledFor(idx)
                val isHi = highlight == idx
                Text(
                    label,
                    fontSize = LqFont.Caption,
                    fontWeight = if (isHi) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isHi -> Color(0xFF0A84FF)
                        enabled -> Color.White.copy(alpha = 0.78f)
                        else -> Color.White.copy(alpha = 0.32f)
                    },
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.45f),
                            blurRadius = 4f
                        )
                    ),
                    modifier = Modifier
                        .padding(vertical = 3.dp)
                        .onGloballyPositioned { coords ->
                            val top = coords.boundsInParent().top
                            if (idx < itemTop.size) {
                                if (itemTop[idx] != top) {
                                    itemTop = itemTop.toMutableList().also { it[idx] = top }
                                }
                            } else {
                                itemTop = itemTop + listOf(top)
                            }
                        }
                )
            }
        }

        // 「只看这月」气泡（长按未拖时）。
        if (pickMode && highlight >= 0) {
            Text(
                "只看这月",
                fontSize = LqFont.Caption,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 96.dp)
                    .background(Color(0xFF0A84FF).copy(alpha = 0.92f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // 细滑轨 + thumb（平时唯一可见的部分）。
        val trackHeight = railHeight.dp.coerceAtLeast(120.dp)
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 3.dp)
                .width(3.dp)
                .height(trackHeight)
                .background(Color.White.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
        )
        if (labels.isNotEmpty()) {
            val frac = if (currentMonthIndex in labels.indices) {
                (currentMonthIndex + 0.5f) / labels.size
            } else {
                0.5f
            }
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = ((frac - 0.5f) * trackHeight.value).dp)
                    .width(14.dp)
                    .height(34.dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(7.dp))
            )
        }
    }
}
