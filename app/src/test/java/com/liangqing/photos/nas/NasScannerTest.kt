package com.liangqing.photos.nas

import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.Identities
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun dir(p: String, vararg items: NasItem) = p to DirListing.Found(
    listOf(NasItem(NasPath.of(p), p.substringAfterLast('/'), null, true, null)) + items
)

private fun file(p: String, size: Long?) = NasItem(
    path = NasPath.of(p),
    displayName = p.substringAfterLast('/'),
    sizeBytes = size,
    isCollection = false,
    lastModified = null
)

private fun collection(p: String) = NasItem(NasPath.of(p), p.substringAfterLast('/'), null, true, null)

class NasScannerTest {

    private class FakeNasClient(private val directories: Map<NasPath, DirListing>) : NasClient {

        override suspend fun listDirectory(path: NasPath): DirListing = directories[path] ?: DirListing.Found(emptyList())

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success
        override suspend fun move(source: NasPath, destination: NasPath) = NasOutcome.Success
        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath) = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private fun scanner(directories: Map<String, DirListing>, excluded: Set<String> = emptySet()) =
        NasScanner(
            client = FakeNasClient(directories.mapKeys { NasPath.of(it.key) }),
            excludedPrefixes = excluded.map { NasPath.of(it) }.toSet()
        )

    @Test
    fun indexesFilesAcrossMonthSubdirectories() = runBlocking {
        val s = scanner(
            mapOf(
                dir("/Camera", collection("/Camera/2023-04"), file("/Camera/IMG_1.jpg", 100L)),
                dir("/Camera/2023-04", file("/Camera/2023-04/IMG_2.jpg", 200L))
            )
        )

        val result = s.scan(listOf(NasPath.of("/Camera")))

        assertEquals(true, result.isComplete)
        assertEquals(2, result.mediaFiles)
        assertEquals(2, result.directoriesVisited)
        assertEquals(setOf("/Camera/IMG_1.jpg"), result.identities[Identities.of("IMG_1.jpg", 100L)])
    }

    @Test
    fun selfEntryInListingDoesNotCauseInfiniteLoop() = runBlocking {
        val s = scanner(mapOf(dir("/DCIM", file("/DCIM/a.jpg", 1L))))

        val result = s.scan(listOf(NasPath.of("/DCIM")))

        assertEquals("响应里的目录自身不能再入队，否则遍历挂死", 1, result.directoriesVisited)
        assertTrue(result.isComplete)
    }

    @Test
    fun failedDirectoryMakesScanIncompleteAndYieldsNoDeletionBasis() = runBlocking {
        val s = scanner(
            mapOf(
                "/Camera" to DirListing.Failed(attempts = 3, lastError = "empty reply"),
                "/DCIM" to DirListing.Found(listOf(file("/DCIM/a.jpg", 10L)))
            )
        )

        val result = s.scan(listOf(NasPath.of("/Camera"), NasPath.of("/DCIM")))

        assertFalse(result.isComplete)
        assertEquals(1, result.incompleteBecause.size)
        assertEquals("应只收录成功遍历到的目录", setOf("/DCIM/a.jpg"), result.identities.values.flatten().toSet())
    }

    @Test
    fun missingPrefixIsRecordedAsProblemNotAsEmptyDirectory() = runBlocking {
        val s = scanner(mapOf("/Typo" to DirListing.NotFound))

        val result = s.scan(listOf(NasPath.of("/Typo")))

        assertFalse("配置前缀 404 绝不能被读成空目录", result.isComplete)
        assertEquals(0, result.mediaFiles)
    }

    @Test
    fun quarantinePrefixIsNeverIndexed() = runBlocking {
        val s = scanner(
            mapOf(
                "/相册" to DirListing.Found(
                    listOf(
                        collection("/相册/Camera"),
                        collection("/_liangqing_quarantine"),
                        file("/相册/Camera/a.jpg", 5L)
                    )
                ),
                "/_liangqing_quarantine" to DirListing.Found(listOf(file("/_liangqing_quarantine/2026-10/a.jpg", 5L)))
            ),
            excluded = setOf("/_liangqing_quarantine")
        )

        val result = s.scan(listOf(NasPath.of("/相册")))

        assertEquals(1, result.mediaFiles)
        assertEquals(setOf("/相册/Camera/a.jpg"), result.identities.values.single())
    }

    @Test
    fun nonMediaLeftoversAreSkippedWithoutFailingTheScan() = runBlocking {
        val s = scanner(
            mapOf(
                "/Pictures" to DirListing.Found(
                    listOf(
                        file("/Pictures/IMG_1.jpg", 10L),
                        file("/Pictures/xxx.zff790a9cfd16b20aa81cec409bd51660", 3L),
                        file("/Pictures/note.txt", 4L)
                    )
                )
            )
        )

        val result = s.scan(listOf(NasPath.of("/Pictures")))

        assertTrue(result.isComplete)
        assertEquals(1, result.mediaFiles)
    }

    @Test
    fun oneIdentityCarriesEveryCopyPath() = runBlocking {
        val s = scanner(
            mapOf(
                "/Camera" to DirListing.Found(
                    listOf(collection("/Camera/2023-04"), file("/Camera/MVIMG_1.jpg", 7_581_110L)),
                ),
                "/Camera/2023-04" to DirListing.Found(listOf(file("/Camera/2023-04/MVIMG_1.jpg", 7_581_110L)))
            )
        )

        val result = s.scan(listOf(NasPath.of("/Camera")))

        val identity: Identity = Identities.of("MVIMG_1.jpg", 7_581_110L)
        assertEquals(setOf("/Camera/MVIMG_1.jpg", "/Camera/2023-04/MVIMG_1.jpg"), result.identities[identity])
    }

