package com.liangqing.photos.app

// task: split-nassync-models

import com.liangqing.photos.nas.PathProbeReport
import com.liangqing.photos.sync.BacklogReport

/**
 * 连接状态。用户保存完连接设置后最想知道的是"到底通没通"，而不是"输入框里填了什么"。
 *
 * 用独立的轻量探测（共享根 → 逐级 PROPFIND 到照片目录）而不是等一次完整扫描：
 * 扫描要几百个请求，失败时也说不清是网络、账号还是共享名的问题。
 */
sealed interface ConnectionStatus {
    data object Unknown : ConnectionStatus
    data object Checking : ConnectionStatus

    /** @param path 探测到的最深一层目录（一般是照片备份根） */
    data class Ok(val path: String) : ConnectionStatus

    /** @param hint 根据失败层级给的一句话建议 */
    data class Failed(val reason: String, val hint: String?) : ConnectionStatus
}

/** 同步页「忙」的时候到底在忙什么：以前扫描/执行/重建/清理全显示「扫描中…」。 */
enum class SyncPhase { SCAN, EXECUTE, REBASE, CLEANUP, RELEASE }

sealed interface SyncUiState {
    data object Idle : SyncUiState
    data class Scanning(val phase: SyncPhase = SyncPhase.SCAN) : SyncUiState
    data class Planned(
        val preview: SyncPreview,
        val nasFiles: Int,
        val phoneFiles: Int,
        val backlog: BacklogReport,
        val probe: PathProbeReport? = null
    ) : SyncUiState

    data class Executed(val report: com.liangqing.photos.sync.ExecutionReport, val preview: SyncPreview) : SyncUiState

    /** §4.5.1 熔断恢复的结果：只写基线，两侧文件都没动。 */
    data class RebaseReported(val report: com.liangqing.photos.sync.ExecutionReport) : SyncUiState

    /** §4.8.3 一次性积压清理的结果。 */
    data class BacklogCleaned(val report: com.liangqing.photos.sync.ExecutionReport) : SyncUiState

    /** 出错时保留上一份预览，四份清单不至于整个消失。 */
    data class Failed(val message: String, val previous: Planned? = null) : SyncUiState
    data object MissingConfiguration : SyncUiState
}

/**
 * 一次「隔离」给界面的回执。
 *
 * r486（用户报障「选中图片、打开图片进行手势操作，都没法操作成功」）：
 * `cleanBacklog` 以前五条分支全部静默 return，界面既不报错也不提示；
 * 查看器上滑还会乐观地把该项从列表摘掉（文件其实没搬）——
 * 用户看到的就是「什么都没发生」，甚至「以为搬走了其实没搬」。
 * 现在一律回一句话，并且**只有真搬成功才给 keys**，界面绝不再提前摘除。
 */
sealed interface NasActionOutcome {
    val message: String

    /** 真正生效的身份键；被拒绝时为空集。 */
    val keys: Set<String>

    data class Done(override val message: String, override val keys: Set<String>) : NasActionOutcome

    data class Rejected(override val message: String) : NasActionOutcome {
        override val keys: Set<String> = emptySet()
    }
}
