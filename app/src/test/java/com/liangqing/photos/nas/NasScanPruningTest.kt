package com.liangqing.photos.nas

import com.liangqing.photos.sync.Identities
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B′ 目录级剪枝（spec 103）。
 *
 * 这里最要紧的一条不是"省了多少次 PROPFIND"，而是**跳过目录后结果必须和真扫一遍逐项相同**。
 * 少一个身份，规划器就会把它读成"NAS 上已经没有了"，进而提议删手机上的原件 ——
 * 剪枝的收益是秒级，代价是照片，所以判定和回放都要钉死。
 */
private const val T1 = "Wed, 09 Oct 2024 10:13:38 GMT"
private const val T2 = "Fri, 11 Oct 2024 08:00:00 GMT"

private fun dirWithSelf(p: String, selfMtime: String?, vararg items: NasItem) = p to DirListing.Found(
    listOf(NasItem(NasPath.of(p), p.substringAfterLast('/'), null, true, selfMtime)) + items
)

private fun fileAt(p: String, size: Long, mtime: String? = T1) = NasItem(
    path = NasPath.of(p),
    displayName = p.substringAfterLast('/'),
    sizeBytes = size,
    isCollection = false,
    lastModified = mtime
)

private fun collectionAt(p: String, mtime: String?) =
    NasItem(NasPath.of(p), p.substringAfterLast('/'), null, true, mtime)

class NasScanPruningTest {

    /** 记录每个目录被列了几次 —— 剪枝是否生效就看这个。 */
    private class CountingClient(
        private val directories: Map<NasPath, DirListing>
    ) : NasClient {
        val listed = mutableMapOf<NasPath, Int>()

        override suspend fun listDirectory(path: NasPath): DirListing {
            listed[path] = (listed[path] ?: 0) + 1
            return directories[path] ?: DirListing.Found(emptyList())
        }

        override suspend fun delete(path: NasPath) = NasOutcome.Success
        override suspend fun move(source: NasPath, destination: NasPath) = NasOutcome.Success
        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath) = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private fun scannerWith(directories: Map<String, DirListing>): Pair<NasScanner, CountingClient> {
        val client = CountingClient(directories.mapKeys { NasPath.of(it.key) })
        return NasScanner(client) to client
    }

    private val monthDir = "/Camera/2024-10"

    private fun tree(monthMtime: String) = mapOf(
        dirWithSelf("/Camera", T1, fileAt("/Camera/IMG_root.jpg", 100L), collectionAt(monthDir, monthMtime)),
        dirWithSelf(monthDir, monthMtime, fileAt("$monthDir/IMG_oct.jpg", 200L))
    )

    @Test
    fun `首轮没有快照时全部列一遍，并记下每个目录的快照`() = runBlocking {
        val (scanner, client) = scannerWith(tree(T1))

        val first = scanner.scan(listOf(NasPath.of("/Camera")))

        assertEquals(listOf(NasPath.of("/Camera"), NasPath.of(monthDir)), client.listed.keys.toList())
        assertEquals(0, first.directoriesPruned)
        assertEquals(2, first.mediaFiles)
        // 快照要带上目录自己的 mtime，下一轮才有比对依据。
        assertEquals(NasDates.parseMillis(T1), first.snapshots[NasPath.of(monthDir)]?.mtimeMillis)
        assertEquals(1, first.snapshots[NasPath.of(monthDir)]?.entries?.size)
    }

    @Test
    fun `mtime 未变的目录第二轮不再列，且结果与首轮逐项一致`() = runBlocking {
        val (scannerA, clientA) = scannerWith(tree(T1))
        val full = scannerA.scan(listOf(NasPath.of("/Camera")))

        val (scannerB, clientB) = scannerWith(tree(T1))
        val pruned = scannerB.scan(listOf(NasPath.of("/Camera")), snapshots = full.snapshots)

        assertEquals("月份目录被重复列了", null, clientB.listed[NasPath.of(monthDir)])
        assertEquals(1, pruned.directoriesPruned)
        // r172：名单和计数必须是同一批目录，否则界面会出现「跳过 320 个」却只列 37 个。
        assertEquals(pruned.directoriesPruned, pruned.prunedRoots.size)
        assertEquals(listOf(monthDir), pruned.prunedRoots)
        // 关键断言：跳过 ≠ 少内容。
        assertEquals(full.identities, pruned.identities)
        assertEquals(full.mediaFiles, pruned.mediaFiles)
        assertEquals(full.lastModifiedByIdentity, pruned.lastModifiedByIdentity)
        assertTrue(pruned.isComplete)
    }

