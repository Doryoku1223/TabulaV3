package com.liangqing.photos.sync

object SyncPlanner {

    fun plan(baseline: SyncBaseline, observed: ObservedState, policy: SyncPolicy): SyncPlan {
        if (!observed.scanRun.complete) {
            return aborted(AbortReason.INCOMPLETE_SCAN)
        }

        val nasDeleted = baseline.nasPathsByIdentity.keys - observed.nasPathsByIdentity.keys
        if (policy.nasDelete == NasDeletePolicy.MIRROR &&
            nasDeleted.isNotEmpty() &&
            nasDeleted.size >= scaleThreshold(baseline, policy)
        ) {
            return aborted(AbortReason.SCALE_CIRCUIT_BREAKER)
        }

        val actions = mutableListOf<SyncAction>()
        // r647：因父目录对不上而被保留在原处的 NAS 副本（[NasCopyScope]）。只计数给界面看。
        val heldBackCopies = mutableListOf<String>()

        baseline.nasPathsByIdentity.keys.sortedBy { it.key }.forEach { identity ->
            val oldPaths = baseline.nasPathsByIdentity.getValue(identity)
            val newPaths = observed.nasPathsByIdentity[identity]
            when {
                newPaths == null ->
                    if (policy.nasDelete == NasDeletePolicy.MIRROR) actions += mirrorNasDeletion(identity, observed)

                newPaths != oldPaths ->
                    actions += SyncAction.RewriteNasPaths(identity, oldPaths, newPaths)
            }
        }

        (observed.nasPathsByIdentity.keys - baseline.nasPathsByIdentity.keys)
            .sortedBy { it.key }
            .forEach { actions += SyncAction.IndexNewOnNas(it, observed.nasPathsByIdentity.getValue(it)) }

        if (policy.phoneDelete == PhoneDeletePolicy.MIRROR) {
            // r168：手机侧也要规模熔断。读空/骤减时差集会给出"手机上全删了"，
            // 于是 NAS 上每一份副本都生成一次镜像隔离 —— 方向与上面的 NAS 熔断相反，
            // 阈值语义相同（基线的 scaleRatio，下限 scaleFloor，上限 scaleCap）。
            // 账本里的待删项不算在内：那是用户自己声明的删除意图，不是读空造成的假影像。
            val galleryGone = goneWithNasCopies(baseline, observed)
            if (galleryGone.size >= phoneScaleThreshold(baseline, policy)) {
                return aborted(AbortReason.PHONE_SCALE_CIRCUIT_BREAKER)
            }
            actions += ledgerActions(baseline, observed, heldBackCopies)
            actions += galleryActions(galleryGone, policy, baseline, heldBackCopies)
        }

        return SyncPlan(
            actions,
            counts(actions, observed, heldBackCopies.size),
            tier(actions, policy),
            null
        )
    }

    /**
     * 规模熔断后供界面逐项过目的候选名单。这里只**列出**，不产生任何动作。
     *
     * 两个方向必须分开：手机侧读空造成的假消失，绝不能列成「NAS 已删除」让用户去放行
     * 删手机原件 —— 那正是 §4.5 否决「本轮放行开关」的理由。
     */
    fun releaseCandidates(
        baseline: SyncBaseline,
        observed: ObservedState,
        policy: SyncPolicy
    ): List<ReleaseCandidate> {
        if (!observed.scanRun.complete) return emptyList()

        val result = mutableListOf<ReleaseCandidate>()
        if (policy.nasDelete == NasDeletePolicy.MIRROR) {
            (baseline.nasPathsByIdentity.keys - observed.nasPathsByIdentity.keys)
                .sortedBy { it.key }
                .forEach { identity ->
                    val uris = observed.phoneByIdentity[identity].orEmpty()
                        .filter { it.isLocalEntity && !it.isTrashed }
                        .map { it.uri }
                    result += ReleaseCandidate(
                        identity = identity,
                        direction = ReleaseDirection.NAS_DELETED_MIRROR_TO_PHONE,
                        nasPaths = baseline.nasPathsByIdentity.getValue(identity).sorted(),
                        phoneUris = uris
                    )
                }
        }
        if (policy.phoneDelete == PhoneDeletePolicy.MIRROR) {
            goneWithNasCopies(baseline, observed).forEach { (identity, paths) ->
                result += ReleaseCandidate(
                    identity = identity,
                    direction = ReleaseDirection.PHONE_DELETED_QUARANTINE_ON_NAS,
                    nasPaths = paths,
                    phoneUris = emptyList()
                )
            }
        }
        return result
    }

