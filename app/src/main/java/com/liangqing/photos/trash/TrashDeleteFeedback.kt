package com.liangqing.photos.trash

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

    fun toastMessageOrNull(success: Boolean, pendingCount: Int): String? =
        if (success) null else "删除未完成，${pendingCount} 项仍留在回收站"
}
