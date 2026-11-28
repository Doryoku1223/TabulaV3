package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.liangqing.photos.deck.DeckItem

/**
 * 牌堆两侧的静态卡片（前一张 / 后一张）。
 *
 * r926（P1-7 第五刀）：从 `SwipeableCardStackContent` 里**纯搬移**出来 —— 内容逐字未改，
 * 只把外层捕获的值改成参数。这两块**不参与拖拽状态机**（只读 `breathScale` / `baseOffsetPx`），
 * 搬走不影响任何手势；`key(item.key)` 仍在这里，换卡时侧位照样整块替换。
 *
 * 拆成两个函数而不是一个：detekt 不允许一个 Composable 里并排两个顶层发射源；
 * 拆开后调用点也更好读。占位判断与原实现一致 —— 有真实的前/后一张就画它，
 * 否则**只有总数 ≥ 3** 时才补浅灰占位（少量图片叠三层反而显脏）。
 */
@Composable
internal fun DeckPrevSideCard(
    item: DeckItem?,
    visible: Boolean,
    showPlaceholder: Boolean,
    p: SwipeableParams,
    aspectRatio: Float,
    breathScale: Float,
    baseOffsetPx: Float
) {
    // ========== 底层卡片 (Prev) ==========
    // 只有当有前一张图片时才显示，少量图片时不显示 Placeholder 避免视觉混乱
    if (item != null && visible) {
        key(item.key) {
            DeckCardView(
                item = item,
                p = p,
                modifier = Modifier
                    .zIndex(0f)
                    .fillMaxWidth(0.85f)
                    .aspectRatio(aspectRatio)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = 0.90f + breathScale * 0.01f
                        scaleY = 0.90f + breathScale * 0.01f
                        translationX = -baseOffsetPx
                        rotationZ = -8f
                    },
                cornerRadius = 16.dp,
                elevation = 4.dp
            )
        }
    } else if (showPlaceholder) {
        // 只有当图片数量 >= 3 时才显示 Placeholder，营造堆叠效果
        ImageCardPlaceholder(
            modifier = Modifier
                .zIndex(0f)
                .fillMaxWidth(0.85f)
                .aspectRatio(aspectRatio)
                .graphicsLayer {
                    transformOrigin = TransformOrigin.Center
                    scaleX = 0.90f
                    scaleY = 0.90f
                    translationX = -baseOffsetPx
                    rotationZ = -8f
                },
            cornerRadius = 16.dp,
            elevation = 4.dp
        )
    }
}

@Composable
internal fun DeckNextSideCard(
    item: DeckItem?,
    visible: Boolean,
    showPlaceholder: Boolean,
    p: SwipeableParams,
    aspectRatio: Float,
    breathScale: Float,
    baseOffsetPx: Float
) {
    // ========== 中层卡片 (Next) ==========
    // 只有当有下一张图片时才显示，少量图片时不显示 Placeholder
    if (item != null && visible) {
        key(item.key) {
            DeckCardView(
                item = item,
                p = p,
                modifier = Modifier
                    .zIndex(1f)
                    .fillMaxWidth(0.85f)
                    .aspectRatio(aspectRatio)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = 0.95f + breathScale * 0.01f
                        scaleY = 0.95f + breathScale * 0.01f
                        translationX = baseOffsetPx
                        rotationZ = 8f
                    },
                cornerRadius = 16.dp,
                elevation = 6.dp
            )
        }
    } else if (showPlaceholder) {
        // 只有当图片数量 >= 3 时才显示 Placeholder
        ImageCardPlaceholder(
            modifier = Modifier
                .zIndex(1f)
                .fillMaxWidth(0.85f)
                .aspectRatio(aspectRatio)
                .graphicsLayer {
                    transformOrigin = TransformOrigin.Center
                    scaleX = 0.95f
                    scaleY = 0.95f
                    translationX = baseOffsetPx
                    rotationZ = 8f
                },
            cornerRadius = 16.dp,
            elevation = 6.dp
        )
    }
}
