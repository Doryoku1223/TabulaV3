package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile

/** 相册宫格里的一格：照片本身，或一个时间分组标题（r179 任务F）。 */
sealed interface GalleryCell {
    data class Tile(val image: ImageFile) : GalleryCell
    data class Header(val label: String, val count: Int) : GalleryCell
}

/**
 * 相册宫格「按天 / 按月 / 按年」分组的排布规则（对标系统相册，纯函数，RecycleGrouping 同款思路）。
 *
 * · 分组键取 [ImageFile.dateTaken]（真实拍摄时间），为空退回 [ImageFile.dateModified] ——
 *   与卡片上显示的时间同一来源，不会出现"卡片写着 11 月、标题却是 10 月"。
 * · 输入序列已按当前排序排好（调用方 sortImages 的产物），这里**不重排**，只按相遇顺序切组 ——
 *   组顺序永远与照片顺序一致，翻页/查看器的批次也不受影响。
 * · [Period.NONE] 原样返回 Tile 序列（不加标题）。
 */
object GalleryGrouping {

    enum class Period(val label: String) {
        NONE("无"), DAY("按天"), MONTH("按月"), YEAR("按年")
    }

    fun cells(images: List<ImageFile>, period: Period): List<GalleryCell> {
        if (period == Period.NONE) return images.map { GalleryCell.Tile(it) }
        val out = mutableListOf<GalleryCell>()
        var currentLabel: String? = null
        val buffer = mutableListOf<GalleryCell.Tile>()
        fun flush() {
            if (currentLabel != null && buffer.isNotEmpty()) {
                // 标题在组前：先 Header 再该组的 Tile
                out.add(GalleryCell.Header(currentLabel!!, buffer.size))
                out.addAll(buffer)
                buffer.clear()
            }
        }
        for (image in images) {
            val label = labelOf(image, period)
            if (label != currentLabel) {
                flush()
                currentLabel = label
            }
            buffer.add(GalleryCell.Tile(image))
        }
        flush()
        return out
    }

    /** 分组标题：天 = 2026-11-04，月 = 2026年11月，年 = 2026年。 */
    fun labelOf(image: ImageFile, period: Period): String {
        val millis = image.dateTaken ?: image.dateModified
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return when (period) {
            Period.DAY -> "%04d-%02d-%02d".format(y, m, d)
            Period.MONTH -> "%d年%d月".format(y, m)
            Period.YEAR -> "%d年".format(y)
            Period.NONE -> ""
        }
    }
}
