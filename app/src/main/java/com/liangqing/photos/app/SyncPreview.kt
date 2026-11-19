package com.liangqing.photos.app

import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.SyncAction
import com.liangqing.photos.sync.SyncPlan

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

    val headline: String
        get() = when {
            abort == AbortReason.INCOMPLETE_SCAN -> "扫描不完整，本轮不执行任何删除"
            abort == AbortReason.SCALE_CIRCUIT_BREAKER ->
                "本轮消失量异常（疑似挂载丢失或媒体库重建），已拒绝执行。" +
                    "确认是自己手动清理的话，用下方「只重建基线」承认这些消失 —— 它不删任何东西"
            abort == AbortReason.PHONE_SCALE_CIRCUIT_BREAKER ->
                "手机上读到的条目比上次少得太离谱（权限被收回、媒体库正在重建都会这样），" +
                    "已拒绝把 NAS 上的副本当成「手机删了」去隔离。请确认相册权限仍开着，再重新扫描一次"
            hasNothingToDo -> "两端一致，无需操作"
            else -> "手机将扔 ${phoneEntriesToTrash} 项到回收站；NAS 将隔离 ${nasItemsToQuarantine} 项（${nasPathsToMove} 个副本）"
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
