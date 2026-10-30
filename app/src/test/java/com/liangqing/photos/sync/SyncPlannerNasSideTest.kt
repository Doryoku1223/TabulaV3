package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPlannerNasSideTest {

    private val imgA = "IMG_0001.jpg"
    private val imgB = "IMG_0002.jpg"

    @Test
    fun incompleteScanProducesNoActionsAtAll() {
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(Fixtures.identity(imgA) to setOf("Camera/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = listOf(Fixtures.phone(imgA)),
            complete = false
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(AbortReason.INCOMPLETE_SCAN, plan.abort)
        assertTrue(plan.actions.isEmpty())
    }

    @Test
    fun completeScanOnEmptyBaselineIsNotAbortedByScaleBreaker() {
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(Fixtures.identity(imgA) to setOf("Camera/$imgA"))
        )

        val plan = SyncPlanner.plan(Fixtures.baseline(), observed, SyncPolicy.default())

        assertEquals(null, plan.abort)
        assertEquals(1, plan.actions.size)
    }

    @Test
    fun monthFolderReorganisationIsAMoveNotADeletion() {
        val identity = Fixtures.identity(imgA)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/2023-04/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(
            listOf(SyncAction.RewriteNasPaths(identity, setOf("Camera/2023-04/$imgA"), setOf("Camera/$imgA"))),
            plan.actions
        )
    }

    @Test
    fun losingOneCopyOfADuplicatedIdentityDoesNotCountAsADeletion() {
        val identity = Fixtures.identity(imgA)
        val baselinePaths = setOf("Camera/$imgA", "Camera/2023-04/$imgA")
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to baselinePaths),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(
            listOf(SyncAction.RewriteNasPaths(identity, baselinePaths, setOf("Camera/$imgA"))),
            plan.actions
        )
    }

    @Test
    fun fileAppearingOnNasIsIndexedAndNeverTriggersAnything() {
        val identity = Fixtures.identity(imgB)
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(identity to setOf("Screenshots/$imgB"))
        )

        val plan = SyncPlanner.plan(Fixtures.baseline(), observed, SyncPolicy.default())

        assertEquals(listOf(SyncAction.IndexNewOnNas(identity, setOf("Screenshots/$imgB"))), plan.actions)
    }

    @Test
    fun identityMissingEverywhereMirrorsToPhoneWhenNasPolicyIsMirror() {
        val identity = Fixtures.identity(imgA)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA, uri = "content://media/1"))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = listOf(Fixtures.phone(imgA, uri = "content://media/1"))
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(
            listOf(SyncAction.MirrorNasDeletionToPhone(identity, listOf("content://media/1"))),
            plan.actions
        )
    }

    @Test
    fun identityMissingEverywhereLeavesPhoneAloneWhenNasPolicyIsNasOnly() {
        val identity = Fixtures.identity(imgA)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = listOf(Fixtures.phone(imgA))
        )
        val policy = Fixtures.noScaleBreaker(SyncPolicy.default().copy(nasDelete = NasDeletePolicy.NAS_ONLY))

        val plan = SyncPlanner.plan(baseline, observed, policy)

        assertTrue(plan.actions.none { it is SyncAction.MirrorNasDeletionToPhone })
    }

    @Test
    fun everyPhoneCopyOfAnIdentityIsTrashedNotJustTheFirst() {
        val identity = Fixtures.identity(imgA)
        val bothCopies = listOf(
            Fixtures.phone(imgA, uri = "content://media/1", relativePath = "DCIM/Camera/"),
            Fixtures.phone(imgA, uri = "content://media/2", relativePath = "Pictures/Backup/")
        )
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = bothCopies
        )
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = bothCopies)

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(
            listOf(SyncAction.MirrorNasDeletionToPhone(identity, listOf("content://media/1", "content://media/2"))),
            plan.actions
        )
    }

    @Test
    fun deletedOnNasButUnresolvableOnPhoneIsSkippedNotGuessed() {
        val identity = Fixtures.identity(imgA)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(Fixtures.phone(imgA, uri = "content://media/stale"))
        )
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = emptyList())

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(listOf(SyncAction.SkipUnresolved(identity, UnresolvedReason.NO_PHONE_URI)), plan.actions)
    }

    @Test
    fun cloudPlaceholderIsNeverMirroredToPhone() {
        val identity = Fixtures.identity(imgA)
        val placeholder = Fixtures.phone(imgA, isLocalEntity = false)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(placeholder)
        )
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = listOf(placeholder))

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(listOf(SyncAction.SkipUnresolved(identity, UnresolvedReason.NOT_LOCAL_ENTITY)), plan.actions)
    }

    @Test
    fun deletionOrderIsStableAcrossRunsSoUiListsDoNotShuffle() {
        val a = Fixtures.identity(imgA)
        val b = Fixtures.identity(imgB)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(
                b to setOf("Camera/$imgB"),
                a to setOf("Camera/$imgA")
            ),
            phoneEntries = listOf(Fixtures.phone(imgB, uri = "content://2"), Fixtures.phone(imgA, uri = "content://1"))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = listOf(Fixtures.phone(imgB, uri = "content://2"), Fixtures.phone(imgA, uri = "content://1"))
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(listOf(a, b), plan.actions.map { (it as SyncAction.MirrorNasDeletionToPhone).identity })
    }

    @Test
    fun alreadyTrashedCopyIsSkippedNotReTrashed() {
        val identity = Fixtures.identity(imgA)
        val trashed = Fixtures.phone(imgA, isTrashed = true)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(trashed)
        )
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = listOf(trashed))

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(listOf(SyncAction.SkipUnresolved(identity, UnresolvedReason.ALREADY_TRASHED)), plan.actions)
    }

    @Test
    fun trashedCopyNeverBlocksMirroringOfTheLiveCopy() {
        val identity = Fixtures.identity(imgA)
        val live = Fixtures.phone(imgA, uri = "content://media/live")
        val trashed = Fixtures.phone(imgA, uri = "content://media/trashed", relativePath = "Pictures/Old/", isTrashed = true)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/$imgA")),
            phoneEntries = listOf(live, trashed)
        )
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = listOf(live, trashed))

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(
            listOf(SyncAction.MirrorNasDeletionToPhone(identity, listOf("content://media/live"))),
            plan.actions
        )
    }

    @Test
    fun videoDeletionsAreCountedSeparatelyForThePreviewScreen() {
        val identity = Fixtures.identity("VID_20241205_130205.mp4")
        val video = Fixtures.phone("VID_20241205_130205.mp4", uri = "content://media/video/9", mediaType = MediaType.VIDEO)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(identity to setOf("Camera/VID_20241205_130205.mp4")),
            phoneEntries = listOf(video)
        )
        val observed = Fixtures.observed(nasPathsByIdentity = emptyMap(), phoneEntries = listOf(video))

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.relaxedNasSide())

        assertEquals(1, plan.counts.nasDeletedMirrorable)
        assertEquals(1, plan.counts.videos)
    }
}
