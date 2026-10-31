package com.liangqing.photos.ui

/**
 * 拖选到边缘时自动滚动。
 *
 * 手指停在屏幕上下边缘不动，这里按"离边缘多近"给一个滚动速度；越靠边越快。
 * 不做这件事的话，两万多项的清单只能"滚一屏、拖一批"，手指一离开边缘就停 ——
 * 而手指停在边缘恰恰是最自然的操作。
 *
 * 抽成纯函数是为了能钉住：中间必须是 0（否则正常拖动时整页会自己滑），
 * 上边缘给负值、下边缘给正值，且不超过上限。
 */
object DragAutoScroll {

    fun speedFor(y: Float, viewportHeight: Float, edgePx: Float, maxPx: Float): Float {
        if (viewportHeight <= 0f || edgePx <= 0f || maxPx <= 0f) return 0f
        val speed = when {
            y < edgePx -> -maxPx * ((edgePx - y) / edgePx)
            y > viewportHeight - edgePx -> maxPx * ((y - (viewportHeight - edgePx)) / edgePx)
            else -> 0f
        }
        return speed.coerceIn(-maxPx, maxPx)
    }
}
