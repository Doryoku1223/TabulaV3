package com.liangqing.photos.deck

import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.data.model.TimePreset
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r663 用户报障「整理范围选中 nas 的文件后…整理照片的分组在这没起作用，所有照片都进牌堆了」：
 * NAS 侧必须与手机牌堆同一个「时间 + 类型」口径。
 */
class NasDeckScopeTest {

    private fun item(name: String, at: Long?, video: Boolean = false) = DeckMedia(
        source = DeckSource.NAS_ONLY,
        key = name,
        displayName = name,
        isVideo = video,
        nasPaths = listOf("/root/$name"),
        timeMillis = at
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val c = Calendar.getInstance()
        c.set(year, month - 1, day, hour, 0, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    @Test
    fun `type filter covers photo video gif raw and refuses conservative-only tiers`() {
        val items = listOf(
            item("a.jpg", at(2026, 11, 1)),
            item("b.mp4", at(2026, 11, 1), video = true),
            item("c.gif", at(2026, 11, 1)),
            item("d.CR3", at(2026, 11, 1))
        )
        assertEquals(listOf("a.jpg", "c.gif", "d.CR3"), NasDeckScope.filterByType(items, MediaFilter.PHOTO).map { it.displayName })
        assertEquals(listOf("b.mp4"), NasDeckScope.filterByType(items, MediaFilter.VIDEO).map { it.displayName })
        assertEquals(listOf("c.gif"), NasDeckScope.filterByType(items, MediaFilter.GIF).map { it.displayName })
        assertEquals(listOf("d.CR3"), NasDeckScope.filterByType(items, MediaFilter.RAW).map { it.displayName })
        assertEquals(emptyList<DeckMedia>(), NasDeckScope.filterByType(items, MediaFilter.LIVE))
        assertEquals(true, NasDeckScope.unsupportedByNas(MediaFilter.SCREEN_RECORDING))
    }

    @Test
    fun `today preset keeps only the same calendar day`() {
        val now = at(2026, 11, 20, 9)
        val items = listOf(
            item("today.jpg", at(2026, 11, 20, 8)),
            item("yesterday.jpg", at(2026, 11, 19, 23))
        )
        val out = NasDeckScope.apply(items, CleanupScope(time = TimePreset.TODAY), now)
        assertEquals(listOf("today.jpg"), out.map { it.displayName })
    }

    @Test
    fun `range preset honors multi periods and falls back to the single range`() {
        val items = listOf(
            item("in-oct.jpg", at(2026, 10, 5)),
            item("in-nov.jpg", at(2026, 11, 5)),
            item("outside.jpg", at(2026, 9, 5))
        )
        val periods = listOf(TimePeriod(2026, 10, 1, 31), TimePeriod(2026, 11, 1, 30))
        val byPeriods = NasDeckScope.apply(items, CleanupScope(time = TimePreset.RANGE, periods = periods), at(2026, 11, 20))
        assertEquals(listOf("in-oct.jpg", "in-nov.jpg"), byPeriods.map { it.displayName })

        val bySingle = NasDeckScope.apply(
            items,
            CleanupScope(
                time = TimePreset.RANGE,
                rangeStartMillis = at(2026, 11, 1, 0),
                rangeEndMillis = at(2026, 11, 30, 23)
            ),
            at(2026, 11, 20)
        )
        assertEquals(listOf("in-nov.jpg"), bySingle.map { it.displayName })
    }

    @Test
    fun `items without time are dropped by time presets but kept under all`() {
        val items = listOf(item("unknown.jpg", null))
        assertEquals(1, NasDeckScope.apply(items, CleanupScope(time = TimePreset.ALL), at(2026, 11, 20)).size)
        assertEquals(0, NasDeckScope.apply(items, CleanupScope(time = TimePreset.TODAY), at(2026, 11, 20)).size)
    }
}