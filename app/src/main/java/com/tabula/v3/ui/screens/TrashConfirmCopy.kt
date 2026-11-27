package com.tabula.v3.ui.screens

import android.content.Context
import androidx.annotation.StringRes
import com.tabula.v3.R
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
 *
 * task: i18n-tail-3：文案进资源。唯一调用方是 `RecycleBinScreen` 的 Composable，
 * 所以直接注入 Context 解析；去向与释放空间两句仍只有一份资源，三处正文共用。
 */
object TrashConfirmCopy {

    /** 去向说明：三处入口共用。 */
    @StringRes
    val destinationRes: Int = R.string.tcc_destination

    /** 释放空间的真相：移入系统最近删除并不释放空间。 */
    @StringRes
    val freeSpaceRes: Int = R.string.tcc_free_space

    /** 单张（查看器内「彻底删除」）的正文。 */
    fun singleBody(context: Context): String = buildString {
        append(context.getString(R.string.tcc_single_head))
        append("\n\n")
        append(context.getString(destinationRes))
        append("\n")
        append(context.getString(freeSpaceRes))
    }

    /** 批量（多选底栏「彻底删除」）的标题——带上项数，和旧全局层一致。 */
    fun batchTitle(context: Context, count: Int): String =
        context.getString(R.string.tcc_batch_title, count)

    /** 批量（多选底栏「彻底删除」）的正文。 */
    fun batchBody(context: Context, count: Int): String = buildString {
        append(context.getString(R.string.tcc_batch_head, count))
        append("\n\n")
        append(context.getString(destinationRes))
        append("\n")
        append(context.getString(freeSpaceRes))
    }

    /**
     * 清空回收站的正文：分相册明细（最多三行，含折叠行）夹在项数与去向之间，
     * 明细为空时不留空行。
     */
    fun clearBody(context: Context, images: List<ImageFile>): String = buildString {
        append(context.getString(R.string.tcc_clear_head, images.size))
        val breakdown = RecycleClearSummary.lines(context, images)
        if (breakdown.isNotEmpty()) {
            append("\n\n")
            append(breakdown.joinToString("\n"))
        }
        append("\n\n")
        append(context.getString(destinationRes))
        append("\n")
        append(context.getString(freeSpaceRes))
    }
}