    /**
     * 只放行用户**逐项勾中**的身份，跳过规模闸。这是一次带名单的显式授权，不是临场调阈值：
     * 未勾中的一律不动，勾中但手机上已无原件的仍由 [mirrorNasDeletion] 兜成 SkipUnresolved。
     *
     * 完整性熔断优先级不变：扫描不完整时连名单都不给，更不许执行。
     */
    fun planCircuitBreakerRelease(
        baseline: SyncBaseline,
        observed: ObservedState,
        policy: SyncPolicy,
        approvedKeys: Set<String>
    ): SyncPlan {
        if (!observed.scanRun.complete) return aborted(AbortReason.INCOMPLETE_SCAN)

        val actions = releaseCandidates(baseline, observed, policy)
            .filter { it.identity.key in approvedKeys }
            .mapNotNull { candidate ->
                when (candidate.direction) {
                    ReleaseDirection.NAS_DELETED_MIRROR_TO_PHONE ->
                        mirrorNasDeletion(candidate.identity, observed)

                    ReleaseDirection.PHONE_DELETED_QUARANTINE_ON_NAS ->
                        if (candidate.nasPaths.isEmpty()) null
                        else quarantineOnNas(
                            identity = candidate.identity,
                            nasPaths = candidate.nasPaths,
                            source = DeletionSource.GALLERY_OR_OTHER,
                            baseline = baseline,
                            heldBack = mutableListOf()
                        )
                }
            }

        return SyncPlan(actions, counts(actions, observed), ConfirmationTier.DOUBLE, null)
    }

    /**
     * §4.5.1 的恢复出口：把「NAS 上已消失」承认为既成事实并写进新基线，**不产生任何删除**。
     * 规模熔断触发后基线永不提交，下一轮会对着同一份旧基线重算出同一批消失并再次熔断，
     * 因此必须有这个出口；但它只能由用户显式发起，普通 [plan] 永远不会自动走到这里。
     */
    // r521（detekt UnusedParameter）：baseline 在 rebase 里是**数据的真相源**（旧路径全从
    // 它读），绝不能删；policy 从未使用（rebase 不走策略闸）⇒ 删的是 policy。
    fun planRebase(baseline: SyncBaseline, observed: ObservedState): SyncPlan {
        // 完整性优先于恢复：挂载掉了一半时绝不能把"全部消失"当成用户主动清理。
        if (!observed.scanRun.complete) return aborted(AbortReason.INCOMPLETE_SCAN, PlanMode.REBASE_ONLY)

        val actions = mutableListOf<SyncAction>()

        baseline.nasPathsByIdentity.keys.sortedBy { it.key }.forEach { identity ->
            val oldPaths = baseline.nasPathsByIdentity.getValue(identity)
            val newPaths = observed.nasPathsByIdentity[identity]
            // newPaths == null 即"被承认消失"，什么都不产出；手机侧那份副本原样保留。
            if (newPaths != null && newPaths != oldPaths) {
                actions += SyncAction.RewriteNasPaths(identity, oldPaths, newPaths)
            }
        }

        (observed.nasPathsByIdentity.keys - baseline.nasPathsByIdentity.keys)
            .sortedBy { it.key }
            .forEach { actions += SyncAction.IndexNewOnNas(it, observed.nasPathsByIdentity.getValue(it)) }

        // 账本里的待删项原样留着：rebase 只清算 NAS 消失，不替用户放弃手机→NAS 的镜像承诺。
        return SyncPlan(actions, counts(actions, observed), ConfirmationTier.NONE, null, PlanMode.REBASE_ONLY)
    }

