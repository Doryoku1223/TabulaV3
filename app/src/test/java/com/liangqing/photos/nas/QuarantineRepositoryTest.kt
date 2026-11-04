package com.liangqing.photos.nas

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun dir(p: String, vararg items: NasItem) = p to DirListing.Found(
    listOf(NasItem(NasPath.of(p), p.substringAfterLast('/'), null, true, null)) + items
)

private fun file(p: String, size: Long) = NasItem(
    path = NasPath.of(p),
    displayName = p.substringAfterLast('/'),
    sizeBytes = size,
    isCollection = false,
    lastModified = null
)

private fun collection(p: String) = NasItem(NasPath.of(p), p.substringAfterLast('/'), null, true, null)

class QuarantineRepositoryTest {

    private val photosRoot = NasPath.of("/share/相册备份")
    private val quarantineRoot = photosRoot.child("_liangqing_quarantine")

    private class FakeNas(
        private val directories: Map<String, DirListing>,
        private val ensureFailsFor: Set<String> = emptySet(),
        private val moveFailsFor: Set<String> = emptySet()
    ) : NasClient {
        val moves = mutableListOf<Pair<String, String>>()
        val ensured = mutableListOf<String>()

        override suspend fun listDirectory(path: NasPath): DirListing =
            directories[path.value] ?: DirListing.NotFound

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success


        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome {
            if (source.value in moveFailsFor) return NasOutcome.Failed(1, "MOVE 412 Precondition Failed")
            moves += source.value to destination.value
            return NasOutcome.Success
        }

        override suspend fun createCollection(path: NasPath) = NasOutcome.Success

        override suspend fun ensureCollection(path: NasPath): NasOutcome {
            ensured += path.value
            return if (path.value in ensureFailsFor) NasOutcome.Failed(1, "MKCOL 409") else NasOutcome.Success
        }

        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private fun repository(fake: FakeNas) = QuarantineRepository(fake, photosRoot, quarantineRoot)

    private val twoItems = mapOf(
        dir(
            quarantineRoot.value,
            collection("${quarantineRoot.value}/2026-10")
        ),
        dir(
            "${quarantineRoot.value}/2026-10",
            collection("${quarantineRoot.value}/2026-10/Camera"),
            file("${quarantineRoot.value}/2026-10/IMG_root.jpg", 500L)
        ),
        dir(
            "${quarantineRoot.value}/2026-10/Camera",
            file("${quarantineRoot.value}/2026-10/Camera/IMG_1.jpg", 100L)
        )
    )

    /** 从没隔离过东西时目录不存在，这是空状态而不是"扫描有问题"。 */
    @Test
    fun missingQuarantineDirectoryIsAnEmptyListingNotAnIncompleteScan() = runBlocking {
        val listing = repository(FakeNas(emptyMap())).list()

        assertTrue(listing.items.isEmpty())
        assertTrue("不该把『没隔离过』报成扫描问题", listing.incompleteBecause.isEmpty())
        assertEquals(true, listing.isComplete)
    }

    @Test
    fun failedRootListingIsReportedAsIncomplete() = runBlocking {
        val fake = FakeNas(
            mapOf(quarantineRoot.value to DirListing.Failed(attempts = 3, lastError = "empty reply"))
        )

        val listing = repository(fake).list()

        assertTrue(listing.items.isEmpty())
        assertEquals(listOf("empty reply"), listing.incompleteBecause)
    }

    @Test
    fun listsEveryQuarantinedFileWithItsRestoreTarget() = runBlocking {
        val listing = repository(FakeNas(twoItems)).list()

        assertEquals(
            listOf(
                "${quarantineRoot.value}/2026-10/Camera/IMG_1.jpg",
                "${quarantineRoot.value}/2026-10/IMG_root.jpg"
            ),
            listing.items.map { it.path.value }
        )
        assertEquals(
            listOf(
                "${photosRoot.value}/Camera/IMG_1.jpg",
                "${photosRoot.value}/IMG_root.jpg"
            ),
            listing.items.map { it.originalPath.value }
        )
        assertEquals(listOf(100L, 500L), listing.items.map { it.sizeBytes })
        assertEquals(listOf("IMG_1.jpg", "IMG_root.jpg"), listing.items.map { it.displayName })
        assertTrue(listing.isComplete)
    }

    @Test
    fun restoreMovesBackToTheOriginalPath() = runBlocking {
        val fake = FakeNas(twoItems)
        val item = repository(fake).list().items.first { it.displayName == "IMG_1.jpg" }

        val outcome = repository(fake).restore(item)

        assertEquals(NasOutcome.Success, outcome)
        assertEquals(
            listOf("${quarantineRoot.value}/2026-10/Camera/IMG_1.jpg" to "${photosRoot.value}/Camera/IMG_1.jpg"),
            fake.moves
        )
    }

    /** 原目录可能已被用户删空，还原前必须逐级把它建回来。 */
    @Test
    fun restoreEnsuresTheDestinationDirectoryFirst() = runBlocking {
        val fake = FakeNas(twoItems)
        val item = repository(fake).list().items.first { it.displayName == "IMG_1.jpg" }

        repository(fake).restore(item)

        assertEquals(listOf("${photosRoot.value}/Camera"), fake.ensured)
    }

    @Test
    fun ensureFailureAbortsTheMoveRatherThanHalfApplyingIt() = runBlocking {
        val fake = FakeNas(twoItems, ensureFailsFor = setOf("${photosRoot.value}/Camera"))
        val item = repository(fake).list().items.first { it.displayName == "IMG_1.jpg" }

        val outcome = repository(fake).restore(item)

        assertTrue(outcome is NasOutcome.Failed)
        assertTrue("建不出原目录就不能 MOVE", fake.moves.isEmpty())
    }

    @Test
    fun moveFailureIsReturnedToTheCallerAndNothingIsClaimed() = runBlocking {
        val source = "${quarantineRoot.value}/2026-10/Camera/IMG_1.jpg"
        val fake = FakeNas(twoItems, moveFailsFor = setOf(source))
        val item = repository(fake).list().items.first { it.path.value == source }

        val outcome = repository(fake).restore(item)

        assertTrue("目标已存在时服务器回 412，必须让界面显示失败而不是假装还原成功", outcome is NasOutcome.Failed)
        assertTrue(fake.moves.isEmpty())
    }

    @Test
    fun sameParentDirectoryIsOnlyEnsuredOnceAcrossRestores() = runBlocking {
        val fake = FakeNas(twoItems)
        val items = repository(fake).list().items

        repository(fake).restore(items.first { it.displayName == "IMG_1.jpg" })

        assertEquals(1, fake.ensured.size)
    }

    /** r170：路径畸形的条目以前被 mapNotNull 悄悄吃掉，界面凭空少几项且没有任何提示。 */
    @Test
    fun malformedQuarantinePathsAreCountedAndReportedInsteadOfVanishing() = runBlocking {
        val malformed = "${quarantineRoot.value}/IMG_directly_under_root.jpg"
        val directories = mapOf(
            dir(
                quarantineRoot.value,
                collection("${quarantineRoot.value}/2026-10"),
                file(malformed, 700L)
            ),
            dir(
                "${quarantineRoot.value}/2026-10",
                collection("${quarantineRoot.value}/2026-10/Camera"),
                file("${quarantineRoot.value}/2026-10/IMG_root.jpg", 500L)
            ),
            dir(
                "${quarantineRoot.value}/2026-10/Camera",
                file("${quarantineRoot.value}/2026-10/Camera/IMG_1.jpg", 100L)
            )
        )

        val listing = repository(FakeNas(directories)).list()

        assertEquals(1, listing.skippedMalformedPaths)
        assertTrue(listing.items.none { it.path.value == malformed })
        assertTrue(
            "必须告诉用户有条目没列出来，实际 ${listing.incompleteBecause}",
            listing.incompleteBecause.any { it.contains("路径不符合") }
        )
        assertEquals(false, listing.isComplete)
    }
}
