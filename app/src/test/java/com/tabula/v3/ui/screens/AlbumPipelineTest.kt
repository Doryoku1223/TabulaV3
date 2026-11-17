package com.tabula.v3.ui.screens

import android.net.Uri
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionSort
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.components.MonthTimelinePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r347 / U2：相册页派生管线（[buildAlbumPipeline]）的守恒。
 *
 * 这轮把「建索引 → 造 CollectionEntry → 筛选 → 排序 → 分组 cells → 月份索引」整条从
 * 组合期主线程搬到 `Dispatchers.Default`（2000 张的图集原来在主线程一次跑完，
 * 真机上张数越多越卡）。搬家最容易出的错是**输出和搬家前不一致**，所以这里钉三件事：
 * ① Tile 数 == 输入数（分组只换摆法）；② 排序仍是新→旧且未知时间最后；
 * ③ 月份索引表与 cells 逐格对齐（组头必须是 null，否则时间轴跳转会偏）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlbumPipelineTest {

    private fun image(id: Long, dateModified: Long) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "p$id.jpg",
        dateModified = dateModified,
        size = 100L,
        width = 10,
        height = 10,
        bucketDisplayName = null,
        dateTaken = null
    )

    private fun millis(y: Int, m: Int, d: Int): Long =
        java.util.Calendar.getInstance().apply {
            clear(); set(y, m - 1, d, 12, 0, 0)
        }.timeInMillis

    private fun build(
        images: List<ImageFile>,
        period: GalleryGrouping.Period = GalleryGrouping.Period.NONE
    ) = buildAlbumPipeline(
        images = images,
        filter = CollectionFilter(),
        sort = CollectionSort.TIME_NEWEST,
        needsFeatureLookup = false,
        timelineMonth = null,
        groupPeriod = period,
        featureLookup = null
    )

    private val nov4 = millis(2026, 11, 4)
    private val nov1 = millis(2026, 11, 1)
    private val jan5 = millis(2026, 1, 5)

    @Test
    fun `不分组时输出与输入同数_且按新到旧`() {
        val images = listOf(image(1, jan5), image(2, nov4), image(3, nov1))
        val p = build(images)

        assertEquals(3, p.sortedImages.size)
        assertEquals(listOf(2L, 3L, 1L), p.sortedImages.map { it.id })
        assertTrue("不分组时 cells 全是瓦片", p.gridCells.all { it is GalleryCell.Tile })
        assertEquals(3, p.gridCells.size)
    }

    @Test
    fun `按月分组时_Tile 数仍等于输入数`() {
        val images = listOf(image(1, jan5), image(2, nov4), image(3, nov1))
        val p = build(images, GalleryGrouping.Period.MONTH)

        assertEquals(3, p.gridCells.count { it is GalleryCell.Tile })
        // 两个月份 ⇒ 两个组头，组头 + 瓦片 = cells 总数
        assertEquals(2, p.gridCells.count { it is GalleryCell.Header })
        assertEquals(5, p.gridCells.size)
        assertEquals(listOf(2L, 3L, 1L), p.sortedImages.map { it.id })
    }

    @Test
    fun `月份索引表与 cells 逐格对齐_组头是 null`() {
        val images = listOf(image(1, jan5), image(2, nov4), image(3, nov1))
        val p = build(images, GalleryGrouping.Period.MONTH)

        assertEquals("索引表必须与 cells 等长", p.gridCells.size, p.tileMonthsByIndex.size)
        p.gridCells.forEachIndexed { index, cell ->
            when (cell) {
                is GalleryCell.Header -> assertNull("组头位置不能有月份索引", p.tileMonthsByIndex[index])
                is GalleryCell.Tile -> assertEquals(
                    MonthTimelinePolicy.monthKey(cell.image.dateModified),
                    p.tileMonthsByIndex[index]
                )
            }
        }
    }

    @Test
    fun `时间轴月份降序_且首个下标指向该月第一格`() {
        val images = listOf(image(1, jan5), image(2, nov4), image(3, nov1))
        val p = build(images, GalleryGrouping.Period.MONTH)

        assertEquals(
            listOf(MonthTimelinePolicy.monthKey(nov4), MonthTimelinePolicy.monthKey(jan5)),
            p.timelineMonths
        )
        val novKey = MonthTimelinePolicy.monthKey(nov4)
        val expectedFirst = p.tileMonthsByIndex.indexOfFirst { it == novKey }
        assertEquals(expectedFirst, p.monthIndexMap[novKey])
    }

    @Test
    fun `空输入不炸`() {
        val p = build(emptyList())
        assertTrue(p.sortedImages.isEmpty())
        assertTrue(p.gridCells.isEmpty())
        assertTrue(p.timelineMonths.isEmpty())
        assertTrue(p.monthIndexMap.isEmpty())
    }

    // ---- r590 按地点分组：标签由调用方传入（管线跑在 Default 线程，不读 EXIF）----

    @Test
    fun `PLACE 分组用外部地点标签_缺标签归未知地点`() {
        val images = listOf(image(1, jan5), image(2, nov4), image(3, nov1))
        val p = buildAlbumPipeline(
            images = images,
            filter = CollectionFilter(),
            sort = CollectionSort.TIME_NEWEST,
            needsFeatureLookup = false,
            timelineMonth = null,
            groupPeriod = GalleryGrouping.Period.PLACE,
            featureLookup = null,
            placeLabels = mapOf(images[1].key to "成都市 金牛区", images[2].key to "成都市 金牛区")
        )
        val headers = p.gridCells.filterIsInstance<GalleryCell.Header>()
        assertEquals(listOf("成都市 金牛区", GalleryGrouping.UNKNOWN_PLACE), headers.map { it.label })
        assertEquals(listOf(2, 1), headers.map { it.count })
        assertEquals(3, p.gridCells.count { it is GalleryCell.Tile })
    }

    @Test
    fun `搜索态 PLACE 也强制平铺`() {
        val images = listOf(image(1, jan5), image(2, nov4))
        val p = buildAlbumPipeline(
            images = images,
            filter = CollectionFilter(),
            sort = CollectionSort.TIME_NEWEST,
            needsFeatureLookup = false,
            timelineMonth = null,
            groupPeriod = GalleryGrouping.Period.PLACE,
            featureLookup = null,
            searchQuery = "p",
            placeLabels = mapOf(images[0].key to "成都市 金牛区", images[1].key to "成都市 金牛区")
        )
        assertTrue(p.gridCells.all { it is GalleryCell.Tile })
    }
}