    /**
     * §4.8.3 的一次性积压清理计划。只从 [BacklogPlanner] 给出的清单生成，
     * 且清单被任何一道闸拦下时产出空计划 —— 界面上没有可确认的东西，也就没有可执行的东西。
     */
    /**
     * @param selectedNasIdentities 只搬这些身份（界面勾选的结果）。为空则沿用旧行为：搬全部 NAS 独有。
     */
    fun planBacklog(
        observed: ObservedState,
        backlog: BacklogReport,
        selectedNasIdentities: Set<String> = emptySet()
    ): SyncPlan {
        if (!backlog.canCleanUp) {
            return SyncPlan(emptyList(), PlanCounts.ZERO, ConfirmationTier.NONE, null, PlanMode.BACKLOG_CLEANUP)
        }

        val chosen = if (selectedNasIdentities.isEmpty()) {
            backlog.nasOnly
        } else {
            backlog.nasOnly.filter { it.identity.key in selectedNasIdentities }
        }
        val actions = chosen.map { SyncAction.QuarantineBacklog(it.identity, it.paths) }

        return SyncPlan(
            actions,
            counts(actions, observed).copy(backlog = actions.size),
            ConfirmationTier.DOUBLE,
            null,
            PlanMode.BACKLOG_CLEANUP
        )
    }

    private fun mirrorNasDeletion(identity: Identity, observed: ObservedState): SyncAction {
        // 只取本轮仍存在的 URI：账本里的旧 URI 可能已被相册移动或被用户删掉，拿它去删等于凭空猜测。
        val candidates = observed.phoneByIdentity[identity].orEmpty()

        if (candidates.isEmpty()) {
            return SyncAction.SkipUnresolved(identity, UnresolvedReason.NO_PHONE_URI)
        }

        // 已在系统回收站里的条目算"仍存在"（因此不构成一次删除），但不能再对它发起删除。
        val operable = candidates.filter { it.isLocalEntity && !it.isTrashed }
        return when {
            operable.isNotEmpty() -> SyncAction.MirrorNasDeletionToPhone(identity, operable.map { it.uri })
            candidates.any { !it.isLocalEntity } -> SyncAction.SkipUnresolved(identity, UnresolvedReason.NOT_LOCAL_ENTITY)
            else -> SyncAction.SkipUnresolved(identity, UnresolvedReason.ALREADY_TRASHED)
        }
    }

    private fun ledgerActions(
        baseline: SyncBaseline,
        observed: ObservedState,
        heldBack: MutableList<String>
    ): List<SyncAction> =
        baseline.pending.filterNot { it.confirmed }
            .sortedBy { it.identity.key }
            .mapNotNull { entry ->
                val stillOnNas = observed.nasPathsByIdentity[entry.identity].orEmpty().sorted()
                if (stillOnNas.isEmpty()) null
                else quarantineOnNas(entry.identity, stillOnNas, entry.source, baseline, heldBack)
            }

    /**
     * r647：把「手机侧删了」兑现到 NAS 隔离区，但先过一层 [NasCopyScope] 的父目录弱校验。
     *
     * 手机相对路径只从**基线**里读：这些身份本轮已经不在手机上了（正是因此才要隔离），
     * observed 里查不到；基线里的那次观测才是「这份文件当初从哪个文件夹来」的唯一记录。
     * 读不到（老条目 / 从未记录相对路径）时 [NasCopyScope] 会原样放行，行为与 r646 一致。
     */
    private fun quarantineOnNas(
        identity: Identity,
        nasPaths: List<String>,
        source: DeletionSource,
        baseline: SyncBaseline,
        heldBack: MutableList<String>
    ): SyncAction {
        val phonePaths = baseline.phoneByIdentity[identity].orEmpty().map { it.relativePath }
        val scoped = NasCopyScope.narrow(nasPaths, phonePaths)
        if (scoped.heldBack.isNotEmpty()) heldBack += scoped.heldBack
        return SyncAction.MirrorPhoneDeletionToNas(identity, scoped.paths, source)
    }

    /**
     * 基线里有、本轮手机上没有、且 NAS 上还有副本的身份 —— 也就是"看起来像手机侧删掉的"那一批。
     *
     * 两类必须先排除，否则差集会凭空造出删除：
     * · 账本里已声明的待删项（用户自己删的，走 ledgerActions）；
     * · **范围外的身份**：它们不是"手机上删了"，只是"这次不在同步范围里"。
     *   少了这一条，用户一收窄备份范围，NAS 上那些文件的副本就会被当成手机删除而搬进隔离区。
     */
    private fun goneWithNasCopies(
        baseline: SyncBaseline,
        observed: ObservedState
    ): List<Pair<Identity, List<String>>> {
        val declared = baseline.pending.mapTo(mutableSetOf()) { it.identity }

        return (baseline.phoneByIdentity.keys - observed.phoneByIdentity.keys - declared - observed.phoneOutOfScopeIdentities)
            .map { it to observed.nasPathsByIdentity[it].orEmpty().sorted() }
            .filter { it.second.isNotEmpty() }
            .sortedBy { it.first.key }
    }

