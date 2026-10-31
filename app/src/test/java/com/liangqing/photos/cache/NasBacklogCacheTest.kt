package com.liangqing.photos.cache

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.PhoneOnlyItem
import com.liangqing.photos.sync.SizeMismatchItem
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 清单缓存。最要紧的一条：**写进去再读回来必须一模一样** ——
 * 数量对不上是这类功能里最难查的 bug（界面上只会显示"少了 3 个"）。
 */
@RunWith(RobolectricTestRunner::class)
class NasBacklogCacheTest {

    private lateinit var db: NasBacklogCacheDatabase
    private lateinit var cache: NasBacklogCacheRepository
    private var now = 1_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NasBacklogCacheDatabase::class.java).build()
        cache = NasBacklogCacheRepository(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleReport() = BacklogReport(
        nasOnly = listOf(
            NasOnlyItem(Identity("a.jpg@100"), listOf("/nas/a.jpg"), 100L, 5_000L),
            NasOnlyItem(Identity("b.jpg@200"), listOf("/nas/b.jpg", "/nas/month/b.jpg"), 200L, null)
        ),
        phoneOnlyCount = 1,
        phoneOnly = listOf(
            PhoneOnlyItem(
                identity = Identity("c.jpg@300"),
                uris = listOf("content://media/external/images/media/300"),
                relativePaths = listOf("DCIM/Camera/"),
                mediaType = MediaType.IMAGE,
                takenAtMillis = 7_000L
            )
        ),
        sizeMismatch = listOf(
            SizeMismatchItem(
                displayName = "d.jpg",
                nasIdentity = Identity("d.jpg@400"),
                nasPaths = listOf("/nas/d.jpg"),
                nasSizeBytes = 400L,
                phoneIdentity = Identity("d.jpg@401"),
                phoneUris = listOf("content://media/external/images/media/401"),
                phoneSizeBytes = 500L,
                phoneRelativePaths = listOf("DCIM/Camera/"),
                isVideo = false,
                timeMillis = 9_000L
            )
        ),
        alignedCount = 10,
        phoneTotal = 12,
        nasTotal = 13,
        block = null
    )

    @Test
    fun roundTripKeepsEveryListAndCount() = runBlocking {
            cache.save("scope", sampleReport())

            val loaded = cache.load("scope")!!

            assertEquals(2, loaded.nasOnly.size)
            assertEquals(1, loaded.phoneOnly.size)
            assertEquals(1, loaded.sizeMismatch.size)
            assertEquals(10, loaded.alignedCount)
            assertEquals(12, loaded.phoneTotal)
            assertEquals(13, loaded.nasTotal)
            assertEquals("d.jpg", loaded.sizeMismatch.single().displayName)
    }

    @Test
    fun multiPathIdentitySurvivesTheRoundTrip() = runBlocking {
            cache.save("scope", sampleReport())
            val twoPaths = cache.load("scope")!!.nasOnly.first { it.identity.key == "b.jpg@200" }

            assertEquals(listOf("/nas/b.jpg", "/nas/month/b.jpg"), twoPaths.paths)
            assertNull("拿不到修改时间就该是 null，不能编一个 0", twoPaths.lastModifiedMillis)
    }

    @Test
    fun unknownTimeStaysUnknown() = runBlocking {
            cache.save("scope", sampleReport())
            val known = cache.load("scope")!!.nasOnly.first { it.identity.key == "a.jpg@100" }

            assertEquals(5_000L, known.lastModifiedMillis)
    }

    @Test
    fun savingAgainReplacesInsteadOfMerging() = runBlocking {
            cache.save("scope", sampleReport())
            // 第二次扫描只发现一条：旧的两条必须消失，否则"已经处理掉的"会永远留在清单里。
            cache.save(
                "scope",
                sampleReport().copy(nasOnly = listOf(NasOnlyItem(Identity("only.jpg@9"), listOf("/nas/only.jpg"), 9L)))
            )

            assertEquals(1, cache.load("scope")!!.nasOnly.size)
            assertEquals("only.jpg@9", cache.load("scope")!!.nasOnly.single().identity.key)
    }

    @Test
    fun scopeKeySeparatesDifferentNas() = runBlocking {
            cache.save("nas-a", sampleReport())

            assertNull("换了一台 NAS 就不该看到旧清单", cache.load("nas-b"))
    }

    @Test
    fun freshCacheIsNotStaleAndOldOneIs() = runBlocking {
            assertTrue("没有缓存时必须刷新", cache.isStale("scope"))
            cache.save("scope", sampleReport())
            assertFalse(cache.isStale("scope", nowMillis = now + 60_000))

            assertTrue(
                "超过有效期就该重新对齐",
                cache.isStale("scope", nowMillis = now + NasBacklogCacheRepository.DEFAULT_MAX_AGE_MILLIS + 1)
            )
    }

    @Test
    fun incompleteScanIsCachedAsBlocked() = runBlocking {
            cache.save("scope", sampleReport().copy(block = com.liangqing.photos.sync.BacklogBlock.SCAN_INCOMPLETE))

            val loaded = cache.load("scope")!!
            assertEquals(com.liangqing.photos.sync.BacklogBlock.SCAN_INCOMPLETE, loaded.block)
            assertFalse("残缺扫描的清单不能给处置入口", loaded.canCleanUp)
    }

    @Test
    fun videoFlagSurvives() = runBlocking {
            cache.save("scope", sampleReport().copy(sizeMismatch = sampleReport().sizeMismatch.map { it.copy(isVideo = true) }))

            assertTrue(cache.load("scope")!!.sizeMismatch.single().isVideo)
    }
}
