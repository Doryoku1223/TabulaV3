package com.tabula.v3.data.model

import kotlin.math.abs

/**
 * r244：上下双窗「共享缩放 / 共享视口」的纯规则层。
 *
 * 用户 2026-11-06 拍板：把 r242 的固定框同步卷动换成上下双窗，
 * 两窗共用同一份 scale / pan / 缩放中心 —— 任一窗放大、缩小、平移或点一下定位，
 * 另一窗跟着动，方便对齐比对细节。
 *
 * 手势冲突按拍板处理：**1×（未放大）时上滑仍是删除**（绿条 + 撤销条），
 * 一旦 scale > 1，单指只做平移，绝不误删。放大后单指落在哪个窗就删不了，
 * 要删除先复位（双击或「复位」）。
 */
object PairZoomPolicy {

    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f

    /** 1× 状态下上滑删除的阈值，与 r202 图库查看器保持一致。 */
    const val DELETE_THRESHOLD_PX = 180f

    /** r246：1× 水平切组的阈值——比删除（180px）轻，滑起来不用到底。 */
    const val SWITCH_THRESHOLD_PX = 90f

    /** 位移小于这个算 tap（点击定位），不算拖动。 */
    const val TAP_SLOP_PX = 10f

    const val DOUBLE_TAP_MS = 300L

    private const val VERTICAL_DOMINANCE = 1.2f

    fun clampScale(scale: Float): Float =
        if (scale.isNaN()) MIN_SCALE else scale.coerceIn(MIN_SCALE, MAX_SCALE)

    fun isZoomed(scale: Float): Boolean = clampScale(scale) > MIN_SCALE + 0.01f

    /** 放大后内容超出窗口的部分，一半就是单方向最大可平移量。 */
    fun maxPan(scale: Float, viewportPx: Float): Float =
        ((clampScale(scale) - 1f) * viewportPx.coerceAtLeast(0f) / 2f).coerceAtLeast(0f)

    fun clampPan(pan: Float, scale: Float, viewportPx: Float): Float {
        if (pan.isNaN()) return 0f
        val limit = maxPan(scale, viewportPx)
        return pan.coerceIn(-limit, limit)
    }

    /** 点击定位：把窗口内的落点换成归一化中心，两个窗口共用同一个值。 */
    fun centerFromTap(
        tapX: Float,
        tapY: Float,
        widthPx: Float,
        heightPx: Float
    ): Pair<Float, Float> {
        if (widthPx <= 0f || heightPx <= 0f) return 0.5f to 0.5f
        return (tapX / widthPx).coerceIn(0f, 1f) to (tapY / heightPx).coerceIn(0f, 1f)
    }

    /** 点一下放大一档；到 4× 后回到 1×，避免点不动。 */
    fun tapStep(scale: Float): Float {
        val next = clampScale(scale) + 1f
        return if (next > MAX_SCALE) MIN_SCALE else clampScale(next)
    }

    /** 双指捏合：按两指距离的比例累乘。 */
    fun pinchScale(scale: Float, distanceRatio: Float): Float {
        if (distanceRatio.isNaN() || distanceRatio <= 0f) return clampScale(scale)
        return clampScale(scale * distanceRatio)
    }

    /** 只有「未放大 + 上滑超过阈值 + 垂直主导」才触发删除。 */
    fun shouldDeleteOnSwipe(zoomed: Boolean, dragY: Float, dragX: Float): Boolean =
        !zoomed &&
            dragY < -DELETE_THRESHOLD_PX &&
            abs(dragY) > abs(dragX) * VERTICAL_DOMINANCE

    /**
     * r247：1× 下水平主导且超过切换阈值 → -1（上一组）/ +1（下一组）/ 0（不切换）。
     * 放大后水平拖动是平移，绝不切组；阈值低于删除（180px），切组要轻快。
     */
    fun horizontalSwitch(zoomed: Boolean, dragX: Float, dragY: Float): Int {
        if (zoomed) return 0
        if (abs(dragX) < SWITCH_THRESHOLD_PX) return 0
        if (abs(dragX) <= abs(dragY)) return 0
        return if (dragX < 0f) 1 else -1
    }
}
