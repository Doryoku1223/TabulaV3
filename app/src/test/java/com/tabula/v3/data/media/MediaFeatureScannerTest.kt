package com.tabula.v3.data.media

import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.MediaFeature
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaFeatureScannerTest {

    private fun image(id: Long, video: Boolean = false, name: String = "IMG_$id.jpg") = ImageFile(
        id = id,
        uri = Uri.parse(
            if (video) "content://media/external/video/media/$id"
            else "content://media/external/images/media/$id"
        ),
        displayName = name,
        dateModified = 1_700_000_000_000L,
        size = 1000L,
        width = 1920,
        height = 1080,
        bucketDisplayName = "Camera",
        isVideo = video
    )

    private class FakeStore : MediaFeatureStore {
        var rows: Map<String, MediaFeatureRecord> = emptyMap()
        var lastMeta: MediaFeatureMeta? = null
        var writes = 0

        override suspend fun replaceAll(records: List<MediaFeatureRecord>) {
            rows = records.associateBy { it.uri }
            writes++
        }
        override suspend fun count(): Int = rows.size
        override suspend fun meta(): MediaFeatureMeta? = lastMeta
        override suspend fun saveMeta(meta: MediaFeatureMeta) {
            lastMeta = meta
        }
    }

    private class FakeProbe(private val answer: (ImageFile) -> MediaFeature) : DeepMediaProbe {
        var calls = 0
        var sessions = 0
        override suspend fun probe(image: ImageFile): MediaFeature {
            calls++
            return answer(image)
        }
        override fun beginSession() {
            sessions++
        }
    }

    /**
     * 这台机器上命中的是 0 条，而旧实现给每条媒体写一行 —— 实测 2.8 万行的库光落库 13.9 秒。
     * 这条测试钉住"零命中 = 不写任何行"，那是速度的来源。
     */
    @Test
    fun zeroHitsWritesNoRows() = runBlocking {
        val store = FakeStore()
        val probe = FakeProbe { MediaFeature(isLive = false, isScreenRecording = false) }

        val outcome = MediaFeatureScanner(store, probe).scan((1L..500L).map { image(it) })

        assertEquals(0, outcome.hits)
        assertTrue("一行都不该写", store.rows.isEmpty())
        assertEquals(500, store.lastMeta?.scannedItems)
        assertEquals(0, store.lastMeta?.hits)
    }

    @Test
    fun onlyHitsAreStored() = runBlocking {
        val store = FakeStore()
        val probe = FakeProbe { img ->
            when {
                img.id % 100 == 1L -> MediaFeature(isLive = true, isScreenRecording = false)
                img.isVideo && img.id % 100 == 2L -> MediaFeature(isLive = false, isScreenRecording = true)
                else -> MediaFeature(false, false)
            }
        }

        MediaFeatureScanner(store, probe).scan((1L..500L).map { image(it) })

        assertEquals("只有命中的那几条", 5, store.rows.size)
        assertTrue(store.rows.values.all { it.isLive })
    }

    /** 探针给不出结论时按"不是"处理，但仍算扫过 —— 不能因为不知道就把整轮判成没扫。 */
    @Test
    fun unknownFeatureIsTreatedAsNotAMatchButStillCountsAsScanned() = runBlocking {
        val store = FakeStore()
        val probe = FakeProbe { MediaFeature(isLive = null, isScreenRecording = null) }

        MediaFeatureScanner(store, probe).scan(listOf(image(1)))

        assertTrue(store.rows.isEmpty())
        assertEquals(1, store.lastMeta?.scannedItems)
    }

    @Test
    fun photoAndVideoWithSameIdAreBothProbedIndependently() = runBlocking {
        val store = FakeStore()
        val probe = FakeProbe { img ->
            if (img.isVideo) MediaFeature(isLive = false, isScreenRecording = true)
            else MediaFeature(isLive = true, isScreenRecording = false)
        }

        MediaFeatureScanner(store, probe).scan(listOf(image(9), image(9, video = true, name = "VID_9.mp4")))

        assertEquals(2, store.rows.size)
        assertTrue(store.rows.values.any { it.isLive })
        assertTrue(store.rows.values.any { it.isScreenRecording })
    }

    @Test
    fun progressReachesTotal() = runBlocking {
        val store = FakeStore()
        val probe = FakeProbe { MediaFeature(false, false) }
        val seen = mutableListOf<ScanProgress>()

        MediaFeatureScanner(store, probe, batchSize = 100).scan((1L..500L).map { image(it) }) { seen += it }

        assertEquals(0, seen.first().done)
        assertEquals(500, seen.last().done)
        assertEquals(500, seen.last().total)
        assertTrue("中间要有多个进度点，不能 0 → 100 一跳", seen.size > 3)
    }

    /** 每轮都全量重探：不依赖"上次扫过"的记账，所以不会因为时间戳判断失误漏掉老照片。 */
    @Test
    fun everyRunProbesEverythingAgain() = runBlocking {
        val store = FakeStore()
        val probe = FakeProbe { MediaFeature(false, false) }
        val scanner = MediaFeatureScanner(store, probe)
        val items = (1L..10L).map { image(it) }

        scanner.scan(items)
        val first = probe.calls
        scanner.scan(items)

        assertEquals(10, first)
        assertEquals("第二轮同样扫 10 条", 20, probe.calls)
        assertEquals(2, probe.sessions)
    }

    /** 全量替换：上一轮的命中如果这轮没了（照片被删 / 不再是实况），必须跟着消失。 */
    @Test
    fun replaceDropsStaleHits() = runBlocking {
        val store = FakeStore()
        var live = true
        val probe = FakeProbe { MediaFeature(isLive = live, isScreenRecording = false) }
        val scanner = MediaFeatureScanner(store, probe)

        scanner.scan(listOf(image(1)))
        assertEquals(1, store.rows.size)
        assertEquals(1, store.writes)

        live = false
        scanner.scan(listOf(image(1)))
        assertTrue("旧命中必须被替换掉", store.rows.isEmpty())
        assertEquals(2, store.writes)
    }

    @Test
    fun emptyLibraryClearsTheCache() = runBlocking {
        val store = FakeStore()
        store.rows = mapOf("content://x" to MediaFeatureRecord("content://x", true, false))
        val probe = FakeProbe { MediaFeature(false, false) }

        val outcome = MediaFeatureScanner(store, probe).scan(emptyList())

        assertEquals(0, outcome.total)
        assertTrue(store.rows.isEmpty())
        assertEquals(0, probe.calls)
        assertEquals(0, store.lastMeta?.scannedItems)
    }
}