    @Test
    fun `mtime 变新时必须重列`() = runBlocking {
        val (scannerA, _) = scannerWith(tree(T1))
        val full = scannerA.scan(listOf(NasPath.of("/Camera")))

        // 月份目录里加了张新照片 → 它的 mtime 推进。
        val changed = mapOf(
            dirWithSelf("/Camera", T1, fileAt("/Camera/IMG_root.jpg", 100L), collectionAt(monthDir, T2)),
            dirWithSelf(monthDir, T2, fileAt("$monthDir/IMG_oct.jpg", 200L), fileAt("$monthDir/IMG_new.jpg", 300L))
        )
        val (scannerB, clientB) = scannerWith(changed)
        val result = scannerB.scan(listOf(NasPath.of("/Camera")), snapshots = full.snapshots)

        assertEquals(1, clientB.listed[NasPath.of(monthDir)])
        assertEquals(0, result.directoriesPruned)
        assertEquals(3, result.mediaFiles)
        assertTrue(result.identities.containsKey(Identities.of("IMG_new.jpg", 300L)))
    }

    @Test
    fun `跳过父目录时子孙快照要一起留下，否则下一轮就再也剪不动`() = runBlocking {
        val nested = mapOf(
            dirWithSelf("/Camera", T1, collectionAt("/Camera/2024-10", T1)),
            dirWithSelf("/Camera/2024-10", T1, collectionAt("$monthDir/week1", T1)),
            dirWithSelf("$monthDir/week1", T1, fileAt("$monthDir/week1/IMG_deep.jpg", 400L))
        )
        val (scannerA, _) = scannerWith(nested)
        val full = scannerA.scan(listOf(NasPath.of("/Camera")))
        val deep = NasPath.of("$monthDir/week1")
        assertTrue(full.snapshots.containsKey(deep))

        // 第二轮：/Camera/2024-10 未变被跳过 → 它孙级的快照必须被带进新结果。
        val (scannerB, clientB) = scannerWith(nested)
        val second = scannerB.scan(listOf(NasPath.of("/Camera")), snapshots = full.snapshots)

        assertEquals(null, clientB.listed[NasPath.of(monthDir)])
        assertTrue("子孙快照被丢了", second.snapshots.containsKey(deep))
        assertEquals(1, second.mediaFiles)
        assertEquals(full.identities, second.identities)

        // 第三轮仍然能剪（证明快照没在第二轮被消耗掉）。
        val (scannerC, clientC) = scannerWith(nested)
        val third = scannerC.scan(listOf(NasPath.of("/Camera")), snapshots = second.snapshots)
        assertEquals(emptySet<NasPath>(), clientC.listed.keys.filter { it.value != "/Camera" }.toSet())
        assertEquals(1, third.mediaFiles)
    }

    @Test
    fun `mtime 变新后列失败，必须记问题而不是静默当空目录`() = runBlocking {
        val (scannerA, _) = scannerWith(tree(T1))
        val full = scannerA.scan(listOf(NasPath.of("/Camera")))

        // 月份目录 mtime 变新 → 必须重列；而这次重列 404。
        val broken = mapOf(
            dirWithSelf("/Camera", T1, fileAt("/Camera/IMG_root.jpg", 100L), collectionAt(monthDir, T2)),
            monthDir to DirListing.NotFound
        )
        val (scannerB, clientB) = scannerWith(broken)
        val result = scannerB.scan(listOf(NasPath.of("/Camera")), snapshots = full.snapshots)

        assertEquals(1, clientB.listed[NasPath.of(monthDir)])
        assertEquals(0, result.directoriesPruned)
        assertFalse("列失败却没记问题", result.isComplete)
        assertTrue(result.incompleteBecause.any { it.contains(monthDir) })
        // 没被剪的目录照常统计；缺的是月份目录那一份 —— 靠"不完整"熔断挡住删除，而不是假装它空了。
        assertEquals(1, result.mediaFiles)
    }

    @Test
    fun `拿不到目录自身 mtime 时不建快照，也就永不剪枝`() = runBlocking {
        val noSelfMtime = mapOf(
            dirWithSelf("/Camera", null, fileAt("/Camera/IMG_root.jpg", 100L), collectionAt(monthDir, T1)),
            dirWithSelf(monthDir, null, fileAt("$monthDir/IMG_oct.jpg", 200L))
        )
        val (scanner, _) = scannerWith(noSelfMtime)
        val first = scanner.scan(listOf(NasPath.of("/Camera")))
        assertTrue(first.snapshots.isEmpty())

        val (scanner2, client2) = scannerWith(noSelfMtime)
        scanner2.scan(listOf(NasPath.of("/Camera")), snapshots = first.snapshots)
        assertEquals(1, client2.listed[NasPath.of(monthDir)])
    }
}
