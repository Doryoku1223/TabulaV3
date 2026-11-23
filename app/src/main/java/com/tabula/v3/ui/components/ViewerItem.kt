package com.tabula.v3.ui.components

import com.tabula.v3.data.model.ImageFile

/**
 * r745：查看器的**唯一条目模型**。
 *
 * ## 为什么要有它
 * 以前 `SwipeableViewerState` 是 `images: List<ImageFile>` 与 `remoteItems: List<RemoteViewerEntry>`
 * 二选一，而且每个动作都成对提供两套回调：
 * `onShare`/`onShareEntry`、`onDeleteImage`/`onDeleteEntry`、`onClassifyImage`/`onClassifyEntry`。
 * 代价是「换数据源时两条都要接」—— r735 只接了渲染路径、漏了手势管线，r736 手势全失效；
 * r202 的提示条也栽过同一个坑（只看本机回调，手机独有清单一条提示都画不出来）。
 *
 * 现在只有一条 `items` + 一套回调，条目自己说明数据从哪来：
 * - [Local]：本机 MediaStore 行，走本地渲染器（HDR / 实况 / 视频 / 收藏都长在这条路上）。
 * - [Remote]：远端条目，走远端渲染器（URL + 鉴权；`localUri` 有值时本地解码，不走网络）。
 *
 * ⚠️ 渲染器仍然是两个（本地页 600+ 行、远端页 400 行），这里合的是**接口**。
 * 合渲染器是另一件事：要把 HDR 对比、实况播放、视频控制栏搬到统一模型上，风险高、必须设备回归。
 */
sealed interface ViewerItem {
    /** Pager 的 key 与信息面板的 remember 用它。 */
    val key: String

    val displayName: String

    val isVideo: Boolean

    /** 本机 MediaStore 行（手机图集 / 牌堆 / 搜索 / 回收站 / 手机独有）。 */
    data class Local(val image: ImageFile) : ViewerItem {
        override val key: String get() = image.key
        override val displayName: String get() = image.displayName
        override val isVideo: Boolean get() = image.isVideo
    }

    /** 远端条目（NAS 四清单 / 隔离区 / 重复页 / NAS 牌堆 / 大小不同）。 */
    data class Remote(val entry: RemoteViewerEntry) : ViewerItem {
        override val key: String get() = entry.key
        override val displayName: String get() = entry.displayName
        override val isVideo: Boolean get() = entry.isViewerVideo()
    }
}

/** 本机行；远端项返回 null。 */
val ViewerItem.imageOrNull: ImageFile?
    get() = (this as? ViewerItem.Local)?.image

/** 远端条目；本机项返回 null。 */
val ViewerItem.entryOrNull: RemoteViewerEntry?
    get() = (this as? ViewerItem.Remote)?.entry

/** 本机行 → 查看器条目（调用点只写一行，不用再记两种类型）。 */
fun ImageFile.asViewerItem(): ViewerItem = ViewerItem.Local(this)

/** 远端条目 → 查看器条目。 */
fun RemoteViewerEntry.asViewerItem(): ViewerItem = ViewerItem.Remote(this)
