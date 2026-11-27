package com.liangqing.photos.sync

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * r200 ⑥ 执行层断点（只存身份键，不存计划）。
 *
 * 为什么不序列化 `SyncPlan`：里面挂着 `NasClient`、路径对象等不可持久化引用，
 * 而且中途退出到下次打开之间 NAS 状态可能已经变了 —— 拿着旧计划继续反而危险。
 * 所以续的做法是：**重新扫描**生成新计划，再把已完成的身份键从动作里摘掉。
 * 「默认不动」：断点只是给界面看的提示，用户不点「继续上次」就完全不生效。
 */
data class ExecutionCheckpoint(
    val total: Int = 0,
    val completedKeys: Set<String> = emptySet(),
    val atMillis: Long = 0L
)

object ExecutionCheckpointPolicy {

    /** 隔夜的进度不拿来今天续：让它自然过期，下次执行重新记一份。 */
    const val TTL_MILLIS: Long = 24L * 60 * 60 * 1000

    fun isExpired(checkpoint: ExecutionCheckpoint, nowMillis: Long): Boolean =
        checkpoint.atMillis <= 0L || nowMillis - checkpoint.atMillis > TTL_MILLIS

    /** 只有「做了一部分」才值得提示；全做完或一项没做都不弹。 */
    fun shouldOffer(checkpoint: ExecutionCheckpoint, nowMillis: Long): Boolean =
        checkpoint.total > 0 &&
            checkpoint.completedKeys.isNotEmpty() &&
            checkpoint.completedKeys.size < checkpoint.total &&
            !isExpired(checkpoint, nowMillis)

    fun remaining(checkpoint: ExecutionCheckpoint, allKeys: List<String>): List<String> =
        allKeys.filterNot { it in checkpoint.completedKeys }

    /**
     * task: i18n-batch2 —— 一段待显示文案 = 资源键 + 参数。
     * 本对象是纯函数（JVM 可测、不碰 Context），最终字符串由界面（NAS 同步页）解析。
     */
    data class Label(@StringRes val resId: Int, val args: List<Int> = emptyList())

    /** 报真实兑现数，不把请求总数当成功数（r173 的教训）。 */
    fun progressLabel(checkpoint: ExecutionCheckpoint): Label =
        Label(R.string.nas_sync_resume_progress, listOf(checkpoint.completedKeys.size, checkpoint.total))
}
