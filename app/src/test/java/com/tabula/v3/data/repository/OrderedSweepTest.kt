package com.tabula.v3.data.repository

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrderedSweepTest {

    private fun image(id: Long, date: Long): ImageFile = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_$id.jpg",
        dateModified = date,
        size = 1000L,
        width = 4000,
        height = 3000,
        bucketDisplayName = "Camera"
    )

    private fun idsOf(result: OrderedSweep.Result) = result.batch.map { it.id }

    private fun nextOf(
        images: List<ImageFile>,
        previous: OrderedSweep.Result,
        batchSize: Int,
        ascending: Boolean
    ): OrderedSweep.Result {
        val last = previous.batch.last()
        return OrderedSweep.nextByDate(images, last.dateModified, last.key, batchSize, ascending)
    }

    /** 一路点到耗尽，收集每一批。 */
    private fun fullSweep(
        images: List<ImageFile>,
        batchSize: Int,
        ascending: Boolean
    ): List<Long> {
        val seen = mutableListOf<Long>()
        var batch = OrderedSweep.nextByDate(images, OrderedSweep.NO_CURSOR, "", batchSize, ascending)
        while (!batch.exhausted) {
            seen += batch.batch.map { it.id }
            batch = nextOf(images, batch, batchSize, ascending)
        }
        return seen
    }

    @Test
    fun descendingSweepGoesNewestToOldest() {
        val images = listOf(image(1, 100L), image(2, 300L), image(3, 200L))

        assertEquals(listOf(2L, 3L, 1L), fullSweep(images, batchSize = 1, ascending = false))
    }

    @Test
    fun ascendingSweepGoesOldestToNewest() {
        val images = listOf(image(1, 100L), image(2, 300L), image(3, 200L))

        assertEquals(listOf(1L, 3L, 2L), fullSweep(images, batchSize = 1, ascending = true))
    }

    /**
     * DATE_MODIFIED 只到秒，连拍会落在同一秒。游标只比日期就会在批次边界上
     * 整组跳过或整组重复 —— 这是本模式最容易做错的一处。
     */
    @Test
    fun sameSecondBurstStraddlingABatchBoundaryIsNeitherSkippedNorDuplicated() {
        val burst = (1L..5L).map { image(it, 1000L) }

        val first = OrderedSweep.nextByDate(burst, OrderedSweep.NO_CURSOR, "", batchSize = 2, ascending = false)
        assertEquals(listOf(5L, 4L), idsOf(first))

        val second = nextOf(burst, first, batchSize = 2, ascending = false)
        assertEquals(listOf(3L, 2L), idsOf(second))

        val third = nextOf(burst, second, batchSize = 2, ascending = false)
        assertEquals("最后一批允许短于 batchSize", listOf(1L), idsOf(third))
        assertEquals(false, third.exhausted)

        assertEquals(true, nextOf(burst, third, batchSize = 2, ascending = false).exhausted)
    }

    @Test
    fun everyPhotoIsShownExactlyOnceAcrossTheWholeSweep() {
        // 混合并列与不并列：5 张同秒 + 3 张另外的时间
        val images = (1L..5L).map { image(it, 1000L) } +
            listOf(image(6, 2000L), image(7, 500L), image(8, 2000L))

        val descending = fullSweep(images, batchSize = 3, ascending = false)
        assertEquals("降序扫完应覆盖全部 8 张且不重复", images.map { it.id }.sorted(), descending.sorted())

        val ascending = fullSweep(images, batchSize = 2, ascending = true)
        assertEquals("升序同理", images.map { it.id }.sorted(), ascending.sorted())
    }

    @Test
    fun lastBatchMayBeShorterThanBatchSize() {
        val images = (1L..5L).map { image(it, it) }

        val first = OrderedSweep.nextByDate(images, OrderedSweep.NO_CURSOR, "", batchSize = 3, ascending = false)
        assertEquals(3, first.batch.size)

        val second = nextOf(images, first, batchSize = 3, ascending = false)
        assertEquals(2, second.batch.size)
        assertEquals(false, second.exhausted)
    }

    @Test
    fun emptyLibraryIsExhaustedImmediately() {
        val result = OrderedSweep.nextByDate(emptyList(), OrderedSweep.NO_CURSOR, "", batchSize = 3, ascending = false)

        assertTrue(result.batch.isEmpty())
        assertEquals(true, result.exhausted)
    }

    @Test
    fun restartingFromNoCursorYieldsTheWholeLibraryAgain() {
        val images = (1L..4L).map { image(it, it * 10L) }
        val firstPass = fullSweep(images, batchSize = 2, ascending = false)

        val restarted = OrderedSweep.nextByDate(images, OrderedSweep.NO_CURSOR, "", batchSize = 2, ascending = false)

        assertEquals(4, firstPass.size)
        assertEquals(listOf(4L, 3L), idsOf(restarted))
    }

    /** 库里新增了一张更新的：它落在游标"后面"，本轮不该出现，下一轮才轮到。 */
    @Test
    fun newerPhotoAddedMidSweepDoesNotJumpAheadOfTheCursor() {
        val first = OrderedSweep.nextByDate(
            listOf(image(1, 100L), image(2, 200L)), OrderedSweep.NO_CURSOR, "", batchSize = 1, ascending = false
        )
        assertEquals(listOf(2L), idsOf(first))

        val withNewPhoto = listOf(image(1, 100L), image(2, 200L), image(3, 900L))
        val second = nextOf(withNewPhoto, first, batchSize = 1, ascending = false)

        assertEquals("游标之后的才给，比游标新的本轮跳过", listOf(1L), idsOf(second))
    }

    // ---------- 按文件大小 ----------

    private fun sized(id: Long, size: Long): ImageFile = image(id, 100L).copy(size = size)

    private fun nextBySizeOf(
        images: List<ImageFile>,
        previous: OrderedSweep.Result,
        batchSize: Int,
        ascending: Boolean
    ): OrderedSweep.Result {
        val last = previous.batch.last()
        return OrderedSweep.nextBySize(images, last.size, last.key, batchSize, ascending)
    }

    private fun fullSizeSweep(images: List<ImageFile>, batchSize: Int, ascending: Boolean): List<Long> {
        val seen = mutableListOf<Long>()
        var batch = OrderedSweep.nextBySize(images, OrderedSweep.NO_CURSOR, "", batchSize, ascending)
        while (!batch.exhausted) {
            seen += batch.batch.map { it.id }
            batch = nextBySizeOf(images, batch, batchSize, ascending)
        }
        return seen
    }

    @Test
    fun sizeDescendingSweepGoesLargestToSmallest() {
        val images = listOf(sized(1, 500L), sized(2, 5_000_000L), sized(3, 50_000L), sized(4, 900_000L))

        val first = OrderedSweep.nextBySize(images, OrderedSweep.NO_CURSOR, "", batchSize = 2, ascending = false)

        assertEquals("先给最占空间的", listOf(2L, 4L), idsOf(first))
        assertEquals(
            "整轮顺序", listOf(2L, 4L, 3L, 1L),
            fullSizeSweep(images, batchSize = 2, ascending = false)
        )
    }

    @Test
    fun sizeAscendingSweepGoesSmallestToLargest() {
        val images = listOf(sized(1, 500L), sized(2, 5_000_000L), sized(3, 50_000L))

        assertEquals(
            listOf(1L, 3L, 2L), fullSizeSweep(images, batchSize = 2, ascending = true)
        )
    }

    /**
     * 大小比日期更容易整批相同（同一批截图、同一机位的动图都是同一个字节数）。
     * 并列的这一组正好跨在批次边界上时，只比 size 会让整组要么被跳过要么被重复。
     */
    @Test
    fun identicalSizesStraddlingABatchBoundaryAreNeitherSkippedNorDuplicated() {
        val burst = (1L..5L).map { sized(it, 2_048_000L) }

        val first = OrderedSweep.nextBySize(burst, OrderedSweep.NO_CURSOR, "", batchSize = 2, ascending = false)
        assertEquals(listOf(5L, 4L), idsOf(first))

        val seen = fullSizeSweep(burst, batchSize = 2, ascending = false)
        assertEquals(5, seen.size)
        assertEquals("并列组按 id 破并列，整轮不重不漏", listOf(5L, 4L, 3L, 2L, 1L), seen)
    }

    /** 0 字节是合法大小（下载占位、合成素材），绝不能和"还没开始"的哨兵值混为一谈。 */
    @Test
    fun zeroSizedPhotosDoNotCollideWithTheNoCursorSentinel() {
        val images = listOf(sized(1, 0L), sized(2, 0L), sized(3, 10L))

        val seen = fullSizeSweep(images, batchSize = 1, ascending = true)

        assertEquals("游标落在 size=0 上时仍要继续往下走，不能当成重新开始", listOf(1L, 2L, 3L), seen)
    }

    @Test
    fun everyPhotoIsShownExactlyOnceAcrossTheWholeSizeSweep() {
        // 故意造大量并列：三种大小 × 若干张，批次大小与并列组长度互质。
        val images = (1L..23L).map { sized(it, (it % 3) * 1024L) }

        val seen = fullSizeSweep(images, batchSize = 4, ascending = false)

        assertEquals(23, seen.size)
        assertEquals(23, seen.distinct().size)
    }

    /** 时间序与大小序用的是同一套游标逻辑，必须互不串台。 */
    @Test
    fun sizeOrderingIsIndependentOfDateOrdering() {
        val images = listOf(
            image(1, 900L).copy(size = 10L),
            image(2, 100L).copy(size = 9_000_000L)
        )

        assertEquals(
            "时间序看日期（id2 更早）", listOf(2L, 1L),
            fullSweep(images, batchSize = 1, ascending = true)
        )
        assertEquals(
            "大小序看字节", listOf(1L, 2L),
            fullSizeSweep(images, batchSize = 1, ascending = true)
        )
        assertEquals(
            listOf(2L, 1L),
            fullSizeSweep(images, batchSize = 1, ascending = false)
        )
    }

    // ---------- 照片与视频混池 ----------

    private fun video(id: Long, date: Long, size: Long = 1000L): ImageFile = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/video/media/$id"),
        displayName = "VID_$id.mp4",
        dateModified = date,
        size = size,
        width = 1920,
        height = 1080,
        bucketDisplayName = "Camera",
        isVideo = true
    )

    /**
     * MediaStore 两张表的 `_ID` 各自自增，id=42 的照片与 id=42 的视频会同时存在；
     * 同一个快门时刻导出的视频与照片时间还能完全相同。这时 (键值, id) 不是全序，
     * 游标会一次性跨过并列的另一条 —— 整轮扫库永久漏掉它。
     */
    @Test
    fun sameIdPhotoAndVideoWithIdenticalDateAreBothSwept() {
        val images = listOf(image(42, 1000L), video(42, 1000L))

        val seen = mutableListOf<String>()
        var batch = OrderedSweep.nextByDate(images, OrderedSweep.NO_CURSOR, "", batchSize = 1, ascending = false)
        while (!batch.exhausted) {
            seen += batch.batch.map { it.key }
            val last = batch.batch.last()
            batch = OrderedSweep.nextByDate(images, last.dateModified, last.key, batchSize = 1, ascending = false)
        }

        assertEquals("两条都要出现，且各一次", 2, seen.size)
        assertEquals(2, seen.distinct().size)
    }

    @Test
    fun sameIdPhotoAndVideoWithIdenticalSizeAreBothSwept() {
        val images = listOf(sized(7, 4096L), video(7, 100L, size = 4096L))

        val seen = fullSizeSweep(images, batchSize = 1, ascending = false)

        assertEquals("大小序同样要能分开同号的两条", 2, seen.size)
    }
}
