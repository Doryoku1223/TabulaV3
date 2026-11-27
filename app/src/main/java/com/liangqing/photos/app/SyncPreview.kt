package com.liangqing.photos.app

import com.liangqing.photos.nas.NasScanReport
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.SyncAction
import com.liangqing.photos.sync.SyncPlan
import com.tabula.v3.R

/**
 * 预览闸门要展示的内容。做成纯函数，是为了让"用户在确认前看到什么"这件事可单测 ——
 * 它决定的是不可逆操作的授权依据，不该只在界面上拼字符串。
 */
data class SyncPreview(
    val phoneEntriesToTrash: Int,
    val nasItemsToQuarantine: Int,
    val nasPathsToMove: Int,
    val heldForBulkGate: Int,
    val unresolved: Int,
    val videos: Int,
    val movedOnly: Int,
    val newlyIndexed: Int,
    val tier: ConfirmationTier,
    val abort: AbortReason?,
    val scanProblems: List<String>,
    /** r647：父目录对不上、被保留在原处的 NAS 副本数（不当成动作，只给用户一句交代）。 */
    val nasCopiesHeldBack: Int = 0
) {
    val hasNothingToDo: Boolean
        get() = phoneEntriesToTrash == 0 && nasItemsToQuarantine == 0 && heldForBulkGate == 0

    /** 熔断或扫描不完整时，确认按钮必须不可用 —— 这是 UI 层唯一允许执行的地方。 */
    val canExecute: Boolean
        get() = abort == null && !hasNothingToDo

    /**
     * task: i18n-batch2 —— 改返回「资源键 + 参数」：本类是被引擎/VM 产出的纯数据，
     * 拿不到 Context，最终字符串由界面（同步预览卡）用
     * [NasScanReport.ReportText.resolve] 解析。纯 JVM 测试仍能直接钉住选了哪条键。
     */
    val headline: NasScanReport.ReportText
        get() = when {
            abort == AbortReason.INCOMPLETE_SCAN ->
                NasScanReport.ReportText.Res(R.string.sp_headline_incomplete)
            abort == AbortReason.SCALE_CIRCUIT_BREAKER ->
                NasScanReport.ReportText.Res(R.string.sp_headline_scale_breaker)
            abort == AbortReason.PHONE_SCALE_CIRCUIT_BREAKER ->
                NasScanReport.ReportText.Res(R.string.sp_headline_phone_breaker)
            hasNothingToDo -> NasScanReport.ReportText.Res(R.string.sp_headline_noop)
            else -> NasScanReport.ReportText.Res(
                R.string.sp_headline_actions,
                listOf(phoneEntriesToTrash, nasItemsToQuarantine, nasPathsToMove)
            )
        }
}

fun buildPreview(plan: SyncPlan, observed: ObservedState, scanProblems: List<String>): SyncPreview {
    val nasToPhone = plan.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>()
    val doomedUris = nasToPhone.flatMap { it.phoneUris }.toSet()
    val quarantineActions = plan.actions.filterIsInstance<SyncAction.MirrorPhoneDeletionToNas>()

    return SyncPreview(
        phoneEntriesToTrash = doomedUris.size,
        nasItemsToQuarantine = quarantineActions.size,
        nasPathsToMove = quarantineActions.sumOf { it.nasPaths.size },
        heldForBulkGate = plan.actions.count { it is SyncAction.HoldForBulkGate },
        unresolved = plan.actions.count { it is SyncAction.SkipUnresolved },
        videos = observed.phoneByIdentity.values.flatten().count { it.mediaType == MediaType.VIDEO && it.uri in doomedUris },
        movedOnly = plan.actions.count { it is SyncAction.RewriteNasPaths },
        newlyIndexed = plan.actions.count { it is SyncAction.IndexNewOnNas },
        tier = plan.tier,
        abort = plan.abort,
        scanProblems = scanProblems,
        nasCopiesHeldBack = plan.counts.nasCopiesHeldBack
    )
}
