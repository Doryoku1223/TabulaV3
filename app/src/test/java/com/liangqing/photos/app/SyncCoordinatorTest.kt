package com.liangqing.photos.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.liangqing.photos.index.LiangQingDatabase
import com.liangqing.photos.index.MediaIndexRepository
import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasCapabilities
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasItem
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.NasScanner
import com.liangqing.photos.phone.MediaRow
import com.liangqing.photos.phone.MediaRowSource
import com.liangqing.photos.phone.MediaTable
import com.liangqing.photos.phone.PhoneMediaSource
import com.liangqing.photos.sync.DeletionSource
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.PhoneDeletion
import com.liangqing.photos.sync.PhoneMediaDeleter
import com.liangqing.photos.sync.SyncExecutor
import com.liangqing.photos.sync.SyncPolicy
import com.liangqing.photos.sync.UriIdentityLookup
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 真仓储 + 真扫描器 + 真引擎 + 真执行器，只把线级（WebDAV 传输、MediaStore 游标、系统回收站）换成假的。
 * 目的是验证四个模块接起来之后语义仍然成立 —— 单测各自绿不代表接起来对。
 */
@RunWith(RobolectricTestRunner::class)
class SyncCoordinatorTest {

    private val photosRoot = NasPath.of("/share/相册备份")
    private val quarantineRoot = photosRoot.child("_liangqing_quarantine")

    private lateinit var db: LiangQingDatabase
    private lateinit var index: MediaIndexRepository

    private class FakeTransport : NasClient {
        var listings: Map<String, DirListing> = emptyMap()
        val moves = mutableListOf<Pair<String, String>>()

        override suspend fun listDirectory(path: NasPath) = listings[path.value] ?: DirListing.Found(emptyList())

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success


        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome {
            moves += source.value to destination.value
            return NasOutcome.Success
        }

        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath) = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private class FakeRows(var images: List<MediaRow> = emptyList()) : MediaRowSource {
        override fun query(table: MediaTable) = if (table == MediaTable.IMAGES) images else emptyList()
    }

    private class FakePhoneDeleter : PhoneMediaDeleter {
        val calls = mutableListOf<List<String>>()
        override suspend fun moveToTrash(uris: List<String>): PhoneDeletion {
            calls += uris
            return PhoneDeletion.Done
        }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LiangQingDatabase::class.java).build()
        index = MediaIndexRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun listingFor(dir: String, files: List<Pair<String, Long>>, subdirs: List<String> = emptyList()): DirListing {
        val self = NasItem(NasPath.of(dir), dir.substringAfterLast('/'), null, true, null)
        val subItems = subdirs.map { sub ->
            NasItem(NasPath.of(sub), sub.substringAfterLast('/'), null, isCollection = true, lastModified = null)
        }
        return DirListing.Found(
            listOf(self) + subItems + files.map { (name, size) ->
                NasItem(NasPath.of("$dir/$name"), name, size, false, null)
            }
        )
    }

    private fun nasHas(transport: FakeTransport, dir: String, vararg files: Pair<String, Long>) {
        transport.listings = transport.listings + (dir to listingFor(dir, files.toList()))
    }

    private fun phoneRow(name: String, size: Long, uri: String) =
        MediaRow(uri, name, size, "DCIM/Camera/", MediaType.IMAGE, isTrashed = false, isCloudPlaceholder = false)

    private fun coordinator(
        transport: FakeTransport,
        rows: FakeRows,
        phone: FakePhoneDeleter,
        policy: SyncPolicy
    ) = SyncCoordinator(
        index = index,
        nasScanner = NasScanner(transport),
        phoneSource = PhoneMediaSource(rows),
        executor = SyncExecutor(transport, phone, index, photosRoot, quarantineRoot),
        policy = { policy }
    )

