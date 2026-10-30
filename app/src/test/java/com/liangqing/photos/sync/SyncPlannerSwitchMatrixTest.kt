package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * §10 要求的开关矩阵：两个方向开关的 4 种组合，在同一份"双侧都发生了删除"的样本上各自应当产出什么。
 */
class SyncPlannerSwitchMatrixTest {

    private val lostOnNas = "img_lost_on_nas.jpg"
    private val lostOnPhone = "img_lost_on_phone.jpg"

    private val x = Fixtures.identity(lostOnNas)
    private val y = Fixtures.identity(lostOnPhone)

    private fun baselineWithBothSidesLost() = Fixtures.baseline(
        nasPathsByIdentity = mapOf(
            x to setOf("Camera/$lostOnNas"),
            y to setOf("Camera/$lostOnPhone")
        ),
        phoneEntries = listOf(
            Fixtures.phone(lostOnNas, uri = "content://media/nas-lost"),
            Fixtures.phone(lostOnPhone, uri = "content://media/phone-lost")
        )
    )

    private fun observedWithBothSidesLost() = Fixtures.observed(
        nasPathsByIdentity = mapOf(y to setOf("Camera/$lostOnPhone")),
        phoneEntries = listOf(Fixtures.phone(lostOnNas, uri = "content://media/nas-lost"))
    )

    @Test
    fun bothSwitchesOnMirrorsInBothDirections() {
        val policy = Fixtures.phoneMirroring().copy(nasDelete = NasDeletePolicy.MIRROR)

        val plan = SyncPlanner.plan(baselineWithBothSidesLost(), observedWithBothSidesLost(), policy)

        assertEquals(
            listOf(
                SyncAction.MirrorNasDeletionToPhone(x, listOf("content://media/nas-lost")),
                SyncAction.MirrorPhoneDeletionToNas(
                    y,
                    listOf("Camera/$lostOnPhone"),
                    DeletionSource.GALLERY_OR_OTHER
                )
            ),
            plan.actions
        )
    }

    @Test
    fun phoneOnlySwitchStillHonoursNasToPhoneMirroring() {
        val policy = Fixtures.phoneOnly().copy(nasDelete = NasDeletePolicy.MIRROR)

        val plan = SyncPlanner.plan(baselineWithBothSidesLost(), observedWithBothSidesLost(), policy)

        assertEquals(
            listOf(SyncAction.MirrorNasDeletionToPhone(x, listOf("content://media/nas-lost"))),
            plan.actions
        )
    }

    @Test
    fun nasOnlySwitchStillHonoursPhoneToNasMirroring() {
        val policy = Fixtures.phoneMirroring().copy(nasDelete = NasDeletePolicy.NAS_ONLY)

        val plan = SyncPlanner.plan(baselineWithBothSidesLost(), observedWithBothSidesLost(), policy)

        assertEquals(
            listOf(
                SyncAction.MirrorPhoneDeletionToNas(
                    y,
                    listOf("Camera/$lostOnPhone"),
                    DeletionSource.GALLERY_OR_OTHER
                )
            ),
            plan.actions
        )
    }

    @Test
    fun bothSwitchesOffProduceIndexUpdatesOnly() {
        val policy = Fixtures.phoneOnly().copy(nasDelete = NasDeletePolicy.NAS_ONLY)

        val plan = SyncPlanner.plan(baselineWithBothSidesLost(), observedWithBothSidesLost(), policy)

        assertEquals(emptyList<SyncAction>(), plan.actions)
        assertEquals(ConfirmationTier.NONE, plan.tier)
    }

    @Test
    fun nothingToDeleteNeedsNoConfirmationAtAll() {
        val paths = mapOf(x to setOf("Camera/$lostOnNas"))
        val phones = listOf(Fixtures.phone(lostOnNas, uri = "content://media/nas-lost"))
        val baseline = Fixtures.baseline(nasPathsByIdentity = paths, phoneEntries = phones)
        val observed = Fixtures.observed(nasPathsByIdentity = paths, phoneEntries = phones)

        val plan = SyncPlanner.plan(baseline, observed, SyncPolicy.default())

        assertEquals(emptyList<SyncAction>(), plan.actions)
        assertEquals(ConfirmationTier.NONE, plan.tier)
        assertEquals(PlanCounts.ZERO, plan.counts)
    }
}
