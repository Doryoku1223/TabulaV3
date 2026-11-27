package com.liangqing.photos.trash

import android.content.Context
import com.tabula.v3.R

/**
 * 回收站「彻底删除」结束后要不要弹提示。
 *
 * r175 用户报障：删除成功后屏幕下方会浮一条黄色长条（MIUI 的 Toast），
 * 内容是「刚删 N 项（移入系统最近删除）：系统最近删除 X → Y；★ 没有进…」，
 * 这是开发自检结论，普通用户用不上，LENGTH_LONG 还长期占着底部 —— 删掉。
 *
 * 契约定在这里：**成功一律静默**（条目从回收站列表消失本身就是反馈），
 * **失败必须说清楚**（否则用户会以为删掉了，实际还留在回收站）。
 *
 * 注意区分「给用户看的提示」和「诊断数据」：`SystemTrashCheck.lastAttempt`
 * 仍照常写入，CrashLog 的「诊断信息」导出要读它，只是不再弹到屏幕上。
 */
object TrashDeleteFeedback {

    /**
     * task: i18n-pure —— r916 起文案走资源（`trash_delete_incomplete`）。
     *
     * 动机不只是 i18n 计数：原来这句是硬编码中文，**英文环境下这条错误提示也是中文**，
     * 而它是「删除失败」的唯一反馈 —— 英文用户会看到一句完全看不懂的话。
     */
    fun toastMessageOrNull(context: Context, success: Boolean, pendingCount: Int): String? =
        if (success) null else context.getString(R.string.trash_delete_incomplete, pendingCount)
}
