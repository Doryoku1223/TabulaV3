package com.liangqing.photos.cache

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.liangqing.photos.nas.DirSnapshot
import com.liangqing.photos.nas.NasItem
import com.liangqing.photos.nas.NasPath
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 目录快照缓存（B′ 增量扫描）。
 *
 * 与积压缓存同理：**写进去读回来必须一模一样** —— 快照少一个文件，下一轮就会少一个身份，
 * 规划器把它读成"NAS 上删了"，进而提议删手机上的原件。这里钉的就是不许丢。
 */
@RunWith(RobolectricTestRunner::class)
class NasScanSnapshotCacheTest {

    private lateinit var db: NasBacklogCacheDatabase
    private lateinit var repo: NasScanSnapshotRepository

    private val scope = "http://nas|sata11|网盘备份/手机/相册"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NasBacklogCacheDatabase::class.java).build()
        repo = NasScanSnapshotRepository(db.snapshotDao())
    }

    @After
    fun tearDown() = db.close()

    private fun file(p: String, size: Long) = NasItem(
        path = NasPath.of(p),
        displayName = p.substringAfterLast('/'),
        sizeBytes = size,
        isCollection = false,
        lastModified = "Wed, 09 Oct 2024 10:13:38 GMT"
    )

    @Test
    fun `快照写进去读回来一模一样`() = runBlocking {
        val monthPath = "/Camera/2024-10"
        val month = NasPath.of(monthPath)
        val written = mapOf(
            NasPath.of("/Camera") to DirSnapshot(1_700_000_000_000L, listOf(file("/Camera/IMG_root.jpg", 100L))),
            month to DirSnapshot(1_700_000_001_000L, listOf(file("$monthPath/IMG_a.jpg", 200L), file("$monthPath/IMG_b.jpg", 300L)))
        )

        repo.save(scope, written)
        val loaded = repo.load(scope)

        assertEquals(written, loaded)
    }

    @Test
    fun `零文件的目录也要留得住，否则相册目录本身永远剪不动`() = runBlocking {
        // 真实结构里相册目录通常不放文件，照片都在月份子目录 —— 它丢了就等于剪枝收益归零。
        val album = NasPath.of("/Camera")
        repo.save(scope, mapOf(album to DirSnapshot(1_700_000_000_000L, emptyList())))

        val loaded = repo.load(scope)
        assertEquals(mapOf(album to DirSnapshot(1_700_000_000_000L, emptyList())), loaded)
    }

    @Test
    fun `整份替换：这轮没再出现的目录不能留下旧快照`() = runBlocking {
        val stalePath = "/Camera/2023-04"
        val stale = NasPath.of(stalePath)
        repo.save(scope, mapOf(stale to DirSnapshot(1L, listOf(file("$stalePath/IMG_old.jpg", 1L)))))
        repo.save(scope, mapOf(NasPath.of("/Camera") to DirSnapshot(2L, emptyList())))

        val loaded = repo.load(scope)
        assertTrue("旧目录的快照还留着，下轮会被误剪", !loaded.containsKey(stale))
        assertEquals(setOf("/Camera"), loaded.keys.map { it.value }.toSet())
    }

    @Test
    fun `换了 NAS 或备份根，旧快照不能串用`() = runBlocking {
        repo.save(scope, mapOf(NasPath.of("/Camera") to DirSnapshot(1L, listOf(file("/Camera/IMG_a.jpg", 1L)))))

        assertEquals(0, repo.load("http://other-nas|sata9|别的目录").size)
        assertEquals(1, repo.load(scope).size)
    }

    @Test
    fun `清空只影响本作用域`() = runBlocking {
        val other = "http://nas|sata11|另一个相册备份"
        repo.save(scope, mapOf(NasPath.of("/A") to DirSnapshot(1L, emptyList())))
        repo.save(other, mapOf(NasPath.of("/B") to DirSnapshot(1L, emptyList())))

        repo.clear(scope)

        assertEquals(0, repo.load(scope).size)
        assertEquals(1, repo.load(other).size)
    }

    /** r171：约 3 万行每轮全量 delete+insert；目录状态没变时应当一次都不写。 */
    @Test
    fun `相同的快照不重写数据库，内容变了才写`() = runBlocking {
        val snapshot = mapOf(
            NasPath.of("/Camera") to DirSnapshot(1_700_000_000_000L, listOf(file("/Camera/IMG_a.jpg", 100L))),
            NasPath.of("/Camera/2024-10") to DirSnapshot(1_700_000_001_000L, listOf(file("/Camera/2024-10/IMG_b.jpg", 200L)))
        )

        assertTrue(repo.save(scope, snapshot))
        assertFalse("内容一模一样就不该再重写 3 万行", repo.save(scope, snapshot))
        assertEquals(snapshot, repo.load(scope))

        val changed = snapshot.toMutableMap().apply {
            put(NasPath.of("/Camera/2024-10"), DirSnapshot(1_700_000_009_000L, emptyList()))
        }
        assertTrue(repo.save(scope, changed))
        assertEquals(changed, repo.load(scope))
    }

    /** r267：scopeKey 含 endpoint/共享名/备份根，换一次配置就多留一份约 3 万行的孤儿。 */
    @Test
    fun `保存新作用域时旧作用域的快照被收掉`() = runBlocking {
        val other = "http://other-nas|sata9|别的目录"
        repo.save(scope, mapOf(
            NasPath.of("/Camera") to DirSnapshot(1L, listOf(file("/Camera/IMG_a.jpg", 1L)))
        ))
        assertEquals(1, repo.load(scope).size)

        repo.save(other, mapOf(
            NasPath.of("/Camera") to DirSnapshot(2L, listOf(file("/Camera/IMG_b.jpg", 2L)))
        ))

        assertEquals(0, db.snapshotDao().dirs(scope).size)
        assertEquals(0, db.snapshotDao().files(scope).size)
        assertEquals(1, repo.load(other).size)
        assertEquals(1, db.snapshotDao().files(other).size)
    }

    /** 清理放在 save 最前面：连「内容相同直接跳过写」那一支也要收孤儿。 */
    @Test
    fun `内容相同跳过写时也会收掉旧作用域`() = runBlocking {
        val other = "http://other-nas|sata9|别的目录"
        val snapshot = mapOf(NasPath.of("/Camera") to DirSnapshot(1L, emptyList()))
        assertTrue(repo.save(scope, snapshot))
        assertTrue(repo.save(other, snapshot))
        assertFalse(repo.save(other, snapshot))

        assertEquals(0, db.snapshotDao().dirs(scope).size)
        assertEquals(1, repo.load(other).size)
    }
}
