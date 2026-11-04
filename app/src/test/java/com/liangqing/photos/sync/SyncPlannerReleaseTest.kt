package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r170：§4.5 承诺的「逐项过目并显式授权」。规模熔断以前只有「只重建基线」一个出口
 * （承认消失、零删除），用户没法对其中确属自己清理的几项做镜像删除。
 *
 * 这里钉住放行的三条安全性质：完整性优先、只动勾选项、方向不串。
 */
class SyncPlannerReleaseTest {

    private val mirrorBoth = SyncPolicy.default().copy(
        nasDelete = NasDeletePolicy.MIRROR,
        phoneDelete = PhoneDeletePolicy.MIRROR,
        gallerySingleConfirmMax = Int.MAX_VALUE,
        galleryBulkBlockedAbove = Int.MAX_VALUE,
        scaleRatio = 0.05f,
        scaleCap = Int.MAX_VALUE
    )

    private fun nasGoneState(count: Int): Pair<SyncBaseline, ObservedState> {
        val names = (1..count).map { String.format("IMG_%04d.jpg", it) }
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = Fixtures.nasPaths(names),
            phoneEntries = Fixtures.phones(names)
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = Fixtures.phones(names)
        )
        return baseline to observed
    }

    @Test
    fun incompleteScanStillWinsOverAnExplicitRelease() {
        val (baseline, _) = nasGoneState(3)
        val incomplete = Fixtures.observed(complete = false)

        val plan = SyncPlanner.planCircuitBreakerRelease(
            baseline, incomplete, mirrorBoth, setOf("IMG_0001.jpg@100")
        )

        assertEquals(AbortReason.INCOMPLETE_SCAN, plan.abort)
        assertTrue(plan.actions.isEmpty())
        assertTrue("扫描不完整时连过目名单都不给", SyncPlanner.releaseCandidates(baseline, incomplete, mirrorBoth).isEmpty())
    }

    @Test
    fun onlyTheApprovedIdentitiesGetAnAction() {
        val (baseline, observed) = nasGoneState(3)

        val plan = SyncPlanner.planCircuitBreakerRelease(
            baseline, observed, mirrorBoth, setOf("IMG_0002.jpg@100")
        )

        assertEquals(null, plan.abort)
        val mirrors = plan.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>()
        assertEquals(1, mirrors.size)
        assertEquals("IMG_0002.jpg@100", mirrors.single().identity.key)
        assertEquals(ConfirmationTier.DOUBLE, plan.tier)
    }

    @Test
    fun approvingNothingDeletesNothing() {
        val (baseline, observed) = nasGoneState(3)

        val plan = SyncPlanner.planCircuitBreakerRelease(baseline, observed, mirrorBoth, emptySet())

        assertTrue(plan.actions.isEmpty())
        assertEquals(0, plan.counts.nasDeletedMirrorable)
    }

    /** 逐项授权是一次带名单的动作，不是"把阈值调大"：勾满 10 项也照放，不走规模闸。 */
    @Test
    fun releaseSkipsTheScaleBreakerBecauseEveryItemWasExplicitlyApproved() {
        val (baseline, observed) = nasGoneState(10)
        val all = baseline.nasPathsByIdentity.keys.map { it.key }.toSet()

        val plan = SyncPlanner.planCircuitBreakerRelease(baseline, observed, mirrorBoth, all)

        assertEquals(null, plan.abort)
        assertEquals(10, plan.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>().size)
        assertTrue("普通 plan 仍必须熔断，放行不能变成自动降级", SyncPlanner.plan(baseline, observed, mirrorBoth).abort != null)
    }

    @Test
    fun phoneSideLossIsReleasedAsQuarantineNotAsPhoneDeletion() {
        val names = listOf("IMG_A.jpg", "IMG_B.jpg")
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = Fixtures.nasPaths(names),
            phoneEntries = Fixtures.phones(names)
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = Fixtures.nasPaths(names),
            phoneEntries = emptyList()
        )

        val candidates = SyncPlanner.releaseCandidates(baseline, observed, mirrorBoth)
        assertEquals(2, candidates.size)
        assertTrue(candidates.all { it.direction == ReleaseDirection.PHONE_DELETED_QUARANTINE_ON_NAS })

        val plan = SyncPlanner.planCircuitBreakerRelease(
            baseline, observed, mirrorBoth, setOf("IMG_A.jpg@100")
        )
        assertEquals(1, plan.actions.filterIsInstance<SyncAction.MirrorPhoneDeletionToNas>().size)
        assertTrue(
            "手机侧读空绝不能被放行成删手机原件",
            plan.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>().isEmpty()
        )
    }

    @Test
    fun approvedItemWithoutALivePhoneUriBecomesSkipUnresolved() {
        val (baseline, _) = nasGoneState(1)
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = emptyList())

        val plan = SyncPlanner.planCircuitBreakerRelease(
            baseline, observed, mirrorBoth, setOf("IMG_0001.jpg@100")
        )

        assertTrue(plan.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>().isEmpty())
        assertEquals(1, plan.actions.filterIsInstance<SyncAction.SkipUnresolved>().size)
    }
}
