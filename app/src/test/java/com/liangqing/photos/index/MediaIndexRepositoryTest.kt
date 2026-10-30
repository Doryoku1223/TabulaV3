package com.liangqing.photos.index

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.liangqing.photos.sync.DeletionSource
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.PhoneEntry
import com.liangqing.photos.sync.ScanRun
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaIndexRepositoryTest {

    private lateinit var db: LiangQingDatabase
    private lateinit var repo: MediaIndexRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LiangQingDatabase::class.java).build()
        repo = MediaIndexRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun identity(name: String, size: Long = 100L): Identity = Identities.of(name, size)

    private fun phone(name: String, size: Long = 100L, uri: String = "content://m/$name", path: String = "DCIM/Camera/") =
        PhoneEntry(
            identity = identity(name, size),
            uri = uri,
            relativePath = path,
            mediaType = MediaType.IMAGE,
            isLocalEntity = true,
            isTrashed = false
        )

    private fun observed(
        scanId: Long = 1L,
        complete: Boolean = true,
        nas: Map<Identity, Set<String>> = emptyMap(),
        phones: List<PhoneEntry> = emptyList()
    ) = ObservedState(
        scanRun = ScanRun(scanId, complete),
        nasPathsByIdentity = nas,
        phoneByIdentity = phones.groupBy { it.identity }
    )

    @Test
    fun emptyDatabaseLoadsAnEmptyBaseline() = runBlocking {
        val baseline = repo.loadBaseline()

        assertEquals(emptyMap<Any, Any>(), baseline.nasPathsByIdentity)
        assertEquals(emptyList<Any>(), baseline.pending)
    }

    @Test
    fun committedSnapshotRoundTripsExactly() = runBlocking {
        val nas = mapOf(
            identity("IMG_1.jpg") to setOf("/Camera/IMG_1.jpg"),
            identity("IMG_2.jpg") to setOf("/Camera/2023-04/IMG_2.jpg")
        )
        val phones = listOf(phone("IMG_1.jpg"), phone("IMG_2.jpg"))

        assertTrue(repo.commitObserved(observed(nas = nas, phones = phones)))

        val loaded = repo.loadBaseline()
        assertEquals(nas, loaded.nasPathsByIdentity)
        assertEquals(phones.toSet(), loaded.phoneByIdentity.values.flatten().toSet())
    }

    @Test
    fun multiCopyIdentityKeepsEveryPath() = runBlocking {
        val mvimg = identity("MVIMG_20230410_090611.jpg", 7_581_110L)
        val paths = setOf("/Camera/MVIMG_20230410_090611.jpg", "/Camera/2023-04/MVIMG_20230410_090611.jpg")

        repo.commitObserved(observed(nas = mapOf(mvimg to paths)))

        assertEquals(paths, repo.loadBaseline().nasPathsByIdentity[mvimg])
        assertEquals("两个副本应是两行，而不是被合并成一行", 2, repo.nasRowCount())
    }

    @Test
    fun severalPhoneCopiesOfOneIdentityAreAllKept() = runBlocking {
        val identity = identity("IMG_1.jpg")
        val phones = listOf(
            phone("IMG_1.jpg", uri = "content://m/1", path = "DCIM/Camera/"),
            phone("IMG_1.jpg", uri = "content://m/2", path = "Pictures/Backup/")
        )

        repo.commitObserved(observed(nas = mapOf(identity to setOf("/Camera/IMG_1.jpg")), phones = phones))

        assertEquals(
            setOf("content://m/1", "content://m/2"),
            repo.loadBaseline().phoneByIdentity.getValue(identity).map { it.uri }.toSet()
        )
        assertEquals(2, repo.phoneRowCount())
    }

    @Test
    fun incompleteScanIsRefusedAndLeavesBaselineUntouched() = runBlocking {
        repo.commitObserved(observed(scanId = 1L, nas = mapOf(identity("a.jpg") to setOf("/Camera/a.jpg"))))

        val refused = repo.commitObserved(
            observed(scanId = 2L, complete = false, nas = mapOf(identity("b.jpg") to setOf("/Camera/b.jpg")))
        )

        assertFalse("不完整扫描不得写入基线", refused)
        assertEquals(mapOf(identity("a.jpg") to setOf("/Camera/a.jpg")), repo.loadBaseline().nasPathsByIdentity)
    }

    @Test
    fun newerCommitReplacesStalePathsSoMovesAndDeletionsAreReflected() = runBlocking {
        val identity = identity("IMG_1.jpg")
        repo.commitObserved(observed(scanId = 1L, nas = mapOf(identity to setOf("/Camera/2023-04/IMG_1.jpg"))))

        repo.commitObserved(observed(scanId = 2L, nas = mapOf(identity to setOf("/Camera/IMG_1.jpg"))))

        assertEquals(setOf("/Camera/IMG_1.jpg"), repo.loadBaseline().nasPathsByIdentity[identity])
        assertEquals(1, repo.nasRowCount())
    }

    @Test
    fun identityPresentInBothScansIsNotLostByTheCleanupPass() = runBlocking {
        val identity = identity("IMG_1.jpg")
        val paths = setOf("/Camera/IMG_1.jpg", "/Camera/2023-04/IMG_1.jpg")
        repo.commitObserved(observed(scanId = 1L, nas = mapOf(identity to paths)))

        // 同一快照再提交一轮（scanId 变了但内容相同），清理旧扫描不能把新行一起删掉。
        assertTrue(repo.commitObserved(observed(scanId = 2L, nas = mapOf(identity to paths))))

        assertEquals(paths, repo.loadBaseline().nasPathsByIdentity[identity])
        assertEquals(2, repo.nasRowCount())
    }

    /**
     * 同一轮扫描里 `apply → rebase → cleanBacklog` 会连续提交同一个 scanId。
     * `deleteExceptScan` 对自己这一轮的行无效，被隔离掉的条目会永远赖在基线里。
     */
    @Test
    fun committingTheSameScanTwiceReplacesRatherThanAccumulates() = runBlocking {
        val a = identity("a.jpg")
        val b = identity("b.jpg")

        repo.commitObserved(
            observed(scanId = 5L, nas = mapOf(a to setOf("/Camera/a.jpg"), b to setOf("/Camera/b.jpg")))
        )
        repo.commitObserved(observed(scanId = 5L, nas = mapOf(a to setOf("/Camera/a.jpg"))))

        assertEquals(1, repo.nasRowCount())
        assertEquals(setOf(a), repo.loadBaseline().nasPathsByIdentity.keys)
    }

    @Test
    fun enqueueingTheSamePendingDeleteTwiceYieldsOneRow() = runBlocking {
        val identity = identity("IMG_1.jpg")

        repo.enqueue(identity, DeletionSource.CULL_SESSION)
        repo.enqueue(identity, DeletionSource.CULL_SESSION)

        assertEquals(1, repo.pendingDeletes().size)
    }

    @Test
    fun confirmedPendingDisappearsFromTheBaseline() = runBlocking {
        val identity = identity("IMG_1.jpg")
        repo.enqueue(identity, DeletionSource.CULL_SESSION)

        repo.markPendingConfirmed(identity)

        assertEquals(emptyList<Any>(), repo.pendingDeletes())
        assertEquals(emptyList<Any>(), repo.loadBaseline().pending)
    }

    @Test
    fun scanHistoryKeepsFailedPathsForDiagnosingFlapping() = runBlocking {
        val id = repo.beginScan(startedAt = 1L)
        repo.finishScan(id, finishedAt = 2L, complete = false, failedPaths = listOf("/Camera", "/DCIM/2026-10"))

        val history = repo.recentScans(limit = 5)

        assertEquals(1, history.size)
        assertEquals(false, history.first().complete)
        assertEquals(listOf("/Camera", "/DCIM/2026-10"), history.first().failedPaths.lines())
    }

    @Test
    fun clearIndexWipesBothSidesButKeepsTheLedger() = runBlocking {
        val identity = identity("IMG_1.jpg")
        repo.commitObserved(observed(nas = mapOf(identity to setOf("/Camera/IMG_1.jpg")), phones = listOf(phone("IMG_1.jpg"))))
        repo.enqueue(identity, DeletionSource.CULL_SESSION)

        repo.clearIndex()

        assertEquals(0, repo.nasRowCount())
        assertEquals(0, repo.phoneRowCount())
        assertEquals("重扫前的待删账本必须存活", 1, repo.pendingDeletes().size)
    }

    @Test
    fun trashedAndCloudFlagsSurviveTheRoundTrip() = runBlocking {
        val trashed = PhoneEntry(identity("IMG_t.jpg", 5L), "content://m/t", "DCIM/Camera/", MediaType.IMAGE, true, true)
        val cloud = PhoneEntry(identity("IMG_c.jpg", 6L), "content://m/c", "DCIM/Camera/", MediaType.IMAGE, false, false)

        repo.commitObserved(observed(phones = listOf(trashed, cloud)))

        val loaded = repo.loadBaseline()
        assertEquals(true, loaded.phoneByIdentity.getValue(identity("IMG_t.jpg", 5L)).single().isTrashed)
        assertEquals(false, loaded.phoneByIdentity.getValue(identity("IMG_c.jpg", 6L)).single().isLocalEntity)
    }

    @Test
    fun identityKeysResolveFromIndexedUrisAndUnknownUrisAreAbsent() = runBlocking {
        repo.commitObserved(
            observed(nas = mapOf(identity("IMG_1.jpg") to setOf("/Camera/IMG_1.jpg")), phones = listOf(phone("IMG_1.jpg", uri = "content://m/known")))
        )

        val resolved = repo.identityKeysFor(listOf("content://m/known", "content://m/unknown"))

        assertEquals(mapOf("content://m/known" to identity("IMG_1.jpg").key), resolved)
    }

    @Test
    fun uriLookupChunksLargeBatchesSoInClauseNeverOverflows() = runBlocking {
        val names = (1..1200).map { String.format("IMG_%04d.jpg", it) }
        val phones = names.map { phone(it, size = it.hashCode().toLong(), uri = "content://m/${it}") }
        repo.commitObserved(observed(phones = phones))

        val resolved = repo.identityKeysFor(names.map { "content://m/$it" })

        assertEquals(1200, resolved.size)
    }

    @Test
    fun videoEntriesSurviveTheRoundTrip() = runBlocking {
        val video = PhoneEntry(
            identity = identity("VID_1.mp4", 900L),
            uri = "content://v/1",
            relativePath = "DCIM/Camera/",
            mediaType = MediaType.VIDEO,
            isLocalEntity = true,
            isTrashed = false
        )

        repo.commitObserved(observed(phones = listOf(video)))

        assertEquals(MediaType.VIDEO, repo.loadBaseline().phoneByIdentity.getValue(identity("VID_1.mp4", 900L)).single().mediaType)
    }
}
