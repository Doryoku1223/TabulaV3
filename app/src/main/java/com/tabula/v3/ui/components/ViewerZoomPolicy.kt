package com.tabula.v3.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * r752：本地页与远端页**逐字相同**的缩放钳制与归位动画，收口到一处。
 *
 * 收口前本地页叫 `clampOffset` / `animateToOriginalScale`，远端页叫 `clampRemote` /
 * `animateRemoteToOriginal` —— 四份同名不同名的实现，r735/r736 那种「一处改了另一处没跟」
 * 的手势漂移就是这么来的。
 *
 * 这里只抽纯计算 + 一个协程扩展，不碰任何 UI / 渲染结构，因此零观感变化。
 */
object ViewerZoomPolicy {

    /** 缩放后允许的平移范围：超出部分钳回边界，未放大时完全不能平移。 */
    fun clampOffset(offset: Offset, scale: Float, size: Size): Offset {
        if (size.width <= 0f || size.height <= 0f) return Offset.Zero
        val maxOffsetX = ((size.width * scale) - size.width).coerceAtLeast(0f) / 2f
        val maxOffsetY = ((size.height * scale) - size.height).coerceAtLeast(0f) / 2f
        return Offset(
            x = offset.x.coerceIn(-maxOffsetX, maxOffsetX),
            y = offset.y.coerceIn(-maxOffsetY, maxOffsetY)
        )
    }

    /** 双击放大倍率（本地页与远端页同值）。 */
    const val DOUBLE_TAP_SCALE = 3f

    /** 双击判定「当前已放大」的阈值：大于它 = 再双击是缩小回原比例。 */
    const val DOUBLE_TAP_ZOOMED_THRESHOLD = 1.2f

    /**
     * r756：双击在「原比例 ↔ 放大倍率」之间切换。
     *
     * **入参必须是 Animatable 的实时值**（`animatedScale.targetValue`），不是组合期的
     * `animatedScale.value` 快照——`pointerInput` 的 key 不含缩放值时，lambda 只在首次组合
     * 捕获一次，放大后闭包里的缩放值仍是 1f，第二次双击又算出放大（用户报障：
     * 「双击能放大，然后就缩不回去了」）。
     */
    fun nextDoubleTapScale(
        currentScale: Float,
        minScale: Float = 1f,
        zoomScale: Float = DOUBLE_TAP_SCALE
    ): Float = if (currentScale > DOUBLE_TAP_ZOOMED_THRESHOLD) minScale else zoomScale

    /** 双击/松手后三个通道并发归位（缩放 1f、位移 0）。 */
    fun CoroutineScope.animateToOriginal(
        scale: Animatable<Float, *>,
        offsetX: Animatable<Float, *>,
        offsetY: Animatable<Float, *>
    ) {
        val spec = spring<Float>(dampingRatio = 0.8f, stiffness = 400f)
        launch { scale.animateTo(1f, spec) }
        launch { offsetX.animateTo(0f, spec) }
        launch { offsetY.animateTo(0f, spec) }
    }
}
