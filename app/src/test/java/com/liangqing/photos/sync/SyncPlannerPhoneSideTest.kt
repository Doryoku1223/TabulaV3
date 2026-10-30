package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPlannerPhoneSideTest {

    private fun galleryDeletions(count: Int): Pair<SyncBaseline, ObservedState> {
        val names = (1..count).map { String.format("IMG_%04d.jpg", it) }
        val phoneEntries = Fixtures.phones(names)
        val nasPaths = Fixtures.nasPaths(names)

        return Fixtures.baseline(nasPathsByIdentity = nasPaths, phoneEntries = phoneEntries) to
            Fixtures.observed(nasPathsByIdentity = nasPaths, phoneEntries = emptyList())
    }

    @Test
    fun phoneOnlyPolicyNeverTouchesTheNasArchive() {
        val name = "IMG_0001.jpg"
        val identity = Fixtures.identity(name)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name")),
            phoneEntries = listOf(Fixtures.phone(name))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name")),
            phoneEntries = emptyList()
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneOnly())

        assertTrue(plan.actions.none { it is SyncAction.MirrorPhoneDeletionToNas })
        assertTrue(plan.actions.none { it is SyncAction.HoldForBulkGate })
    }

    @Test
    fun cullSessionLedgerMirrorsEveryNasCopy() {
        val name = "MVIMG_20230410_090611.jpg"
        val identity = Fixtures.identity(name)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name", "Camera/2023-04/$name")),
            phoneEntries = listOf(Fixtures.phone(name)),
            pending = listOf(PendingDelete(identity, DeletionSource.CULL_SESSION, confirmed = false))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name", "Camera/2023-04/$name")),
            phoneEntries = emptyList()
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertEquals(
            listOf(
                SyncAction.MirrorPhoneDeletionToNas(
                    identity,
                    listOf("Camera/2023-04/$name", "Camera/$name"),
                    DeletionSource.CULL_SESSION
                )
            ),
            plan.actions
        )
    }

    @Test
    fun ledgerRetryTargetsWhereTheFileIsNowNotWhereItWasRemembered() {
        val name = "IMG_0001.jpg"
        val identity = Fixtures.identity(name)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name")),
            phoneEntries = listOf(Fixtures.phone(name)),
            pending = listOf(PendingDelete(identity, DeletionSource.CULL_SESSION, confirmed = false))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/2025-06/$name")),
            phoneEntries = emptyList()
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertEquals(
            listOf(
                SyncAction.RewriteNasPaths(identity, setOf("Camera/$name"), setOf("Camera/2025-06/$name")),
                SyncAction.MirrorPhoneDeletionToNas(
                    identity,
                    listOf("Camera/2025-06/$name"),
                    DeletionSource.CULL_SESSION
                )
            ),
            plan.actions
        )
    }

    @Test
    fun confirmedLedgerEntriesAreNotReplayed() {
        val name = "IMG_0001.jpg"
        val identity = Fixtures.identity(name)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name")),
            phoneEntries = listOf(Fixtures.phone(name)),
            pending = listOf(PendingDelete(identity, DeletionSource.CULL_SESSION, confirmed = true))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$name")),
            phoneEntries = emptyList()
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertTrue(plan.actions.isEmpty())
    }

    @Test
    fun cullLedgerIsExecutedOnlyWhileTheMirrorSwitchStaysOn() {
        val name = "IMG_1.jpg"
        val identity = Fixtures.identity(name)
        val nasPaths = mapOf(identity to setOf("Camera/$name"))
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = nasPaths,
            phoneEntries = listOf(Fixtures.phone(name)),
            pending = listOf(PendingDelete(identity, DeletionSource.CULL_SESSION, confirmed = false))
        )
        val observed = Fixtures.observed(nasPathsByIdentity = nasPaths, phoneEntries = emptyList())

        val switchOff = SyncPlanner.plan(baseline, observed, Fixtures.phoneOnly())
        val switchOn = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertTrue(
            "档位关闭时账本继续留着，但不碰 NAS",
            switchOff.actions.none { it is SyncAction.MirrorPhoneDeletionToNas }
        )
        assertEquals(1, switchOn.counts.phoneDeletedCullSession)
    }

    @Test
    fun phoneDeletionWithNoNasCopyProducesNoAction() {
        val name = "IMG_0001.jpg"
        val identity = Fixtures.identity(name)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = listOf(Fixtures.phone(name))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = emptyList()
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertTrue(plan.actions.isEmpty())
    }

    @Test
    fun cullSessionIsExemptFromGalleryBulkGates() {
        val count = 500
        val names = (1..count).map { String.format("IMG_%04d.jpg", it) }
        val phoneEntries = Fixtures.phones(names)
        val nasPaths = Fixtures.nasPaths(names)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = nasPaths,
            phoneEntries = phoneEntries,
            pending = names.map {
                PendingDelete(Fixtures.identity(it), DeletionSource.CULL_SESSION, confirmed = false)
            }
        )
        val observed = Fixtures.observed(nasPathsByIdentity = nasPaths, phoneEntries = emptyList())

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroringWithRealGates())

        assertEquals(500, plan.counts.phoneDeletedCullSession)
        assertEquals(0, plan.counts.phoneDeletedHeld)
    }

    @Test
    fun smallGalleryDeletionNeedsOneConfirmation() {
        val (baseline, observed) = galleryDeletions(1)

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroringWithRealGates())

        assertEquals(1, plan.counts.phoneDeletedGallery)
        assertEquals(ConfirmationTier.SINGLE, plan.tier)
    }

    @Test
    fun mediumGalleryDeletionNeedsTwoConfirmations() {
        val (baseline, observed) = galleryDeletions(31)

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroringWithRealGates())

        assertEquals(31, plan.counts.phoneDeletedGallery)
        assertEquals(ConfirmationTier.DOUBLE, plan.tier)
    }

    @Test
    fun bulkGalleryDeletionIsHeldEvenThoughTheSwitchSaysMirror() {
        val (baseline, observed) = galleryDeletions(301)

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroringWithRealGates())

        assertEquals(0, plan.counts.phoneDeletedGallery)
        assertEquals(301, plan.counts.phoneDeletedHeld)
        assertEquals(ConfirmationTier.BLOCKED_BY_BULK_GATE, plan.tier)
    }

    @Test
    fun bulkGateReleaseTurnsHoldsIntoMirrors() {
        val (baseline, observed) = galleryDeletions(301)
        val policy = Fixtures.phoneMirroringWithRealGates().copy(allowBulkMirror = true)

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertEquals(301, plan.counts.phoneDeletedGallery)
        assertEquals(0, plan.counts.phoneDeletedHeld)
        assertEquals(ConfirmationTier.DOUBLE, plan.tier)
    }
}
