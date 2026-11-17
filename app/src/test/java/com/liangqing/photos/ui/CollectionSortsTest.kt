package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 排序错了，用户会以为照片丢了 —— 比如时间倒序把"读不到时间"的排到最前，看起来就像刚拍的。
 * 三条规则在这里钉死：未知永远垫底、同键按 id 稳定、名称不分大小写。
 */
class CollectionSortsTest {

    private fun entry(
        id: String,
        title: String = "t",
        size: Long? = 10L,
        time: Long? = 100L,
        pixels: Long? = null
    ) = CollectionEntry(id, title, "s", false, size, time, pixelCount = pixels)

    @Test
    fun timeNewestIsTheDefaultOrdering() {
        val sorted = CollectionSorts.apply(
            listOf(entry("a", time = 1L), entry("b", time = 3L), entry("c", time = 2L)),
            CollectionSort.TIME_NEWEST
        )
        assertEquals(listOf("b", "c", "a"), sorted.map { it.id })
    }

    @Test
    fun timeOldestReverses() {
        val sorted = CollectionSorts.apply(
            listOf(entry("a", time = 1L), entry("b", time = 3L), entry("c", time = 2L)),
            CollectionSort.TIME_OLDEST
        )
        assertEquals(listOf("a", "c", "b"), sorted.map { it.id })
    }

    /** 读不到时间的条目在两种时间排序里都垫底 —— 不能因为倒序翻到最前面。 */
    @Test
    fun unknownTimeAlwaysSinksToTheEnd() {
        val entries = listOf(entry("known", time = 1L), entry("unknown", time = null))
        assertEquals(
            listOf("known", "unknown"),
            CollectionSorts.apply(entries, CollectionSort.TIME_NEWEST).map { it.id }
        )
        assertEquals(
            listOf("known", "unknown"),
            CollectionSorts.apply(entries, CollectionSort.TIME_OLDEST).map { it.id }
        )
    }

    @Test
    fun sizeLargestPutsBiggestFirstAndUnknownLast() {
        val sorted = CollectionSorts.apply(
            listOf(
                entry("small", size = 1L),
                entry("big", size = 100L),
                entry("unknown", size = null)
            ),
            CollectionSort.SIZE_LARGEST
        )
        assertEquals(listOf("big", "small", "unknown"), sorted.map { it.id })
    }

    /** r591：分辨率排序按像素总量，未知（NAS 清单拿不到尺寸）一律垫底。 */
    @Test
    fun resolutionSortUsesPixelCountAndSinksUnknown() {
        val entries = listOf(
            entry("hd", pixels = 1920L * 1080),
            entry("uhd", pixels = 3840L * 2160),
            entry("unknown", pixels = null)
        )
        assertEquals(
            listOf("uhd", "hd", "unknown"),
            CollectionSorts.apply(entries, CollectionSort.RESOLUTION_LARGEST).map { it.id }
        )
        assertEquals(
            listOf("hd", "uhd", "unknown"),
            CollectionSorts.apply(entries, CollectionSort.RESOLUTION_SMALLEST).map { it.id }
        )
    }

    /** 像素总量相同（横拍 4000×3000 vs 竖拍 3000×4000）时必须按 id 稳定，不能抖动。 */
    @Test
    fun resolutionTiesAreStable() {
        val entries = listOf(entry("b", pixels = 12_000_000L), entry("a", pixels = 12_000_000L))
        assertEquals(
            listOf("a", "b"),
            CollectionSorts.apply(entries, CollectionSort.RESOLUTION_LARGEST).map { it.id }
        )
    }

    @Test
    fun nameSortIgnoresCaseAndIsStableOnTies() {
        val sorted = CollectionSorts.apply(
            listOf(entry("x", title = "b"), entry("y", title = "A"), entry("z", title = "a")),
            CollectionSort.NAME_ASC
        )
        // "A" 与 "a" 同键：按 id 定序，两次调用结果必然一致。
        assertEquals(listOf("y", "z", "x"), sorted.map { it.id })
        assertEquals(
            CollectionSorts.apply(sorted, CollectionSort.NAME_ASC).map { it.id },
            sorted.map { it.id }
        )
    }

    @Test
    fun nameDescIsTheExactReverseTieBreakIncluded() {
        val entries = listOf(entry("x", title = "b"), entry("y", title = "A"), entry("z", title = "a"))
        val asc = CollectionSorts.apply(entries, CollectionSort.NAME_ASC).map { it.id }
        val desc = CollectionSorts.apply(entries, CollectionSort.NAME_DESC).map { it.id }
        assertEquals(listOf("y", "z", "x"), asc)
        assertEquals(listOf("x", "z", "y"), desc)
    }

    @Test
    fun sizeSmallestPutsSmallestFirstAndUnknownLast() {
        val sorted = CollectionSorts.apply(
            listOf(
                entry("small", size = 1L),
                entry("big", size = 100L),
                entry("unknown", size = null)
            ),
            CollectionSort.SIZE_SMALLEST
        )
        assertEquals(listOf("small", "big", "unknown"), sorted.map { it.id })
    }

    /** 单条与空清单原样返回，不做无谓的拷贝。 */
    @Test
    fun trivialInputsPassThrough() {
        val one = listOf(entry("a"))
        assertTrue(CollectionSorts.apply(one, CollectionSort.SIZE_LARGEST) === one)
        assertTrue(CollectionSorts.apply(emptyList(), CollectionSort.NAME_ASC).isEmpty())
    }
}