    @Test
    fun mediaFileWithoutSizeFailsTheScanRatherThanBeingSilentlyDropped() = runBlocking {
        val s = scanner(
            mapOf("/Camera" to DirListing.Found(listOf(file("/Camera/no_size.jpg", null))))
        )

        val result = s.scan(listOf(NasPath.of("/Camera")))

        assertFalse(result.isComplete)
        assertEquals(0, result.mediaFiles)
    }

    @Test
    fun extensionWhitelistIgnoresLetterCase() = runBlocking {
        val s = scanner(
            mapOf("/Camera" to DirListing.Found(listOf(file("/Camera/IMG_1.JPG", 10L))))
        )

        assertEquals(1, s.scan(listOf(NasPath.of("/Camera"))).mediaFiles)
    }

    @Test
    fun pathsAreStoredVerbatimBecauseTheShareIsCaseSensitive() = runBlocking {
        val s = scanner(
            mapOf(
                "/Camera" to DirListing.Found(listOf(file("/Camera/A.jpg", 1L), file("/Camera/a.jpg", 1L)))
            )
        )

        val result = s.scan(listOf(NasPath.of("/Camera")))

        assertEquals("大小写不同的文件名必须是两个身份", 2, result.identities.size)
    }
}

/**
 * 并发扫描：实测现网 NAS 串行 8.4 秒、并发 8 只要 3.05 秒（320 目录 / 25 MB），
 * 而极空间只接受 `Depth: 0/1`，拿不到"一次请求整棵树"，所以并发是唯一杠杆。
 * 这两条钉住"并发是真的在并发"以及"结果与串行逐项一致"。
 */
class NasScannerConcurrencyTest {

    private class CountingClient(
        private val directories: Map<NasPath, DirListing>,
        private val delayMs: Long = 30
    ) : NasClient {
        @Volatile var inFlight = 0
        @Volatile var maxInFlight = 0

        override suspend fun listDirectory(path: NasPath): DirListing {
            inFlight++
            maxInFlight = maxOf(maxInFlight, inFlight)
            try {
                kotlinx.coroutines.delay(delayMs)
                return directories[path] ?: DirListing.Found(emptyList())
            } finally {
                inFlight--
            }
        }

        override suspend fun delete(path: NasPath) = NasOutcome.Success
        override suspend fun move(source: NasPath, destination: NasPath) = NasOutcome.Success
        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath) = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private fun tree(monthCount: Int): Map<NasPath, DirListing> = buildMap {
        val root = NasPath.of("/Camera")
        put(
            root,
            DirListing.Found(
                listOf(NasItem(root, "Camera", null, true, null)) +
                    (1..monthCount).map { collection("/Camera/2026-${it.toString().padStart(2, '0')}") }
            )
        )
        (1..monthCount).forEach { m ->
            val month = "/Camera/2026-${m.toString().padStart(2, '0')}"
            put(
                NasPath.of(month),
                DirListing.Found(
                    listOf(NasItem(NasPath.of(month), month.substringAfterLast('/'), null, true, null)) +
                        (1..3).map { file("$month/IMG_${m}_$it.jpg", 100L) }
                )
            )
        }
    }

    @Test
    fun concurrentScanHasMoreThanOneRequestInFlight() = runBlocking {
        val client = CountingClient(tree(monthCount = 12))
        val scanner = NasScanner(client = client, concurrency = 4)

        scanner.scan(listOf(NasPath.of("/Camera")))

        assertTrue("并发没生效的话 maxInFlight 会一直是 1，实测为 ${client.maxInFlight}", client.maxInFlight > 1)
        assertTrue("同时最多 4 个：实测 ${client.maxInFlight}", client.maxInFlight <= 4)
    }

    @Test
    fun concurrentResultMatchesTheSerialOne() = runBlocking {
        val serial = NasScanner(CountingClient(tree(12), delayMs = 0), concurrency = 1)
            .scan(listOf(NasPath.of("/Camera")))
        val concurrent = NasScanner(CountingClient(tree(12), delayMs = 0), concurrency = 8)
            .scan(listOf(NasPath.of("/Camera")))

        assertEquals(serial.mediaFiles, concurrent.mediaFiles)
        assertEquals(serial.directoriesVisited, concurrent.directoriesVisited)
        assertEquals(serial.isComplete, concurrent.isComplete)
        assertEquals("身份集合必须逐项一致", serial.identities, concurrent.identities)
    }

    @Test
    fun failuresStillCountAsIncompleteUnderConcurrency() = runBlocking {
        val directories = tree(4).toMutableMap()
        directories[NasPath.of("/Camera/2026-03")] = DirListing.NotFound
        directories[NasPath.of("/Camera/2026-04")] = DirListing.Failed(attempts = 3, lastError = "timeout")

        val result = NasScanner(CountingClient(directories, delayMs = 0), concurrency = 4)
            .scan(listOf(NasPath.of("/Camera")))

        assertFalse("任何一个目录失败都必须让整轮不完整，并发不能把失败吞掉", result.isComplete)
        assertEquals(2, result.incompleteBecause.size)
    }
}
