package com.liangqing.photos.ui

/**
 * r295：宫格/列表切换改「单图标」后的纯语义（用户 2026-11-08 22:1x 拍板）。
 *
 * 一枚按钮表示**当前模式**，点一下切到另一种；点击后给一句短暂提示，
 * 弥补「只看图标不容易发现还能切」。刻意不依赖 Compose / Android，纯 JVM 可测。
 */
object ViewModeTogglePolicy {

    fun next(current: MediaViewMode): MediaViewMode =
        if (current == MediaViewMode.GRID) MediaViewMode.LIST else MediaViewMode.GRID

    /** 点击后提示的是**切换后的**模式，不是点击前的。 */
    fun switchMessage(next: MediaViewMode): String =
        if (next == MediaViewMode.GRID) "已切到宫格" else "已切到列表"

    /** 无障碍描述要说清「现在是什么 + 点了会变成什么」。 */
    fun contentDescription(current: MediaViewMode): String =
        if (current == MediaViewMode.GRID) "当前宫格，点按切换到列表" else "当前列表，点按切换到宫格"
}
