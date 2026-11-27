package com.liangqing.photos.app

// task: split-nassync-models

import androidx.annotation.StringRes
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

    /**
     * @param hint 调用方（ViewModel）已用 `ui()` 解析好的文案；纯策略函数填不了，走 [hintRes]。
     * @param hintRes task: i18n-pure —— 纯函数拿不到 Context，改为给资源键，UI 优先解析它。
     */
    data class Failed(
        val reason: String,
        val hint: String?,
        @StringRes val hintRes: Int? = null
    ) : ConnectionStatus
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
 * task: state-residue —— 批量隔离被「取消」且已有部分完成时，`state` 要落到的终态。
 *
 * 为什么必须有这一步：取消路径里协程已被取消，`cleanBacklog` 的收尾（`BacklogCleaned`）
 * 永远走不到；以前只清了 `cleanProgress` / `cleanPhase` / `cleanJob` 三件进度态，没动
 * `state` ⇒ 它一直停在 `Scanning(CLEANUP)`。后果是用户能直接撞到的：
 * - 再点「批量隔离」被入口的 `if (state is Scanning) reject(SCANNING)` 拒掉；
 * - `awaitScanSettled()` 永远等不到「非扫描」，挂到超时。
 *
 * 落点选「取消前那一页」而不是 `Idle`：`Planned` / `Executed` 承载着这次清理是**从哪来的**，
 * 抹成 `Idle` 会让预览页/结果页整块消失。清单本身由调用方先 `applyPartialClean` 收敛到
 * 真实剩量，这里只负责把载体换回去。
 *
 * 纯函数是有意为之：终态判断必须能被单测钉住（VM 内没有可注入的 client 缝，跑不到这条路径）。
 */
internal fun cancelledCleanTerminalState(
    previous: SyncUiState,
    remaining: com.liangqing.photos.sync.BacklogReport,
    cancelMessage: String
): SyncUiState = when (previous) {
    // 预览页：换成本轮真实剩量，仍停在预览页（用户可以直接重试）。
    is SyncUiState.Planned -> previous.copy(backlog = remaining)
    // 结果页没有 backlog 字段，原样保留即可：清单载体（proposed / stickyBacklog）已更新。
    is SyncUiState.Executed -> previous
    is SyncUiState.BacklogCleaned -> previous
    is SyncUiState.RebaseReported -> previous
    // 错误页：保留原来那条原因（用户还要看），只把「上一份预览」换成真实剩量。
    is SyncUiState.Failed ->
        SyncUiState.Failed(previous.message, previous.previous?.copy(backlog = remaining))
    // Idle / MissingConfiguration / 仍在 Scanning：没有可恢复的载体，给一条明确的取消回执，
    // 唯一不能做的就是留在 Scanning。
    SyncUiState.Idle, SyncUiState.MissingConfiguration, is SyncUiState.Scanning ->
        SyncUiState.Failed(cancelMessage, null)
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

// task: split-nassync-helpers —— 以下 UI 状态载体从 NasSyncViewModel 原位搬出，字段与默认值一字未改。

/**
 * r690（用户拍板）：牌堆上滑隔离的撤销窗口——记录最近一次「原路径→隔离路径」的 MOVE。
 * 撤销 = 反向 MOVE（隔离区 → 原位），不重扫、不动当前牌堆；下一次扫描自然恢复清单。
 * null = 没有待撤销的隔离（或已撤销/已过期）。
 */
data class LastNasQuarantine(val originPath: String, val quarantinePath: String)

/** 内容校验进度与结论计数。**分组按单份字节数做键**（快照分组本就按 size 唯一）。 */
data class DupVerifyState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val same: Int = 0,
    val differs: Int = 0,
    val unknown: Int = 0,
    val note: String? = null
)

/** 抽查进度与结论。文献口径与重复页的 r644 校验一致：抽样一致 / 内容不同 / 未知。 */
data class AlignmentAuditUi(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val same: Int = 0,
    val differs: Int = 0,
    val unknown: Int = 0,
    val suspects: List<com.liangqing.photos.sync.AlignmentAudit.Suspect> = emptyList(),
    val note: String? = null
)

data class CleanProgress(val done: Int, val total: Int)

/**
 * 牌堆里对一张 NAS 清单条目做处置。
 *
 * 返回值带 `ok`：**界面要据此回滚乐观移除** —— r663 用户报障「上滑了照片，照片还在」
 * 的根因之一就是处置被拒后界面没有任何还原/反馈。这里把「成功」与「拒绝」分成结构化结果，
 * 文案仍然由界面直接展示。
 *
 * **按来源分派**（见 DeckDisposal）：NAS 独有/大小不同 → 把 NAS 那份移进隔离区；
 * 手机独有 → 移入系统回收站；隔离区 → **放回原位**（永不做永久删除）。
 *
 * @param quarantined task: i18n-18 —— 这条成功回执是「NAS 那份已移入隔离区」。
 *   为什么要显式标：回执类型过去靠文案里的「移入隔离区」四个字反推（NasReceiptPolicy.fromLegacyText），
 *   文案进了资源后英文里没有这四个字，就会退化成 OTHER —— 6s 停留和「撤销」入口一起消失。
 *   带默认值，既有构造点一字不用改。
 */
data class DeckDisposeOutcome(
    val ok: Boolean,
    val message: String,
    val quarantined: Boolean = false
)

/** r487：失效条目核对进度（按父目录 PROPFIND，不是逐文件请求）。 */
data class PruneProgress(val running: Boolean = false, val done: Int = 0, val total: Int = 0)

/**
 * r196 内容探针的抽样自检状态。
 *
 * 为什么先抽样而不是全量：命名规则判不出的 jpg/jpeg 实测有 18783 项，全量就是 1.8 万次
 * Range 下载，而收益未知 —— 命中率出来才值得开"浏览到哪测到哪"。
 * 只读：一个字节都不往 NAS 写。
 */
data class TailProbeState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val hits: Int = 0,
    val failed: Int = 0,
    val note: String? = null
)
