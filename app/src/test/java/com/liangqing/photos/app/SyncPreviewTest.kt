package com.liangqing.photos.app

import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.ConfirmationTier
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.PhoneEntry
import com.liangqing.photos.sync.PlanCounts
import com.liangqing.photos.sync.ScanRun
import com.liangqing.photos.sync.SyncAction
import com.liangqing.photos.sync.SyncPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPreviewTest {

    private fun plan(actions: List<SyncAction>, abort: AbortReason? = null, tier: ConfirmationTier = ConfirmationTier.SINGLE) =
        SyncPlan(actions, PlanCounts.ZERO, tier, abort)

    private fun observedOf(vararg entries: PhoneEntry) = ObservedState(
        scanRun = ScanRun(1L, complete = true),
        nasPathsByIdentity = emptyMap(),
        phoneByIdentity = entries.groupBy { it.identity }
    )

    private fun phone(name: String, uri: String, type: MediaType = MediaType.IMAGE) =
        PhoneEntry(Identities.of(name, 10L), uri, "DCIM/Camera/", type, isLocalEntity = true, isTrashed = false)

    @Test
    fun incompleteScanDisablesTheConfirmButton() {
        val preview = buildPreview(plan(emptyList(), AbortReason.INCOMPLETE_SCAN), observedOf(), listOf("/Camera"))

        assertFalse(preview.canExecute)
        // task: i18n-batch2 —— 文案已进资源（sp_headline_*）；这里钉「选了哪条键」。
        assertEquals(
            com.tabula.v3.R.string.sp_headline_incomplete,
            (preview.headline as com.liangqing.photos.nas.NasScanReport.ReportText.Res).resId
        )
    }

    @Test
    fun scaleBreakerDisablesTheConfirmButton() {
        val preview = buildPreview(plan(emptyList(), AbortReason.SCALE_CIRCUIT_BREAKER), observedOf(), emptyList())

        assertFalse(preview.canExecute)
        assertEquals(
            "文案不能承诺没实现的东西（「只重建基线」是现有出口）",
            com.tabula.v3.R.string.sp_headline_scale_breaker,
            (preview.headline as com.liangqing.photos.nas.NasScanReport.ReportText.Res).resId
        )
    }

    @Test
    fun nothingAtAllToBeDoneDisablesTheConfirmButton() {
        val preview = buildPreview(
            plan(listOf(SyncAction.IndexNewOnNas(Identities.of("a.jpg", 1L), setOf("/Camera/a.jpg")))),
            observedOf(),
            emptyList()
        )

        assertFalse("只有登记动作时没有可删项，执行按钮必须不可用", preview.canExecute)
        assertEquals(1, preview.newlyIndexed)
        assertEquals(
            com.tabula.v3.R.string.sp_headline_noop,
            (preview.headline as com.liangqing.photos.nas.NasScanReport.ReportText.Res).resId
        )
    }

    @Test
    fun countsEachKindOfActionSeparatelyAndVideoIsDerivedFromTheSnapshot() {
        val identity = Identities.of("IMG_1.jpg", 10L)
        val videoIdentity = Identities.of("VID_1.mp4", 10L)
        val actions = listOf(
            SyncAction.MirrorNasDeletionToPhone(identity, listOf("content://m/1")),
            SyncAction.MirrorNasDeletionToPhone(videoIdentity, listOf("content://m/2")),
            SyncAction.MirrorPhoneDeletionToNas(
                Identities.of("IMG_3.jpg", 10L),
                listOf("/share/相册备份/Camera/IMG_3.jpg", "/share/相册备份/Camera/2023-04/IMG_3.jpg"),
                com.liangqing.photos.sync.DeletionSource.CULL_SESSION
            ),
            SyncAction.HoldForBulkGate(Identities.of("IMG_4.jpg", 10L), listOf("/x")),
            SyncAction.SkipUnresolved(Identities.of("IMG_5.jpg", 10L), com.liangqing.photos.sync.UnresolvedReason.NO_PHONE_URI),
            SyncAction.RewriteNasPaths(identity, setOf("/a"), setOf("/b"))
        )

        val preview = buildPreview(
            plan(actions),
            observedOf(
                phone("IMG_1.jpg", "content://m/1"),
                PhoneEntry(videoIdentity, "content://m/2", "DCIM/Camera/", MediaType.VIDEO, true, false)
            ),
            emptyList()
        )

        assertEquals(2, preview.phoneEntriesToTrash)
        assertEquals(1, preview.videos)
        assertEquals(1, preview.nasItemsToQuarantine)
        assertEquals(2, preview.nasPathsToMove)
        assertEquals(1, preview.heldForBulkGate)
        assertEquals(1, preview.unresolved)
        assertEquals(1, preview.movedOnly)
        assertTrue(preview.canExecute)
    }

    @Test
    fun duplicateUrisAcrossActionsAreCountedOnce() {
        val identity = Identities.of("IMG_1.jpg", 10L)
        val sameUri = "content://m/dup"

        val preview = buildPreview(
            plan(
                listOf(
                    SyncAction.MirrorNasDeletionToPhone(identity, listOf(sameUri)),
                    SyncAction.MirrorNasDeletionToPhone(identity, listOf(sameUri))
                )
            ),
            observedOf(phone("IMG_1.jpg", sameUri)),
            emptyList()
        )

        assertEquals("同一 URI 不能既算两次又让按钮显得更危险", 1, preview.phoneEntriesToTrash)
    }

    @Test
    fun scanProblemsArePassedThroughForThePreviewToListThem() {
        val problems = listOf("/Camera (empty reply)", "/DCIM (无 getcontentlength)")

        val preview = buildPreview(plan(emptyList()), observedOf(), problems)

        assertEquals(problems, preview.scanProblems)
        assertFalse(preview.canExecute)
    }
}
