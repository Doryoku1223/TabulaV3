package com.liangqing.photos.sync

import androidx.annotation.StringRes
import com.tabula.v3.R

sealed interface SyncAction {

    data class MirrorNasDeletionToPhone(val identity: Identity, val phoneUris: List<String>) : SyncAction

    data class MirrorPhoneDeletionToNas(
        val identity: Identity,
        val nasPaths: List<String>,
        val source: DeletionSource
    ) : SyncAction

    data class RewriteNasPaths(
        val identity: Identity,
        val oldPaths: Set<String>,
        val newPaths: Set<String>
    ) : SyncAction

    data class IndexNewOnNas(val identity: Identity, val paths: Set<String>) : SyncAction

    data class SkipUnresolved(val identity: Identity, val reason: UnresolvedReason) : SyncAction

    data class HoldForBulkGate(val identity: Identity, val nasPaths: List<String>) : SyncAction

    /**
     * §4.8.3 的一次性积压清理。刻意与 [MirrorPhoneDeletionToNas] 分成两种类型：
     * 前者是"承认历史"，后者是"执行本轮观测到的手机删除"，两者混用会让一次积压清理
     * 顺手去兑现账本里的镜像承诺，破坏力完全不同。
     */
    data class QuarantineBacklog(val identity: Identity, val nasPaths: List<String>) : SyncAction
}

enum class UnresolvedReason {
    NO_PHONE_URI,
    NOT_LOCAL_ENTITY,
    ALREADY_TRASHED
}

enum class ConfirmationTier {
    NONE,
    SINGLE,
    DOUBLE,
    BLOCKED_BY_BULK_GATE
}

enum class AbortReason {
    INCOMPLETE_SCAN,
    SCALE_CIRCUIT_BREAKER,

    /**
     * 手机侧读空/骤减（r168）。相册权限被撤、MediaStore 抽风、query 返回 null 游标都会造成
     * "这一轮手机上什么都没有" —— 引擎若照直算差集，就把 NAS 上每一份副本当成"手机删了"，
     * 于是一次性隔离几千项。方向与 SCALE_CIRCUIT_BREAKER 相反，所以单独一个原因：
     * 它的出口是"修好手机侧再重扫"，不是"重建基线"。
     */
    PHONE_SCALE_CIRCUIT_BREAKER
}

/**
 * §4.5 承诺的「逐项过目并显式授权」在 r170 落地：规模熔断后，用户可以逐项看过这批
 * "疑似消失"，只对**自己勾中的**身份放行。方向跟着这次熔断的成因走，避免把手机侧读空
 * 当成 NAS 删除去删手机原件。
 */
enum class ReleaseDirection {
    /** 基线有 NAS 副本、本轮 NAS 上没有 → 放行后把手机原件移入回收站。 */
    NAS_DELETED_MIRROR_TO_PHONE,

    /** 基线有手机条目、本轮手机上没有且 NAS 上还有副本 → 放行后把 NAS 副本移入隔离区。 */
    PHONE_DELETED_QUARANTINE_ON_NAS
}

data class ReleaseCandidate(
    val identity: Identity,
    val direction: ReleaseDirection,
    val nasPaths: List<String>,
    /** 该身份本轮还能读到的手机 URI；空 = 放行时只能得到 SkipUnresolved。 */
    val phoneUris: List<String>
) {
    /**
     * task: i18n-batch2 —— 改带资源键：本类是被引擎产出的纯数据，拿不到 Context，
     * 最终字符串由界面（放行候选列表）解析。
     */
    @get:StringRes
    val reasonRes: Int
        get() = when (direction) {
            ReleaseDirection.NAS_DELETED_MIRROR_TO_PHONE -> R.string.nas_sync_release_reason_nas_gone
            ReleaseDirection.PHONE_DELETED_QUARANTINE_ON_NAS -> R.string.nas_sync_release_reason_phone_gone
        }
}

/**
 * REBASE_ONLY 表示这一轮的唯一目的是把「NAS 上已消失」承认进基线，零删除。
 * 它只能由用户显式点击经 `SyncPlanner.planRebase` 产生，普通 `plan` 永远是 NORMAL，
 * 否则规模熔断就形同虚设。见 §4.5.1。
 */
enum class PlanMode {
    NORMAL,
    REBASE_ONLY,

    /** §4.8.3 的一次性积压清理：只 MOVE NAS 文件，不碰手机、不兑现账本。 */
    BACKLOG_CLEANUP
}

data class PlanCounts(
    val nasDeletedMirrorable: Int,
    val nasDeletedSkipped: Int,
    val phoneDeletedCullSession: Int,
    val phoneDeletedGallery: Int,
    val phoneDeletedHeld: Int,
    val moved: Int,
    val newOnNas: Int,
    val videos: Int,
    val backlog: Int = 0,
    /**
     * r647：本该搬进隔离区、但因父目录对不上而被**保留在原处**的 NAS 副本数
     * （[NasCopyScope] 的弱校验：同名同大小可能不是同一张）。
     */
    val nasCopiesHeldBack: Int = 0
) {
    companion object {
        val ZERO = PlanCounts(0, 0, 0, 0, 0, 0, 0, 0)
    }
}

data class SyncPlan(
    val actions: List<SyncAction>,
    val counts: PlanCounts,
    val tier: ConfirmationTier,
    val abort: AbortReason?,
    val mode: PlanMode = PlanMode.NORMAL
)
