package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import kotlin.math.roundToInt

/**
 * r278（方案三/六，用户拍板）：宫格右侧月度时间轴。
 *
 * - **单击**某月 = 跳转到该月（调用方滚动宫格）；
 * - **长按（可拖动）** = 选中一个月份，松手回调 [onPickMonth]（调用方把它落成「只看这月」筛选）；
 *   按住期间气泡跟随，选中月高亮。
 *
 * 轴的可见性由调用方决定（月份跨度 ≥3 才显示）；被筛掉的月份 [enabledFor] 返回 false，
 * 刻度变淡且不可选。
 */
@Composable
fun MonthTimelineRail(
    labels: List<String>,
    enabledFor: (Int) -> Boolean,
    onTap: (Int) -> Unit,
    onPickMonth: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalIsDarkTheme.current
    var picking by remember { mutableStateOf<Int?>(null) }
    var itemTop by remember { mutableStateOf<List<Float>>(emptyList()) }
    var railHeight by remember { mutableStateOf(0f) }

    Box(modifier) {
        // 「只看这月」气泡：长按期间浮在轴左侧。
        if (picking != null) {
            Text(
                "只看这月",
                fontSize = LqFont.Caption,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 34.dp)
                    .background(Color(0xFF0A84FF).copy(alpha = 0.92f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        Column(
            Modifier
                .onGloballyPositioned { railHeight = it.size.height.toFloat() }
                .pointerInput(labels, enabledFor) {
                    detectTapGestures { offset ->
                        val idx = indexAtY(offset.y, itemTop, railHeight, labels.size)
                        if (idx != null && enabledFor(idx)) onTap(idx)
                    }
                }
                .pointerInput(labels, enabledFor) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            val idx = indexAtY(offset.y, itemTop, railHeight, labels.size)
                            if (idx != null && enabledFor(idx)) picking = idx
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val idx = indexAtY(change.position.y, itemTop, railHeight, labels.size)
                            if (idx != null && enabledFor(idx)) picking = idx
                        },
                        onDragEnd = {
                            picking?.let { onPickMonth(it) }
                            picking = null
                        },
                        onDragCancel = { picking = null }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            labels.forEachIndexed { idx, label ->
                val enabled = enabledFor(idx)
                val isPicking = picking == idx
                // r279：Micro→Caption 放大；每档带底衬胶囊（浅色白底/深色深灰底），照片上读得清。
                Text(
                    label,
                    fontSize = LqFont.Caption,
                    fontWeight = if (isPicking) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isPicking -> Color(0xFF0A84FF)
                        enabled -> if (isDarkTheme) Color.White else Color(0xFF3C3C43)
                        else -> (if (isDarkTheme) Color.White else Color(0xFF3C3C43)).copy(alpha = 0.35f)
                    },
                    modifier = Modifier
                        .background(
                            when {
                                isPicking -> Color(0xFF0A84FF).copy(alpha = 0.15f)
                                isDarkTheme -> Color(0xFF1C1C1E).copy(alpha = 0.55f)
                                else -> Color.White.copy(alpha = 0.8f)
                            },
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 7.dp, vertical = 4.dp)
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
    }
}

private fun indexAtY(y: Float, itemTop: List<Float>, railHeight: Float, count: Int): Int? {
    if (count == 0) return null
    if (itemTop.size != count) return null
    // 用每刻度中点划分；首尾按越界夹取，让整条轴都可拖。
    val midpoints = itemTop.mapIndexed { i, top ->
        val bottom = itemTop.getOrNull(i + 1) ?: railHeight
        (top + bottom) / 2f
    }
    var idx = midpoints.count { it <= y }
    idx = idx.coerceIn(0, count - 1)
    return idx
}

