package com.tabula.v3.ui.components

import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r562（夜班「存储占用分析」刀二）：MonthDrillAgg 聚合的容量口径。
 *
 * 钉三件事：
 * ① 年聚合 bytes = 该年全部条目 size 之和（含视频）；
 * ② 月聚合 bytes = 该月条目 size 之和，年值 = 各月之和（守恒）；
 * ③ 空桶（该月无条目）不出现，缺月不炸。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MonthDrillAggTest {

    /** 2026-03-15 10:00 local（只用年月桶位，时区不影响断言的桶归属）。 */
    private fun image(id: Long, y: Int, m: Int, size: Long, video: Boolean = false) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_$id.jpg",
        dateModified = java.util.Calendar.getInstance().apply {
            clear()
            set(y, m - 1, 15, 10, 0, 0)
        }.timeInMillis,
        size = size,
        width = 100,
        height = 100,
        bucketDisplayName = "Camera",
        isVideo = video
    )

    @Test
    fun `年聚合容量等于该年全部条目之和`() {
        val agg = MonthDrillAgg.build(
            listOf(
                image(1, 2026, 3, 1_500_000_000),
                image(2, 2026, 5, 500_000_000, video = true)
            )
        )
        assertEquals(2_000_000_000L, agg.getValue(2026).bytes)
        assertEquals(2, agg.getValue(2026).total)
        assertEquals(1, agg.getValue(2026).videos)
    }

    @Test
    fun `月聚合容量与年值守恒`() {
        val agg = MonthDrillAgg.build(
            listOf(
                image(1, 2025, 12, 300L),
                image(2, 2025, 12, 700L),
                image(3, 2025, 12, 200L, video = true),
                image(4, 2026, 1, 1_000L)
            )
        )
        assertEquals(1_200L, agg.getValue(2025).months.getValue(12).bytes)
        assertEquals(1_000L, agg.getValue(2026).months.getValue(1).bytes)
        assertEquals(agg.getValue(2025).months.values.sumOf { it.bytes }, agg.getValue(2025).bytes)
    }

    @Test
    fun `缺月桶不出现不炸`() {
        val agg = MonthDrillAgg.build(listOf(image(1, 2026, 3, 42L)))
        assertEquals(false, agg.getValue(2026).months.containsKey(4))
        assertEquals(42L, agg.getValue(2026).months.getValue(3).bytes)
    }

    // ── r948：视频桶的封面 ─────────────────────────────────────────────────────
    // 用户报：整理范围-时间 → 筛选「视频」→ 展开年份条，有视频的月份是空白。

    @Test
    fun `纯视频月份给出视频封面，不再空白`() {
        val agg = MonthDrillAgg.build(listOf(image(7, 2026, 5, 1_000, video = true)))
        val may = agg.getValue(2026).months.getValue(5)
        assertEquals("视频不能当静态封面", null, may.cover)
        assertEquals("content://media/external/images/media/7", may.videoCover)
        assertEquals(1, may.videos)
    }

    @Test
    fun `纯视频日的封面走 videoCover`() {
        val agg = MonthDrillAgg.build(listOf(image(9, 2026, 5, 1_000, video = true)))
        val day = agg.getValue(2026).months.getValue(5).days.getValue(15)
        assertEquals(null, day.cover)
        assertEquals("content://media/external/images/media/9", day.videoCover)
    }

    @Test
    fun `同月有图也有视频时，静态封面优先且视频封面仍记下`() {
        val agg = MonthDrillAgg.build(
            listOf(
                image(1, 2026, 5, 1_000),
                image(2, 2026, 5, 1_000, video = true)
            )
        )
        val may = agg.getValue(2026).months.getValue(5)
        assertEquals("content://media/external/images/media/1", may.cover)
        assertEquals("content://media/external/images/media/2", may.videoCover)
    }
}
