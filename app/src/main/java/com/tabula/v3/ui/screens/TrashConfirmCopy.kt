package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile

/**
 * 回收站「彻底删除 / 清空」的确认文案（r301 简化后的唯一真相源）。
 *
 * 改造前是三层串联：页面 `TabulaDialog` → 全局「去向」`AlertDialog` → 系统框。
 * 中间那层只重复了一遍去向，却要多点一次；但它是**唯一**写着「要真正释放空间还得
 * 去系统里再删一次」的地方，所以砍层之前先把这句话和去向一起收进这里。
 *
 * 三处入口（单张 / 批量 / 清空）共用同一份去向与释放空间文案，避免下次改文案又漂开。
 * 清空仍保留 r147 的分相册明细（[RecycleClearSummary]），那是唯一说清「丢了什么」的地方。
 */
object TrashConfirmCopy {

    /** 去向说明：三处入口共用。 */
    const val DESTINATION = "照片会进系统相册的「最近删除」，30 天内还能找回。"

    /** 释放空间的真相：移入系统最近删除并不释放空间。 */
    const val FREE_SPACE = "要真正释放空间，之后还要在系统相册的「最近删除」里再删一次。"

    /** 单张（查看器内「彻底删除」）的正文。 */
    fun singleBody(): String = buildString {
        append("要允许两清把这张照片移入系统相册的「最近删除」吗？")
        append("\n\n")
        append(DESTINATION)
        append("\n")
        append(FREE_SPACE)
    }

    /** 批量（多选底栏「彻底删除」）的标题——带上项数，和旧全局层一致。 */
    fun batchTitle(count: Int): String = "移入系统最近删除（$count 项）"

    /** 批量（多选底栏「彻底删除」）的正文。 */
    fun batchBody(count: Int): String = buildString {
        append("把选中的这 $count 项移入系统相册的「最近删除」？")
        append("\n\n")
        append(DESTINATION)
        append("\n")
        append(FREE_SPACE)
    }

    /**
     * 清空回收站的正文：分相册明细（最多三行，含折叠行）夹在项数与去向之间，
     * 明细为空时不留空行。
     */
    fun clearBody(images: List<ImageFile>): String = buildString {
        append("把回收站里这 ${images.size} 项移入系统相册的「最近删除」？")
        val breakdown = RecycleClearSummary.lines(images)
        if (breakdown.isNotEmpty()) {
            append("\n\n")
            append(breakdown.joinToString("\n"))
        }
        append("\n\n")
        append(DESTINATION)
        append("\n")
        append(FREE_SPACE)
    }
}
