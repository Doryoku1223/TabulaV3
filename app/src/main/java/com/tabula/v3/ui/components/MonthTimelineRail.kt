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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius
import kotlin.math.roundToInt

/**
 * r288（用户拍板 V7）：**常驻**滚动条 + 比例拖动（线性阻尼）。
 *
 * - 滚动条常驻右缘，拇指位置随页面滚动进度走（r303），不随宫格滚动移动、不淡出；
 * - **按住上下拖** → [onScrub] 回报 0..1 比例，调用方按比例 `scrollToItem`——
 *   手指行程与内容位置线性对应（阻尼感），不再按月跳跃（r282「一下子拉到底」实锤）；
 * - 拖动中拇指跟随手指（活动范围 = 轨道全长），旁边浮现 [scrubLines] 药丸
 *   （时间行必有 / 地点行按定位有无，r282 口径）；松手拇指回进度位、药丸消失；
 * - r502（B6）：**行程端点 = 拇指中心**（frac=0 中心在轨道顶、frac=1 在轨道底），
 *   调用方 padding 表达拇指中心的活动范围——顶/底内缩 railHalfRow 即可让
 *   起/终点落在第一行/最后一行照片中线。
 *
 * 回调一律走 [rememberUpdatedState]——pointerInput 的 key 放 lambda/
 * 每次重组重建的 List，都会在拖动中掐断手势（r281/r282 教训）。
 */
@Composable
fun MonthTimelineRail(
    /** 拖动回报 0..1（0 = 顶部/最新，1 = 底部/最旧）。 */
    onScrub: (Float) -> Unit,
    /** 拖动中药丸内容：第一行时间，第二行地点（可无）。 */
    // r794（性能审计 §五 试点）：同 MediaBadges —— 叶子签名吃 ImmutableList，
    // 调用点转换，不动 CollectionLocalState/AlbumLocalState 的持有类型。
    scrubLines: kotlinx.collections.immutable.ImmutableList<String>,
    modifier: Modifier = Modifier,
    /**
     * r303（用户报障）：页面当前滚动进度 0..1 —— 拇指平时跟着页面走，
     * 拖动时以手指为准。调用方用 `ScrollbarProgress.fraction` 算。
     */
    progress: Float = 0f
) {
    val onScrubState = rememberUpdatedState(onScrub)
    val scrubLinesState = rememberUpdatedState(scrubLines)

    var railHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val railHeight = with(density) { railHeightPx.toDp() }
    var dragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }
    // r303：进度每帧都变，用 State 包一层，拇指位置在 layout 阶段读取，避免逐帧重组。
    val progressState = rememberUpdatedState(progress)

    val thumbHeight = 54.dp
    val thumbHeightPx = with(density) { thumbHeight.toPx() }
    val trackHeight = railHeight - thumbHeight
    // r289：首组合 railHeightPx=0 → trackHeight 负 → coerceIn 空区间崩溃（r286 同类漏网）。
    val pillTop = if (railHeightPx <= 0f) 0.dp else (trackHeight * dragFrac).coerceIn(0.dp, railHeight - 130.dp)

    Box(
        modifier
            .onSizeChanged { railHeightPx = it.height.toFloat() }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val frac = (offset.y / railHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubState.value(frac)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.y / railHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        if (frac != dragFrac) {
                            dragFrac = frac
                            onScrubState.value(frac)
                        }
                    },
                    onDragEnd = {
                        dragging = false
                    },
                    onDragCancel = {
                        dragging = false
                    }
                )
            }
    ) {
        // 常驻滚动条：位置 = 页面滚动进度（拖动时 = 手指）。
        // r502（B6 用户拍板）：**行程端点语义 = 拇指中心**——frac=0 时拇指中心在轨道顶、
        // frac=1 时在轨道底（半颗拇指出界，iOS 滚动条同款）。调用方用 padding 把轨道
        // 顶/底摆在「第一行/最后一行照片中线」上，拇指中心即精确落在照片中线
        // （旧语义端点=拇指顶，中心差 thumbHeight/2=27dp，起点永远在中线下方）。
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset {
                    val frac = if (dragging) dragFrac else progressState.value.coerceIn(0f, 1f)
                    val trackPx = (railHeightPx - thumbHeightPx).coerceAtLeast(0f)
                    IntOffset(0, (trackPx * frac - thumbHeightPx / 2f).roundToInt())
                }
                .padding(end = 12.dp)
                .size(width = 16.dp, height = thumbHeight)
                .background(
                    Color.White.copy(alpha = if (dragging) 0.92f else 0.78f),
                    LqRadius.shape(LqRadius.Inset)
                )
        ) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = ((i - 1) * 6).dp)
                        .width(10.dp)
                        .height(2.5.dp)
                        .background(LqColor.card(true).copy(alpha = 0.5f), LqRadius.shape(LqRadius.Bar))
                )
            }
        }

        // 拖动中的药丸（时间 / 地点；无定位 → 只有时间一行），跟随手指。
        if (dragging && scrubLinesState.value.isNotEmpty()) {
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = pillTop)
                    .padding(end = 34.dp)
                    .background(
                        Color.White.copy(alpha = 0.95f),
                        LqRadius.shape(LqRadius.InnerBox)
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                scrubLinesState.value.forEachIndexed { i, line ->
                    Text(
                        line,
                        fontSize = LqFont.Caption,
                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium,
                        color = LqColor.card(true).copy(alpha = if (i == 0) 1f else 0.72f)
                    )
                }
            }
        }
    }
}