    private fun galleryActions(
        goneWithNasCopies: List<Pair<Identity, List<String>>>,
        policy: SyncPolicy,
        baseline: SyncBaseline,
        heldBack: MutableList<String>
    ): List<SyncAction> {
        if (goneWithNasCopies.isEmpty()) return emptyList()

        return if (galleryTier(goneWithNasCopies.size, policy) == ConfirmationTier.BLOCKED_BY_BULK_GATE) {
            goneWithNasCopies.map { SyncAction.HoldForBulkGate(it.first, it.second) }
        } else {
            goneWithNasCopies.map { (identity, paths) ->
                quarantineOnNas(identity, paths, DeletionSource.GALLERY_OR_OTHER, baseline, heldBack)
            }
        }
    }

    private fun galleryTier(count: Int, policy: SyncPolicy): ConfirmationTier = when {
        count <= policy.gallerySingleConfirmMax -> ConfirmationTier.SINGLE
        count <= policy.galleryBulkBlockedAbove -> ConfirmationTier.DOUBLE
        policy.allowBulkMirror -> ConfirmationTier.DOUBLE
        else -> ConfirmationTier.BLOCKED_BY_BULK_GATE
    }

    private fun tier(actions: List<SyncAction>, policy: SyncPolicy): ConfirmationTier {
        if (actions.any { it is SyncAction.HoldForBulkGate }) return ConfirmationTier.BLOCKED_BY_BULK_GATE

        val galleryCount = actions.count {
            it is SyncAction.MirrorPhoneDeletionToNas && it.source == DeletionSource.GALLERY_OR_OTHER
        }

        return when {
            galleryCount > policy.gallerySingleConfirmMax -> ConfirmationTier.DOUBLE
            galleryCount > 0 -> ConfirmationTier.SINGLE
            actions.any {
                it is SyncAction.MirrorNasDeletionToPhone || it is SyncAction.MirrorPhoneDeletionToNas
            } -> ConfirmationTier.SINGLE

            else -> ConfirmationTier.NONE
        }
    }

    private fun counts(
        actions: List<SyncAction>,
        observed: ObservedState,
        heldBackCopies: Int = 0
    ): PlanCounts {
        val nasMirrors = actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>()
        val phoneMirrors = actions.filterIsInstance<SyncAction.MirrorPhoneDeletionToNas>()
        val doomedUris = nasMirrors.flatMap { it.phoneUris }.toSet()

        return PlanCounts(
            nasDeletedMirrorable = nasMirrors.size,
            nasDeletedSkipped = actions.count { it is SyncAction.SkipUnresolved },
            phoneDeletedCullSession = phoneMirrors.count { it.source == DeletionSource.CULL_SESSION },
            phoneDeletedGallery = phoneMirrors.count { it.source == DeletionSource.GALLERY_OR_OTHER },
            phoneDeletedHeld = actions.count { it is SyncAction.HoldForBulkGate },
            moved = actions.count { it is SyncAction.RewriteNasPaths },
            newOnNas = actions.count { it is SyncAction.IndexNewOnNas },
            nasCopiesHeldBack = heldBackCopies,
            videos = observed.phoneByIdentity.values.flatten()
                .count { it.mediaType == MediaType.VIDEO && it.uri in doomedUris }
        )
    }

    private fun scaleThreshold(baseline: SyncBaseline, policy: SyncPolicy): Int =
        maxOf(
            policy.scaleFloor,
            minOf((baseline.nasPathsByIdentity.size * policy.scaleRatio).toInt(), policy.scaleCap)
        )

    /** 手机侧同一套阈值语义，只是基准换成基线里的手机条目数。 */
    private fun phoneScaleThreshold(baseline: SyncBaseline, policy: SyncPolicy): Int =
        maxOf(
            policy.scaleFloor,
            minOf((baseline.phoneByIdentity.size * policy.scaleRatio).toInt(), policy.scaleCap)
        )

    private fun aborted(reason: AbortReason, mode: PlanMode = PlanMode.NORMAL) =
        SyncPlan(emptyList(), PlanCounts.ZERO, ConfirmationTier.NONE, reason, mode)
}
