package com.tabula.v3.ui.components

import kotlin.math.abs

/**
 * r202：查看器垂直处置手势的纯判定。
 *
 * 抽出来是为了让「本机页 / 远端页分别有哪些动作」这类最容易写错的条件可以单测：
 * r201 之前的提示条只看本机回调，导致手机独有清单（走 remoteItems）手势能触发却一条提示都没有。
 * 组件只负责把这些数字翻译成动画与回调，不在这里碰 Android / Compose。
 */
object ViewerSwipePolicy {

    /** 触发处置的垂直位移阈值（px），与 r179 手势保持一致。 */
    const val THRESHOLD_PX = 180f

    private const val DRAG_DAMPING = 0.35f
    private const val DELETE_FLING_RATIO = 0.75f
    private const val CLASSIFY_FLING_RATIO = 0.45f
    private const val MAX_DRAG_SCALE_LOSS = 0.08f

    /** 当前页有没有「上滑删除」：本机页看 ImageFile 回调，远端页看 RemoteViewerEntry 回调。 */
    fun canDelete(isRemotePage: Boolean, hasLocalDelete: Boolean, hasRemoteDelete: Boolean): Boolean =
        if (isRemotePage) hasRemoteDelete else hasLocalDelete

    /** 当前页有没有「下滑归类」，同上分本机 / 远端两条管线。 */
    fun canClassify(isRemotePage: Boolean, hasLocalClassify: Boolean, hasRemoteClassify: Boolean): Boolean =
        if (isRemotePage) hasRemoteClassify else hasLocalClassify

    /** 拖动跟手位移：带阻尼，图片跟着手指走但不完全跑出屏。 */
    fun dragOffset(totalY: Float): Float = totalY * DRAG_DAMPING

    /** 拖动时轻微缩放的靶值，拖得越远越小，最多缩 8%。 */
    fun dragScale(totalY: Float): Float =
        1f - (abs(totalY) / THRESHOLD_PX).coerceIn(0f, 1f) * MAX_DRAG_SCALE_LOSS

    /** 松手后的飞出位移：上滑删除往上飞得远，下滑归类往下让位一点（还要弹选图集窗）。 */
    fun flingOffset(containerHeightPx: Float, isDelete: Boolean): Float =
        if (isDelete) -containerHeightPx * DELETE_FLING_RATIO else containerHeightPx * CLASSIFY_FLING_RATIO

    /** 过阈值且垂直主导才真的处置；横向翻页不该被误判成删除。 */
    fun shouldAct(totalY: Float, totalX: Float): Boolean =
        abs(totalY) > THRESHOLD_PX && abs(totalY) > abs(totalX) * 1.2f

    /**
     * r304：查看器的初始页。
     *
     * 以前调用方自己写 `initialIndex.coerceIn(0, totalCount - 1)`，`totalCount = 0` 时
     * 变成 `coerceIn(0, -1)` —— Kotlin 的空区间会直接抛 `IllegalArgumentException`。
     * 远端页在查看器里把**最后一项**隔离/忽略/删除掉之后列表就会变空，这条路径不再是理论问题。
     */
    fun initialPage(index: Int, total: Int): Int =
        if (total <= 0) 0 else index.coerceIn(0, total - 1)
}
