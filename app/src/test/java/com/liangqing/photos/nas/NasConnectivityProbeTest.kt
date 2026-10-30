package com.liangqing.photos.nas

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NasConnectivityProbeTest {

    private val root = NasPath.of("/sata11-13689098019/网盘备份/手机/diting/diting相册备份")

    private class FakeNas(private val existing: Set<String>) : NasClient {
        val requested = mutableListOf<String>()

        override suspend fun listDirectory(path: NasPath): DirListing {
            requested += path.value
            return if (path.value in existing) DirListing.Found(emptyList()) else DirListing.NotFound
        }

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success


        override suspend fun move(source: NasPath, destination: NasPath) = NasOutcome.Success
        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath) = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    @Test
    fun walksFromShareRootDownOneLevelAtATime() {
        val steps = NasConnectivityProbe(FakeNas(emptySet())).ancestorsOf(root)

        assertEquals(
            listOf(
                "/sata11-13689098019",
                "/sata11-13689098019/网盘备份",
                "/sata11-13689098019/网盘备份/手机",
                "/sata11-13689098019/网盘备份/手机/diting",
                "/sata11-13689098019/网盘备份/手机/diting/diting相册备份"
            ),
            steps.map { it.value }
        )
    }

    @Test
    fun rootPathYieldsNoSteps() {
        assertTrue(NasConnectivityProbe(FakeNas(emptySet())).ancestorsOf(NasPath.of("/")).isEmpty())
    }

    /** 共享根就不存在时，只有第一步失败，后面的层级不必再问。 */
    @Test
    fun stopsAtTheFirstMissingLevelAndFlagsItAsAShareNameProblem() = runBlocking {
        val nas = FakeNas(emptySet())

        val report = NasConnectivityProbe(nas).probe(root)

        assertEquals(1, report.steps.count { it.outcome != PathProbeReport.OK })
        assertEquals("/sata11-13689098019", report.firstFailure?.path?.value)
        assertTrue("共享根失败要判成共享名/网络问题", report.failedAtShareRoot)
        assertEquals(0, report.reachedDepth)
        assertEquals("失败后不该继续问更深的层", 1, nas.requested.size)
    }

    /** 共享根能读、深层 404：这是路径写错，不是连不上。 */
    @Test
    fun identifiesADeepPathFailureAsAWrongFolderPath() = runBlocking {
        val existing = setOf(
            "/sata11-13689098019",
            "/sata11-13689098019/网盘备份",
            "/sata11-13689098019/网盘备份/手机",
            "/sata11-13689098019/网盘备份/手机/diting"
        )

        val report = NasConnectivityProbe(FakeNas(existing)).probe(root)

        assertEquals(false, report.failedAtShareRoot)
        assertEquals(4, report.reachedDepth)
        assertEquals(
            "/sata11-13689098019/网盘备份/手机/diting/diting相册备份",
            report.firstFailure?.path?.value
        )
    }

    @Test
    fun allLevelsPresentReportsNoFailure() = runBlocking {
        val existing = NasConnectivityProbe(FakeNas(emptySet())).ancestorsOf(root).map { it.value }.toSet()

        val report = NasConnectivityProbe(FakeNas(existing)).probe(root)

        assertEquals(null, report.firstFailure)
        assertEquals(5, report.reachedDepth)
    }
}
