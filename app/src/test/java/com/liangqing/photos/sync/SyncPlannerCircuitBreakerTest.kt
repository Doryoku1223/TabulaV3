package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncPlannerCircuitBreakerTest {

    private fun statesWithNasLosses(lossCount: Int, keepCount: Int): Pair<SyncBaseline, ObservedState> {
        val all = (1..(lossCount + keepCount)).map { String.format("IMG_%04d.jpg", it) }
        val lost = all.take(lossCount)
        val kept = all.drop(lossCount)

        val nasPaths = Fixtures.nasPaths(all)
        val phoneEntries = Fixtures.phones(all)

        val keptPaths = Fixtures.nasPaths(kept)
        // 手机侧一份都没丢：本轮只有 NAS 侧少了文件，手机上的都还在原地等着被镜像。
        return Fixtures.baseline(nasPathsByIdentity = nasPaths, phoneEntries = phoneEntries) to
            Fixtures.observed(nasPathsByIdentity = keptPaths, phoneEntries = phoneEntries)
    }

    @Test
    fun scaleBreakerTripsAtFivePercentOfBaseline() {
        val (baseline, observed) = statesWithNasLosses(lossCount = 5, keepCount = 95)
        val policy = Fixtures.mirrorNas().copy(scaleRatio = 0.05f, scaleCap = Int.MAX_VALUE)

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertEquals(AbortReason.SCALE_CIRCUIT_BREAKER, plan.abort)
        assertEquals(0, plan.actions.size)
    }

    @Test
    fun scaleBreakerStaysClosedJustBelowThreshold() {
        val (baseline, observed) = statesWithNasLosses(lossCount = 4, keepCount = 96)
        val policy = Fixtures.noGalleryGates(Fixtures.mirrorNas())
            .copy(scaleRatio = 0.05f, scaleCap = Int.MAX_VALUE)

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertEquals(null, plan.abort)
        assertEquals(4, plan.counts.nasDeletedMirrorable)
    }

    @Test
    fun absoluteCapBindsEvenWhenPercentWouldAllowMore() {
        val (baseline, observed) = statesWithNasLosses(lossCount = 5, keepCount = 95)
        val policy = Fixtures.noGalleryGates(Fixtures.mirrorNas())
            .copy(scaleRatio = 1f, scaleCap = 5)

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertEquals(AbortReason.SCALE_CIRCUIT_BREAKER, plan.abort)
    }

    @Test
    fun scaleBreakerIsIrrelevantWhenNasPolicyIsNasOnly() {
        val (baseline, observed) = statesWithNasLosses(lossCount = 50, keepCount = 50)
        val policy = SyncPolicy.default().copy(nasDelete = NasDeletePolicy.NAS_ONLY, scaleRatio = 0.05f)

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertEquals(null, plan.abort)
    }

    @Test
    fun tinyLibraryCanStillMirrorASingleDeletion() {
        val (baseline, observed) = statesWithNasLosses(lossCount = 1, keepCount = 2)

        val plan = SyncPlanner.plan(baseline, observed, SyncPolicy.default())

        assertEquals("3 张的库删 1 张不该被熔断（阈值取整本是 0），实际 ${plan.abort}", null, plan.abort)
        assertEquals(1, plan.counts.nasDeletedMirrorable)
    }

    @Test
    fun incompleteScanOutranksScaleBreaker() {
        val (baseline, _) = statesWithNasLosses(lossCount = 50, keepCount = 50)
        val policy = Fixtures.mirrorNas().copy(scaleRatio = 0.05f, scaleCap = Int.MAX_VALUE)
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = emptyList(), complete = false)

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertEquals(AbortReason.INCOMPLETE_SCAN, plan.abort)
    }
}