    @Test
    fun deletionMadeOnNasTrashesThePhoneCopy() = runBlocking {
        val transport = FakeTransport()
        val rows = FakeRows(mutableListOf(phoneRow("a.jpg", 10L, "content://m/a")))
        val phone = FakePhoneDeleter()
        val bothSidesMirror = SyncPolicy.default().copy(phoneDelete = com.liangqing.photos.sync.PhoneDeletePolicy.MIRROR)
        val coordinator = coordinator(transport, rows, phone, bothSidesMirror)

        nasHas(transport, photosRoot.value, "a.jpg" to 10L)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        assertTrue("第一轮不该有任何删除", phone.calls.isEmpty())

        nasHas(transport, photosRoot.value)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        assertEquals(listOf(listOf("content://m/a")), phone.calls)
    }

    @Test
    fun culledPhotoIsQuarantinedOnNasAndTheLedgerEntryIsClosed() = runBlocking {
        val transport = FakeTransport()
        val images = mutableListOf(phoneRow("b.jpg", 20L, "content://m/b"))
        val rows = FakeRows(images)
        val phone = FakePhoneDeleter()
        val mirrorBothWays = SyncPolicy.default().copy(phoneDelete = com.liangqing.photos.sync.PhoneDeletePolicy.MIRROR)
        val coordinator = coordinator(transport, rows, phone, mirrorBothWays)

        nasHas(transport, photosRoot.value, "b.jpg" to 20L)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        val bIdentity = Identities.of("b.jpg", 20L)
        index.enqueue(bIdentity, DeletionSource.CULL_SESSION)
        images.clear()

        val proposed = coordinator.scanAndPlan(listOf(photosRoot))
        coordinator.apply(proposed)

        assertEquals(1, transport.moves.size)
        assertTrue(transport.moves.single().first.endsWith("/b.jpg"))
        Regex(".*/_liangqing_quarantine/\\d{4}-\\d{2}/b\\.jpg").let { re ->
            assertTrue("隔离路径应带年月层级，实际 ${transport.moves.single().second}", re.matches(transport.moves.single().second))
        }
        assertTrue("账本应已确认，不再重复补做", index.pendingDeletes().isEmpty())
        assertTrue("NAS 侧消失时才该碰手机回收站，此处不该", phone.calls.isEmpty())
    }

    @Test
    fun monthFolderReorganisationNeverDeletesAnything() = runBlocking {
        val transport = FakeTransport()
        val rows = FakeRows(mutableListOf(phoneRow("c.jpg", 30L, "content://m/c")))
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        nasHas(transport, photosRoot.value, "c.jpg" to 30L)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        val monthDir = "${photosRoot.value}/2023-04"
        transport.listings = mapOf(
            photosRoot.value to listingFor(photosRoot.value, emptyList(), subdirs = listOf(monthDir)),
            monthDir to listingFor(monthDir, listOf("c.jpg" to 30L))
        )
        val proposed = coordinator.scanAndPlan(listOf(photosRoot))
        val report = coordinator.apply(proposed)

        assertEquals(0, proposed.plan.counts.nasDeletedMirrorable)
        assertTrue(transport.moves.isEmpty())
        assertTrue(phone.calls.isEmpty())
        assertEquals(0, report.nasPathsMoved)
        assertEquals(setOf(monthDir + "/c.jpg"), index.loadBaseline().nasPathsByIdentity.getValue(Identities.of("c.jpg", 30L)))
    }

    @Test
    fun oneFlakyDirectoryFreezesTheWholeRound() = runBlocking {
        val transport = FakeTransport()
        val rows = FakeRows(mutableListOf(phoneRow("a.jpg", 10L, "content://m/a")))
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        nasHas(transport, photosRoot.value, "a.jpg" to 10L)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        transport.listings = mapOf(photosRoot.value to DirListing.Failed(attempts = 3, lastError = "empty reply"))
        val proposed = coordinator.scanAndPlan(listOf(photosRoot))
        val report = coordinator.apply(proposed)

        assertEquals(com.liangqing.photos.sync.AbortReason.INCOMPLETE_SCAN, proposed.plan.abort)
        assertTrue("扫描抖动时不得扔任何照片", phone.calls.isEmpty())
        assertTrue(transport.moves.isEmpty())
        assertEquals(false, report.baselineCommitted)
        assertEquals("基线必须保持原样", 1, index.nasRowCount())
        assertEquals(false, index.recentScans(1).first().complete)
    }

