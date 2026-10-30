package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * §4.5.1 的恢复原语。存在的理由是一个已复现的卡死：规模熔断触发后基线永不提交，
 * 于是每一轮都对着同一份旧基线算出同一批消失并再次熔断，工具永久不可用。
 */
class SyncPlannerRebaseTest {

    private val mirrorBoth = SyncPolicy.default().copy(
        phoneDelete = PhoneDeletePolicy.MIRROR,
        nasDelete = NasDeletePolicy.MIRROR
    )

    /** 基线 200 项、本轮 NAS 只剩 180 项：阈值 = max(5, min(200*0.05=10, 300)) = 10，20 ≥ 10 必然熔断。 */
    private fun brokenLibrary(): Pair<SyncBaseline, ObservedState> {
        val all = (1..200).map { String.format("IMG_%04d.jpg", it) }
        val kept = all.drop(20)
        return Fixtures.baseline(
            nasPathsByIdentity = Fixtures.nasPaths(all),
            phoneEntries = Fixtures.phones(kept)
        ) to Fixtures.observed(
            nasPathsByIdentity = Fixtures.nasPaths(kept),
            phoneEntries = Fixtures.phones(kept)
        )
    }

    @Test
    fun ordinaryPlanAbortsOnTheScaleBreaker() {
        val (baseline, observed) = brokenLibrary()

        val plan = SyncPlanner.plan(baseline, observed, mirrorBoth)

        assertEquals(AbortReason.SCALE_CIRCUIT_BREAKER, plan.abort)
    }

    @Test
    fun rebaseRefusesWhenScanIsIncomplete() {
        val (baseline, _) = brokenLibrary()
        val halfScanned = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = emptyList(),
            complete = false
        )

        val plan = SyncPlanner.planRebase(baseline, halfScanned, mirrorBoth)

        assertEquals("挂载掉了时绝不能把'全部消失'承认为既成事实", AbortReason.INCOMPLETE_SCAN, plan.abort)
    }

    @Test
    fun rebaseProducesZeroDeletionActionsEvenWithBothMirrorsOn() {
        val (baseline, observed) = brokenLibrary()

        val plan = SyncPlanner.planRebase(baseline, observed, mirrorBoth)

        assertEquals(null, plan.abort)
        assertEquals(0, plan.actions.count { it is SyncAction.MirrorNasDeletionToPhone })
        assertEquals(0, plan.actions.count { it is SyncAction.MirrorPhoneDeletionToNas })
        assertEquals(0, plan.actions.count { it is SyncAction.HoldForBulkGate })
        assertEquals(0, plan.counts.nasDeletedMirrorable)
        assertEquals(0, plan.counts.phoneDeletedCullSession + plan.counts.phoneDeletedGallery)
    }

    @Test
    fun rebaseStillCarriesTheBookkeepingActions() {
        val all = (1..200).map { String.format("IMG_%04d.jpg", it) }
        val kept = all.drop(20)
        val freshBackups = listOf("NEW_1.jpg", "NEW_2.jpg", "NEW_3.jpg")

        val observedPaths = Fixtures.nasPaths(kept, dir = "Camera").toMutableMap()
        // 其中一张被用户挪出了月份目录：这是移动，不是删除，rebase 必须照样重写路径。
        observedPaths[Fixtures.identity(kept.first())] = setOf("DCIM/${kept.first()}")
        observedPaths += Fixtures.nasPaths(freshBackups)

        val baseline = Fixtures.baseline(
            nasPathsByIdentity = Fixtures.nasPaths(all),
            phoneEntries = Fixtures.phones(kept)
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = observedPaths,
            phoneEntries = Fixtures.phones(kept + freshBackups)
        )

        val plan = SyncPlanner.planRebase(baseline, observed, mirrorBoth)

        assertEquals(1, plan.actions.count { it is SyncAction.RewriteNasPaths })
        assertEquals("本轮 NAS 上新出现的 3 项要照常入索引", 3, plan.actions.count { it is SyncAction.IndexNewOnNas })
    }

    @Test
    fun rebasePlanIsMarkedRebaseOnlyAndIsCommittable() {
        val (baseline, observed) = brokenLibrary()

        val plan = SyncPlanner.planRebase(baseline, observed, mirrorBoth)

        assertEquals(PlanMode.REBASE_ONLY, plan.mode)
        assertEquals(null, plan.abort)
    }

    @Test
    fun ordinaryPlanIsNotMarkedRebaseOnly() {
        val (baseline, observed) = brokenLibrary()

        assertEquals(PlanMode.NORMAL, SyncPlanner.plan(baseline, observed, mirrorBoth).mode)
    }

    /**
     * 卡死的回归测试：熔断 → rebase 提交 → 下一轮不再报同一批消失。
     * 提交语义由执行器负责，这里按 `commitObserved` 的实际效果（基线 = 本轮观测）推进一步。
     */
    @Test
    fun rebaseClearsTheWedgeForTheNextRound() {
        val (baseline, observed) = brokenLibrary()
        assertEquals(AbortReason.SCALE_CIRCUIT_BREAKER, SyncPlanner.plan(baseline, observed, mirrorBoth).abort)

        val rebased = SyncPlanner.planRebase(baseline, observed, mirrorBoth)
        assertEquals(null, rebased.abort)
        val committed = Fixtures.baseline(
            nasPathsByIdentity = observed.nasPathsByIdentity,
            phoneEntries = observed.phoneByIdentity.values.flatten()
        )

        val nextRound = SyncPlanner.plan(committed, observed, mirrorBoth)

        assertEquals("rebase 提交后不该再算出那 20 项幽灵删除", null, nextRound.abort)
        assertEquals(0, nextRound.counts.nasDeletedMirrorable)
    }
}
