package com.liangqing.photos.deck

import com.tabula.v3.data.model.ImageFile

/**
 * r657（用户：「NAS 牌堆要做到和手机照片牌堆共用一套，合并成一套数据模型」）：
 * 牌堆里的一张，可能是本机的，也可能是 NAS 清单里的 —— **同一套模型**。
 *
 * 以前是两套：手机牌堆吃 `List<ImageFile>`（MediaStore 行），NAS 牌堆吃 `List<DeckMedia>`
 * 且自己手写了一套卡片堆叠 + `detectDragGestures`；两边的跟手位移、回弹弹簧、阈值、
 * 三层占位几何各写一份，改一边另一边不会跟着变。
 *
 * 现在 `SwipeableCardStack` 只认 `DeckItem`：
 * - 手势 / 动画 / 三层叠放几何 / 点击进查看器 —— **一份实现**；
 * - 卡片外观按来源分派（[Local] → `ImageCard`，[Nas] → `NasDeckCard`，两者同一套圆角/阴影/元数据排版）；
 * - 上滑语义仍由 [DeckSource] / [DeckDisposal] 决定，本机那张的行为逐字节不变。
 *
 * 刻意**不**做成「给 `ImageFile` 加远端字段」：`uri`/`id`/`bucketDisplayName` 是本机
 * MediaStore 行的含义，硬塞远端条目会让这些字段每一处用法都要重新想一遍。
 */
sealed interface DeckItem {

    /** 解码 / 缓存 / 动画用的稳定键。本机 = `ImageFile.key`，NAS = `DeckMedia.key`。 */
    val key: String

    val displayName: String

    val isVideo: Boolean

    /** 本机那张的 MediaStore 行；NAS 条目为 null（凡是本机专属能力都靠它判断）。 */
    val localImage: ImageFile? get() = null

    /**
     * r659：这张的时间（毫秒）。统一牌堆的「顶部显示 = 日期」与查看器信息面板都用它，
     * 两种来源给出同一个含义 —— 本机取 `DATE_TAKEN`（缺了退回修改时间），NAS 取清单里的修改时间。
     */
    val timeMillis: Long? get() = null

    /** 这张的字节数（未知为 null）。本机取 MediaStore 的 SIZE，NAS 取清单里的 size。 */
    val sizeBytes: Long? get() = null

    /** 本机相册里的照片（原有整理流程）。 */
    data class Local(val image: ImageFile) : DeckItem {
        override val key: String get() = image.key
        override val displayName: String get() = image.displayName
        override val isVideo: Boolean get() = image.isVideo
        override val localImage: ImageFile get() = image
        override val timeMillis: Long get() = image.dateTaken ?: image.dateModified
        override val sizeBytes: Long get() = image.size
    }

    /** NAS 清单里的条目（独有 / 手机独有 / 大小不同 / 隔离区）。 */
    data class Nas(val media: DeckMedia) : DeckItem {
        override val key: String get() = media.key
        override val displayName: String get() = media.displayName
        override val isVideo: Boolean get() = media.isVideo
        override val timeMillis: Long? get() = media.timeMillis
        override val sizeBytes: Long? get() = media.sizeBytes
    }
}
