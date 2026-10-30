package com.liangqing.photos.sync

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletePipelineTest {

    private class FakeLedger : PendingLedger {
        val enqueued = mutableListOf<Identity>()
        val sources = mutableListOf<DeletionSource>()

        override suspend fun enqueue(identity: Identity, source: DeletionSource) {
            enqueued += identity
            sources += source
        }
    }

    private class FakeLookup(private val table: Map<String, String>) : UriIdentityLookup {
        var lastRequested: List<String> = emptyList()

        override suspend fun identityKeysFor(uris: List<String>): Map<String, String> {
            lastRequested = uris
            return uris.filter { it in table }.associateWith { table.getValue(it) }
        }
    }

    private fun media(name: String, size: Long, uri: String = "content://m/$name") =
        DeletableMedia(uri, name, size)

    @Test
    fun recordsIdentityFromNameAndSize() = runBlocking {
        val ledger = FakeLedger()

        DeletePipeline(ledger, FakeLookup(emptyMap()))
            .recordCull(listOf(media("IMG_1.jpg", 123L)))

        assertEquals(listOf(Identities.of("IMG_1.jpg", 123L).key), ledger.enqueued.map { it.key })
    }

    @Test
    fun everyLedgerEntryIsMarkedAsACullSession() = runBlocking {
        val ledger = FakeLedger()

        DeletePipeline(ledger, FakeLookup(emptyMap()))
            .recordCull(listOf(media("IMG_1.jpg", 1L), media("IMG_2.jpg", 2L)))

        assertEquals(listOf(DeletionSource.CULL_SESSION, DeletionSource.CULL_SESSION), ledger.sources)
    }

    @Test
    fun nameCaseProducesSeparateIntentEntries() = runBlocking {
        val ledger = FakeLedger()

        DeletePipeline(ledger, FakeLookup(emptyMap()))
            .recordCull(listOf(media("IMG_1.JPG", 10L), media("IMG_1.jpg", 10L)))

        assertEquals(2, ledger.enqueued.size)
    }

    @Test
    fun nothingDeletedMeansNothingRecorded() = runBlocking {
        val ledger = FakeLedger()

        assertEquals(0, DeletePipeline(ledger, FakeLookup(emptyMap())).recordCull(emptyList()))
        assertTrue(ledger.enqueued.isEmpty())
    }

    @Test
    fun uriOnlyCullResolvesIdentityThroughTheIndex() = runBlocking {
        val ledger = FakeLedger()
        val key = Identities.of("IMG_1.jpg", 10L).key
        val lookup = FakeLookup(mapOf("content://m/a" to key))

        val outcome = DeletePipeline(ledger, lookup)
            .recordCullByUris(listOf("content://m/a"))

        assertEquals(listOf(key), ledger.enqueued.map { it.key })
        assertEquals(1, outcome.recorded)
        assertEquals(0, outcome.unresolved)
    }

    @Test
    fun unindexedUriIsSkippedRatherThanGuessed() = runBlocking {
        val ledger = FakeLedger()
        val key = Identities.of("IMG_1.jpg", 10L).key

        val outcome = DeletePipeline(ledger, FakeLookup(mapOf("content://m/a" to key)))
            .recordCullByUris(listOf("content://m/a", "content://m/never-indexed"))

        assertEquals(1, outcome.recorded)
        assertEquals("查不到身份就不记账，也不凭猜测去删 NAS", 1, outcome.unresolved)
        assertEquals(1, ledger.enqueued.size)
    }

    @Test
    fun emptyUriBatchShortCircuitsWithoutQueryingTheIndex() = runBlocking {
        val lookup = FakeLookup(emptyMap())

        val outcome = DeletePipeline(FakeLedger(), lookup).recordCullByUris(emptyList())

        assertEquals(UriRecording(0, 0), outcome)
        assertTrue(lookup.lastRequested.isEmpty())
    }
}
