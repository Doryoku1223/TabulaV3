package com.tabula.v3.ui.screens

import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 相册宫格按天/月/年分组（r179 任务F）。要紧的守恒：Tile 数 == 输入数，
 * 分组只是换摆法；组顺序与输入顺序一致（不重排）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GalleryGroupingTest {

    private fun image(id: Long, dateTaken: Long?, dateModified: Long = 1_000_000L) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "p$id.jpg",
        dateModified = dateModified,
        size = 100L,
        width = 10,
        height = 10,
        bucketDisplayName = null,
        dateTaken = dateTaken
    )

    private fun millis(y: Int, m: Int, d: Int): Long =
        java.util.Calendar.getInstance().apply {
            clear(); set(y, m - 1, d, 12, 0, 0)
        }.timeInMillis

    @Test fun `NONE 原样返回不加标题`() {
        val images = listOf(image(1, millis(2026, 11, 4)), image(2, millis(2026, 11, 1)))
        val cells = GalleryGrouping.cells(images, GalleryGrouping.Period.NONE)
        assertTrue(cells.all { it is GalleryCell.Tile })
        assertEquals(2, cells.size)
    }

    @Test fun `按天分组同日同组跨日新组`() {
        val images = listOf(
            image(1, millis(2026, 11, 4)),
            image(2, millis(2026, 11, 4)),
            image(3, millis(2026, 11, 3))
        )
        val cells = GalleryGrouping.cells(images, GalleryGrouping.Period.DAY)
        assertEquals(5, cells.size) // Header + 2 Tile + Header + 1 Tile
        val h1 = cells[0] as GalleryCell.Header
        assertEquals("2026-11-04", h1.label)
        assertEquals(2, h1.count)
        val h2 = cells[3] as GalleryCell.Header
        assertEquals("2026-11-03", h2.label)
        assertEquals(1, h2.count)
    }

    @Test fun `按月分组跨月新组`() {
        val images = listOf(
            image(1, millis(2026, 11, 1)),
            image(2, millis(2026, 10, 30))
        )
        val cells = GalleryGrouping.cells(images, GalleryGrouping.Period.MONTH)
        assertEquals(listOf("2026年11月", "2026年10月"), cells.filterIsInstance<GalleryCell.Header>().map { it.label })
    }

    @Test fun `按年分组跨年新组`() {
        val images = listOf(image(1, millis(2026, 1, 1)), image(2, millis(2025, 12, 31)))
        val labels = GalleryGrouping.cells(images, GalleryGrouping.Period.YEAR)
            .filterIsInstance<GalleryCell.Header>().map { it.label }
        assertEquals(listOf("2026年", "2025年"), labels)
    }

    @Test fun `dateTaken 缺失退回 dateModified`() {
        val image = image(1, null, dateModified = millis(2026, 3, 15))
        val label = GalleryGrouping.labelOf(image, GalleryGrouping.Period.MONTH)
        assertEquals("2026年3月", label)
    }

    // ---- r186 单位纠偏（真机 Screenshots 相册年份 58814 实锤）----

    @Test fun `微秒值归一到正确年份`() {
        // 2026-03-18 的微秒 ≈1.77e15，直接当毫秒就是 58814 年
        val micros = millis(2026, 3, 18) * 1000
        val image = image(1, null, dateModified = micros)
        val label = GalleryGrouping.labelOf(image, GalleryGrouping.Period.DAY)
        assertEquals("2026-03-18", label)
    }

    @Test fun `秒值归一到正确年份`() {
        val seconds = millis(2026, 3, 18) / 1000
        val image = image(1, null, dateModified = seconds)
        val label = GalleryGrouping.labelOf(image, GalleryGrouping.Period.DAY)
        assertEquals("2026-03-18", label)
    }

    @Test fun `正常毫秒值不受纠偏影响`() {
        val normal = millis(2026, 3, 18)
        assertEquals(normal, GalleryGrouping.normalizeMillis(normal))
    }

    @Test fun `分组用纠偏后的时间渲染标题`() {
        val micros = millis(2026, 3, 18) * 1000
        val image = image(1, null, dateModified = micros)
        val cells = GalleryGrouping.cells(listOf(image), GalleryGrouping.Period.DAY)
        assertEquals("2026-03-18", (cells[0] as GalleryCell.Header).label)
    }

    @Test fun `守恒 Tile 数等于输入数`() {
        val images = (1..7).map { image(it.toLong(), millis(2026, 11, it % 3 + 1)) }
        val cells = GalleryGrouping.cells(images, GalleryGrouping.Period.DAY)
        assertEquals(7, cells.count { it is GalleryCell.Tile })
    }

    private data class Entry(val id: String, val millis: Long?)

    // ---- r190 groupByTime（NAS 四清单的通用分组，条目非 ImageFile）----

    @Test fun `groupByTime 按天切组且守恒`() {
        val entries = listOf(
            Entry("a", millis(2026, 11, 4)),
            Entry("b", millis(2026, 11, 4)),
            Entry("c", millis(2026, 11, 3))
        )
        val groups = GalleryGrouping.groupByTime(entries, GalleryGrouping.Period.DAY, millisOf = { it.millis })
        assertEquals(2, groups.size)
        assertEquals("2026-11-04", groups[0].label)
        assertEquals(2, groups[0].count)
        assertEquals("2026-11-03", groups[1].label)
        assertEquals(1, groups[1].count)
        assertEquals(3, groups.sumOf { it.items.size })  // 守恒
    }

    @Test fun `groupByTime 微秒单位纠偏`() {
        val entries = listOf(Entry("a", millis(2026, 3, 18) * 1000))
        val groups = GalleryGrouping.groupByTime(entries, GalleryGrouping.Period.DAY, millisOf = { it.millis })
        assertEquals("2026-03-18", groups[0].label)
    }

    @Test fun `groupByTime null 时间归入未知时间组`() {
        val entries = listOf(Entry("a", null), Entry("b", millis(2026, 11, 4)))
        val groups = GalleryGrouping.groupByTime(entries, GalleryGrouping.Period.MONTH, millisOf = { it.millis })
        assertEquals(2, groups.size)
        assertEquals(GalleryGrouping.UNKNOWN_TIME, groups[0].label)
        assertEquals("2026年11月", groups[1].label)
    }

    @Test fun `groupByTime 单位纠偏后秒值不再进未知组`() {
        val entries = listOf(Entry("a", millis(2026, 3, 18) / 1000))
        val groups = GalleryGrouping.groupByTime(entries, GalleryGrouping.Period.DAY, millisOf = { it.millis })
        assertEquals("2026-03-18", groups[0].label)
    }

    // r253（A2①）：1970 边缘——坏元数据归一后仍在 1971 前，统一归「未知时间」组。

    @Test fun `1970边缘_按天归未知时间`() {
        val cells = GalleryGrouping.cells(
            listOf(image(1, dateTaken = 100L)), GalleryGrouping.Period.DAY
        )
        val header = cells.filterIsInstance<GalleryCell.Header>().single()
        assertEquals("未知时间", header.label)
        assertEquals(1, header.count)
    }

    @Test fun `1970边缘_按月按年同样归未知时间`() {
        val img = listOf(image(1, dateTaken = 0L))
        assertEquals(
            "未知时间",
            GalleryGrouping.cells(img, GalleryGrouping.Period.MONTH)
                .filterIsInstance<GalleryCell.Header>().single().label
        )
        assertEquals(
            "未知时间",
            GalleryGrouping.cells(img, GalleryGrouping.Period.YEAR)
                .filterIsInstance<GalleryCell.Header>().single().label
        )
    }

    @Test fun `正常时间戳不受守卫影响`() {
        val cells = GalleryGrouping.cells(
            listOf(image(1, dateTaken = 1_793_884_800_000L)),  // 2026-11-06 前后
            GalleryGrouping.Period.DAY
        )
        val header = cells.filterIsInstance<GalleryCell.Header>().single()
        assertTrue(header.label.startsWith("202"))
    }

    // ---- r590 按地点分组：标签由外部索引提供，切组规则与 FOLDER 同款 ----

    @Test fun `PLACE 先按标签排序再切组且守恒`() {
        val images = listOf(
            image(1, millis(2026, 11, 4)),
            image(2, millis(2026, 11, 3)),
            image(3, millis(2026, 11, 2))
        )
        val labels = mapOf(
            "p1.jpg" to "成都市 金牛区",
            "p2.jpg" to "成都市 武侯区",
            "p3.jpg" to "成都市 金牛区"
        )
        val cells = GalleryGrouping.cells(images, GalleryGrouping.Period.PLACE) {
            labels[it.displayName].orEmpty()
        }
        val headers = cells.filterIsInstance<GalleryCell.Header>()
        // 与 FOLDER 同口径：按标签升序排（中文 Unicode 序，武 U+6B66 在金 U+91D1 前）
        assertEquals(listOf("成都市 武侯区", "成都市 金牛区"), headers.map { it.label })
        assertEquals(listOf(1, 2), headers.map { it.count })
        // 组内保持输入（时间）序：金牛区组里 1 在 3 前
        assertEquals(
            listOf(2L, 1L, 3L),
            cells.filterIsInstance<GalleryCell.Tile>().map { it.image.id }
        )
    }

    @Test fun `PLACE 空标签归未知地点组`() {
        val images = listOf(image(1, millis(2026, 11, 4)), image(2, millis(2026, 11, 3)))
        val cells = GalleryGrouping.cells(images, GalleryGrouping.Period.PLACE)
        val header = cells.filterIsInstance<GalleryCell.Header>().single()
        assertEquals(GalleryGrouping.UNKNOWN_PLACE, header.label)
        assertEquals(2, header.count)
        assertEquals(2, cells.count { it is GalleryCell.Tile })
    }

    @Test fun `PLACE 的 labelOf 不走时间标签`() {
        assertEquals("", GalleryGrouping.labelOf(image(1, millis(2026, 11, 4)), GalleryGrouping.Period.PLACE))
    }
}