package com.liangqing.photos.ui

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * r295：宫格/列表切换改「单图标」后的纯语义（用户 2026-11-08 22:1x 拍板）。
 *
 * 一枚按钮表示**当前模式**，点一下切到另一种；点击后给一句短暂提示，
 * 弥补「只看图标不容易发现还能切」。刻意不依赖 Compose / Android，纯 JVM 可测。
 *
 * task: i18n-tail-3：文案进资源，这里只给资源键，由调用点（MediaBrowser）解析。
 */
object ViewModeTogglePolicy {

    fun next(current: MediaViewMode): MediaViewMode =
        if (current == MediaViewMode.GRID) MediaViewMode.LIST else MediaViewMode.GRID

    /** 点击后提示的是**切换后的**模式，不是点击前的。 */
    @StringRes
    fun switchMessageRes(next: MediaViewMode): Int =
        if (next == MediaViewMode.GRID) R.string.vmt_switch_grid else R.string.vmt_switch_list

    /** 无障碍描述要说清「现在是什么 + 点了会变成什么」。 */
    @StringRes
    fun contentDescriptionRes(current: MediaViewMode): Int =
        if (current == MediaViewMode.GRID) R.string.vmt_desc_grid else R.string.vmt_desc_list
}
