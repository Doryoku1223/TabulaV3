package com.liangqing.photos.nas

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** r171：剪枝索引与单目录超时，两条都要求「结果与改前完全一致，只是不再平方级/不再拖死整层」。 */
class NasScanPerfTest {

    private fun snap(mtime: Long, vararg names: String): DirSnapshot =
        DirSnapshot(
            mtime,
            names.map { NasItem(NasPath.of(it), it.substringAfterLast('/'), 100L, false, null) }
        )

    @Test
    fun carryIndexMatchesTheOldLinearFilterIncludingOrder() {
        val snapshots: DirSnapshots = linkedMapOf(
            NasPath.of("/Camera/2024-10") to snap(1L, "/Camera/2024-10/a.jpg"),
            NasPath.of("/Else") to snap(2L, "/Else/x.jpg"),
            NasPath.of("/Camera") to snap(3L, "/Camera/root.jpg"),
            // 相似前缀：字符串前缀会误命中，段前缀不会。
            NasPath.of("/Camera/2024-100") to snap(4L, "/Camera/2024-100/b.jpg"),
            NasPath.of("/Camera/2024-10/2026-01") to snap(5L, "/Camera/2024-10/2026-01/c.jpg")
        )
        val index = ScanPruning.CarryIndex(snapshots)

        listOf("/Camera", "/Camera/2024-10", "/Else", "/Missing", "/").forEach { root ->
            val path = NasPath.of(root)
            assertEquals(
                "前缀 $root 的回放结果必须逐项一致",
                ScanPruning.carryForward(path, snapshots),
                index.under(path)
            )
        }
        assertEquals(2, index.under(NasPath.of("/Camera/2024-10")).size)
        assertEquals(4, index.under(NasPath.of("/Camera")).size)
    }

    @Test
    fun aHungDirectoryTimesOutAndMakesTheWholeScanIncomplete() = runBlocking {
        val hanging = object : NasClient {
            override suspend fun listDirectory(path: NasPath): DirListing {
                delay(Long.MAX_VALUE)
                return DirListing.Found(emptyList())
            }
            override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success
            override suspend fun move(source: NasPath, destination: NasPath): NasOutcome = NasOutcome.Success
            override suspend fun createCollection(path: NasPath): NasOutcome = NasOutcome.Success
            override suspend fun ensureCollection(path: NasPath): NasOutcome = NasOutcome.Success
            override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
            override fun close() = Unit
        }

        // 单测传 60ms，不必真等 40 秒。
        val result = NasScanner(client = hanging, directoryTimeoutMillis = 60L)
            .scan(listOf(NasPath.of("/Camera")))

        assertFalse("超时目录必须让整轮不完整，完整性熔断才会拦住删除", result.isComplete)
        assertTrue(
            "错误信息要说明是单目录超时，实际 ${result.incompleteBecause}",
            result.incompleteBecause.any { it.contains("单目录读取超过") }
        )
        assertEquals(1, result.directoriesVisited)
    }
}
