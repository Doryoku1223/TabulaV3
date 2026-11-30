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

    /**
     * r757（用户报障）：上滑提示胶囊（「松手移入回收站 / 松手移入隔离区」）的顶部留白（dp）。
     *
     * 顶部页码条占位 = `statusBarsPadding` + 上下各 12dp padding + 正文一行（≈20dp）≈ **44dp**；
     * 胶囊原先只躲到 statusBar + 24dp，正好压住页码条下沿（用户：「把页码条遮挡了一小部分」）。
     * 56dp = 44dp 页码条 + 12dp 呼吸位。牌堆 / 图库四清单 / 隔离区 / 重复页共用这一处。
     */
    const val HINT_TOP_PADDING_DP = 56

    /** 视为「未缩放」的倍率上限：超过它就交给单指拖动看细节，垂直处置手势让路。 */
    const val ZOOM_IDLE_THRESHOLD = 1.05f

    private const val DRAG_DAMPING = 0.35f
    private const val DELETE_FLING_RATIO = 0.75f
    private const val CLASSIFY_FLING_RATIO = 0.45f
    private const val MAX_DRAG_SCALE_LOSS = 0.08f

    // r745：canDelete / canClassify 已删除 —— 查看器合并成一条条目列表 + 一套回调之后，
    // 「当前页有没有这个动作」就是「回调传了没有」，不再按本机/远端分叉。
    // 那两个函数正是 r201（提示条漏远端回调）与 r735/r736（换数据源漏接手势）的病灶。

    /**
     * 垂直处置手势（上滑删除 / 下滑归类）能不能注册。
     *
     * r480 的教训：底栏浮层（详情抽屉、r870 的「图里的文字」）只是**画在照片上**的普通
     * Column，它们不消费拖动 ⇒ 祖先那条 `PointerEventPass.Initial` 的手势照样收到每一个
     * move（Initial 在祖先侧先跑，子节点 Main pass 的消费根本轮不到），累计位移过阈值就
     * 处置。抽屉那次表现为「详情里下滑变成整理照片」，文字浮层这次更糟：**在文字上滑动
     * 会把照片上滑删掉**。所以只要有浮层盖在照片上，这条手势就必须整体不注册 —— 判断放
     * 在这里是为了能纯 JVM 单测（组件侧只做翻译，不自己编条件）。
     */
    fun verticalGestureEnabled(
        readyForDismiss: Boolean,
        currentZoom: Float,
        isDisposing: Boolean,
        overlaySheetOpen: Boolean,
        hasDisposalAction: Boolean,
    ): Boolean = readyForDismiss &&
        currentZoom <= ZOOM_IDLE_THRESHOLD &&
        !isDisposing &&
        !overlaySheetOpen &&
        hasDisposalAction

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