    @Test
    fun ourOwnTrashDoesNotComeBackAsAnUnknownUserDeletion() = runBlocking {
        val transport = FakeTransport()
        val rows = FakeRows(mutableListOf(phoneRow("a.jpg", 10L, "content://m/a")))
        val phone = FakePhoneDeleter()
        val mirrorBothWays = SyncPolicy.default().copy(phoneDelete = com.liangqing.photos.sync.PhoneDeletePolicy.MIRROR)
        val coordinator = coordinator(transport, rows, phone, mirrorBothWays)

        nasHas(transport, photosRoot.value, "a.jpg" to 10L)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        nasHas(transport, photosRoot.value)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))
        assertEquals(1, phone.calls.size)

        val thirdRound = coordinator.scanAndPlan(listOf(photosRoot))

        assertTrue(
            "我们自己扔进回收站的条目不能在下轮被当成用户删除再问一次",
            thirdRound.plan.actions.none {
                it is com.liangqing.photos.sync.SyncAction.MirrorPhoneDeletionToNas ||
                    it is com.liangqing.photos.sync.SyncAction.HoldForBulkGate
            }
        )
        assertEquals(1, phone.calls.size)
    }

    @Test
    fun massDisappearanceIsBlockedEvenOnARealisticBaseline() = runBlocking {
        val transport = FakeTransport()
        val images = (1..100).map { phoneRow("IMG_%03d.jpg".format(it), it.toLong(), "content://m/$it") }.toMutableList()
        val rows = FakeRows(images)
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        nasHas(transport, photosRoot.value, *(1..100).map { "IMG_%03d.jpg".format(it) to it.toLong() }.toTypedArray())
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        val wiped = FakeTransport()
        wiped.listings = mapOf(photosRoot.value to listingFor(photosRoot.value, emptyList()))
        val afterWipe = coordinator(wiped, rows, phone, SyncPolicy.default())

        val proposed = afterWipe.scanAndPlan(listOf(photosRoot))

        assertEquals(com.liangqing.photos.sync.AbortReason.SCALE_CIRCUIT_BREAKER, proposed.plan.abort)
        afterWipe.apply(proposed)
        assertTrue("规模熔断时一张都不能被扔", phone.calls.isEmpty())
        assertEquals("基线不能被污染", 100, index.nasRowCount())
    }

    /**
     * 上面那条测试停在"熔断且基线不动"，正是卡死状态。这条把出口补上：
     * 用户手动在 NAS 上清了一批 → 熔断 → rebase 承认消失 → 工具恢复可用，且手机一张没动。
     */
    @Test
    fun rebaseUnblocksTheToolAfterAManualNasCleanup() = runBlocking {
        val transport = FakeTransport()
        val images = (1..100).map { phoneRow("IMG_%03d.jpg".format(it), it.toLong(), "content://m/$it") }.toMutableList()
        val rows = FakeRows(images)
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        nasHas(transport, photosRoot.value, *(1..100).map { "IMG_%03d.jpg".format(it) to it.toLong() }.toTypedArray())
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        // 用户在 NAS 上手动清掉 20 张（阈值 = max(5, min(100*5%, 300)) = 5，必然熔断）。
        val kept = (21..100).map { "IMG_%03d.jpg".format(it) to it.toLong() }
        nasHas(transport, photosRoot.value, *kept.toTypedArray())

        val blocked = coordinator.scanAndPlan(listOf(photosRoot))
        assertEquals(com.liangqing.photos.sync.AbortReason.SCALE_CIRCUIT_BREAKER, blocked.plan.abort)

        val report = coordinator.rebase(blocked)

        assertTrue("rebase 不碰手机", phone.calls.isEmpty())
        assertTrue("rebase 不 MOVE 任何 NAS 文件", transport.moves.isEmpty())
        assertEquals(true, report.baselineCommitted)
        assertEquals(80, index.nasRowCount())

        val nextRound = coordinator.scanAndPlan(listOf(photosRoot))

        assertEquals("下一轮不该再算出那 20 项幽灵删除", null, nextRound.plan.abort)
        assertEquals(0, nextRound.plan.counts.nasDeletedMirrorable)
        assertTrue(nextRound.plan.actions.isEmpty())
    }

    @Test
    fun firstScanReportsTheHistoricalBacklog() = runBlocking {
        val transport = FakeTransport()
        val images = (1..8).map { phoneRow("IMG_%d.jpg".format(it), 10L + it, "content://m/$it") }.toMutableList()
        val rows = FakeRows(images)
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        // NAS 上 10 张、手机上只剩 8 张：那 2 张就是"手机早删了、NAS 没跟上"的历史积压。
        nasHas(transport, photosRoot.value, *(1..10).map { "IMG_%d.jpg".format(it) to 10L + it }.toTypedArray())

        val proposed = coordinator.scanAndPlan(listOf(photosRoot))

        assertEquals(2, proposed.backlog.nasOnly.size)
        assertEquals(0, proposed.backlog.phoneOnlyCount)
        assertEquals(1.0f, proposed.backlog.phoneMatchRate, 0.0001f)
        assertTrue(proposed.backlog.canCleanUp)
    }

    @Test
    fun backlogCleanupQuarantinesNasCopiesWithoutTouchingThePhone() = runBlocking {
        val transport = FakeTransport()
        val images = (1..8).map { phoneRow("IMG_%d.jpg".format(it), 10L + it, "content://m/$it") }.toMutableList()
        val rows = FakeRows(images)
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        nasHas(transport, photosRoot.value, *(1..10).map { "IMG_%d.jpg".format(it) to 10L + it }.toTypedArray())
        val proposed = coordinator.scanAndPlan(listOf(photosRoot))
        coordinator.apply(proposed)

        val report = coordinator.cleanBacklog(proposed)

        assertEquals(2, transport.moves.size)
        assertEquals(2, report.nasPathsMoved)
        assertTrue("积压清理只动 NAS", phone.calls.isEmpty())
        assertEquals(
            "搬走的应是手机上没有的那两张",
            setOf("IMG_9.jpg", "IMG_10.jpg"),
            transport.moves.map { it.first.substringAfterLast('/') }.toSet()
        )
        assertEquals(8, index.nasRowCount())
    }

    /** 没拿到照片权限时手机侧为空，整个 NAS 库都会看起来"手机删掉了" —— 必须挡下。 */
    @Test
    fun backlogCleanupIsRefusedWhenThePhoneSideIsEmpty() = runBlocking {
        val transport = FakeTransport()
        val rows = FakeRows(mutableListOf())
        val phone = FakePhoneDeleter()
        val coordinator = coordinator(transport, rows, phone, SyncPolicy.default())

        nasHas(transport, photosRoot.value, "a.jpg" to 10L, "b.jpg" to 11L)
        val proposed = coordinator.scanAndPlan(listOf(photosRoot))

        assertEquals(com.liangqing.photos.sync.BacklogBlock.PHONE_SIDE_EMPTY, proposed.backlog.block)

        coordinator.cleanBacklog(proposed)

        assertTrue("被挡下时一张都不能搬", transport.moves.isEmpty())
    }

    @Test
    fun uriOnlyCullStillQuarantinesThroughTheIndexLookup() = runBlocking {
        val transport = FakeTransport()
        val images = mutableListOf(phoneRow("d.jpg", 40L, "content://m/d"))
        val rows = FakeRows(images)
        val phone = FakePhoneDeleter()
        val mirrorBothWays = SyncPolicy.default().copy(phoneDelete = com.liangqing.photos.sync.PhoneDeletePolicy.MIRROR)
        val coordinator = coordinator(transport, rows, phone, mirrorBothWays)

        nasHas(transport, photosRoot.value, "d.jpg" to 40L)
        coordinator.apply(coordinator.scanAndPlan(listOf(photosRoot)))

        val pipeline = com.liangqing.photos.sync.DeletePipeline(index, index as UriIdentityLookup)
        val recorded = pipeline.recordCullByUris(listOf("content://m/d"))
        images.clear()

        assertEquals("URI 应能从索引回查到身份", 1, recorded.recorded)

        val proposed = coordinator.scanAndPlan(listOf(photosRoot))
        coordinator.apply(proposed)

        assertEquals(1, transport.moves.size)
        assertTrue(transport.moves.single().first.endsWith("/d.jpg"))
    }
}
