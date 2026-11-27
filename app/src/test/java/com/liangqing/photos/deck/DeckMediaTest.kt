package com.liangqing.photos.deck

import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.PhoneOnlyItem
import com.liangqing.photos.sync.SizeMismatchItem
import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NAS 四个清单并入牌堆的**处置语义**。
 *
 * 最要紧的一条：**隔离区项上滑永远是"放回"，不是"再删一次"**。
 * 隔离区里已经是删过一次的东西，再删就是永久删除，而牌堆里没有第二次确认的机会 ——
 * 这条规则写错一次，用户的文件就没了。
 */
class DeckMediaTest {

    private val report = BacklogReport(
        nasOnly = listOf(
            NasOnlyItem(Identity("a.jpg@100"), listOf("/nas/a.jpg"), 100L, 5_000L)
        ),
        phoneOnlyCount = 1,
        phoneOnly = listOf(
            PhoneOnlyItem(
                identity = Identity("b.mp4@200"),
                uris = listOf("content://media/external/video/media/200"),
                relativePaths = listOf("DCIM/Camera/"),
                mediaType = MediaType.VIDEO,
                takenAtMillis = 7_000L
            )
        ),
        sizeMismatch = listOf(
            SizeMismatchItem(
                displayName = "c.jpg",
                nasIdentity = Identity("c.jpg@300"),
                nasPaths = listOf("/nas/c.jpg"),
                nasSizeBytes = 300L,
                phoneIdentity = Identity("c.jpg@301"),
                phoneUris = listOf("content://media/external/images/media/301"),
                phoneSizeBytes = 400L,
                phoneRelativePaths = listOf("DCIM/Camera/"),
                isVideo = false,
                timeMillis = 9_000L
            )
        ),
        alignedCount = 0,
        phoneTotal = 2,
        nasTotal = 2,
        block = null
    )

    @Test
    fun phoneSideItemsCarryRelativePathsForViewerFacts() {
        // r667（用户报障：手机独有的 EXIF 位置不是手机上的位置）：
        // 手机侧相对目录必须随 DeckMedia 带进查看器；否则只能拿 content:// URI 冒充路径。
        val items = DeckMediaSource.fromBacklog(report)
        val phoneOnly = items.first { it.source == DeckSource.PHONE_ONLY }
        assertEquals(listOf("DCIM/Camera/"), phoneOnly.phoneRelativePaths)
        val mismatch = items.first { it.source == DeckSource.SIZE_MISMATCH }
        assertEquals(listOf("DCIM/Camera/"), mismatch.phoneRelativePaths)
    }

    // ---------- 上滑语义 ----------

    // r665（用户 2026-11-20 拍板，明确覆盖旧红线）：隔离区上滑 = 从 NAS 彻底删除，
// 界面必须先二次确认；「放回原位」仍可在隔离区页面里做。
    @Test
    fun quarantineSwipeDeletesWithConfirmation() {
        assertEquals(
            DisposalAction.DELETE_QUARANTINE,
            DeckDisposal.actionFor(DeckSource.QUARANTINE)
        )
        // task: deckdisposal-i18n —— 改钉资源键（R 是 Int 常量，纯 JVM 可直接比）。
        assertEquals(R.string.deck_disposal_delete_forever_confirm, DeckDisposal.labelResFor(DeckSource.QUARANTINE))
    }

    @Test
    fun nasSideItemsAreQuarantinedNotDeleted() {
        assertEquals(DisposalAction.QUARANTINE_NAS, DeckDisposal.actionFor(DeckSource.NAS_ONLY))
        assertEquals(DisposalAction.QUARANTINE_NAS, DeckDisposal.actionFor(DeckSource.SIZE_MISMATCH))
        assertEquals(R.string.deck_disposal_nas_to_quarantine, DeckDisposal.labelResFor(DeckSource.NAS_ONLY))
    }

    @Test
    fun phoneSideItemsGoToTheSystemTrash() {
        assertEquals(DisposalAction.TRASH_PHONE, DeckDisposal.actionFor(DeckSource.PHONE_ONLY))
        assertEquals(DisposalAction.TRASH_PHONE, DeckDisposal.actionFor(DeckSource.LOCAL))
    }

    // r666（用户拍板）：隔离区条目下滑 = 放回原位。
    @Test
    fun keepLabelOnQuarantineSaysRestore() {
        assertEquals(R.string.deck_disposal_restore, DeckDisposal.keepLabelResFor(DeckSource.QUARANTINE))
        assertEquals(R.string.deck_disposal_keep, DeckDisposal.keepLabelResFor(DeckSource.NAS_ONLY))
    }

    // ---------- 清单 → 牌堆 ----------

    @Test
    fun backlogBecomesDeckItemsInAStableOrder() {
        val items = DeckMediaSource.fromBacklog(report)

        assertEquals(3, items.size)
        assertEquals(
            listOf(DeckSource.NAS_ONLY, DeckSource.PHONE_ONLY, DeckSource.SIZE_MISMATCH),
            items.map { it.source }
        )
    }

    @Test
    fun videoIsDetectedFromTheExtension() {
        val phoneVideo = DeckMediaSource.fromBacklog(report).first { it.source == DeckSource.PHONE_ONLY }

        assertTrue(phoneVideo.isVideo)
        assertTrue(DeckMediaSource.isVideoKey("clip.mp4@1"))
        assertFalse(DeckMediaSource.isVideoKey("photo.jpg@1"))
        assertFalse(DeckMediaSource.isVideoKey("noext@1"))
    }

    @Test
    fun quarantineItemsCarryTheirRestorePath() {
        val items = DeckMediaSource.fromBacklog(
            report,
            quarantine = listOf(
                QuarantinedRef(
                    key = "q.jpg@9",
                    displayName = "q.jpg",
                    isVideo = false,
                    path = "/nas/quarantine/q.jpg",
                    restorePath = "/nas/photos/q.jpg",
                    sizeBytes = 9L
                )
            )
        )
        val q = items.last()

        assertEquals(DeckSource.QUARANTINE, q.source)
        assertEquals("/nas/photos/q.jpg", q.restorePath)
        assertEquals("/nas/quarantine/q.jpg", q.primaryNasPath)
    }

    @Test
    fun eachSourceOnlyCarriesTheSideItOwns() {
        val items = DeckMediaSource.fromBacklog(report)

        val nasOnly = items.first { it.source == DeckSource.NAS_ONLY }
        assertTrue("NAS 独有项不该带手机 URI", nasOnly.phoneUris.isEmpty())
        assertEquals("/nas/a.jpg", nasOnly.primaryNasPath)

        val phoneOnly = items.first { it.source == DeckSource.PHONE_ONLY }
        assertTrue("手机独有项不该带 NAS 路径", phoneOnly.nasPaths.isEmpty())
        assertEquals(1, phoneOnly.phoneUris.size)

        val mismatch = items.first { it.source == DeckSource.SIZE_MISMATCH }
        assertEquals("大小不同两边都带，才能分别处置", 1, mismatch.nasPaths.size)
        assertEquals(1, mismatch.phoneUris.size)
    }
}
