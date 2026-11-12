package com.tabula.v3.ui.screens

import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.PhoneOnlyItem
import com.liangqing.photos.sync.MediaType
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.data.model.TimePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 图库「NAS 清单」四格计数/封面的计算（r135 从 DeckScreen 主函数抽出）。
 *
 * r454 护栏：四格必须与点进去的清单页**同一份全量数据**，整理范围
 * （今天 / 往年今日 / 选日期 / periods 多段 / 类型筛选）一概不影响。
 * 构造 BacklogReport/QuarantinedItem 触碰 Uri/路径类，走 Robolectric。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NasBacklogCountsCalcTest {

    private val now = millisAt(2026, 11, 3, 10, 0)

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        java.util.Calendar.getInstance().apply { set(year, month - 1, day, hour, minute, 0) }.timeInMillis

    private fun nasOnlyItem(name: String, modified: Long?) = NasOnlyItem(
        identity = Identity("$name@100"),
        paths = listOf("/nas/$name"),
        sizeBytes = 100L,
        lastModifiedMillis = modified
    )

    private fun quarantineItem(name: String, modified: Long?) = QuarantinedItem(
        path = com.liangqing.photos.nas.NasPath.of("/q/$name"),
        originalPath = com.liangqing.photos.nas.NasPath.of("/nas/$name"),
        month = "2026-11",
        displayName = name,
        sizeBytes = 100L,
        lastModifiedMillis = modified
    )

    private fun report(vararg items: NasOnlyItem) = BacklogReport(
        nasOnly = items.toList(),
        phoneOnlyCount = 0, phoneOnly = emptyList(), block = null,
        alignedCount = 0, phoneTotal = 0, nasTotal = items.size
    )

    @Test fun `未启用NAS时返回null`() {
        assertNull(
            computeNasBacklogCounts(
                nasEnabled = false, report = null, quarantineItems = emptyList(),
                quarantineCount = 5, showingCachedBacklog = false, quarantineCoverPath = null,
                scope = CleanupScope(), nowMillis = now
            )
        )
    }

    @Test fun `隔离区未加载时回退持久化计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true, report = null, quarantineItems = emptyList(),
            quarantineCount = 2126, showingCachedBacklog = true, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        assertEquals(2126, counts.quarantine)
        assertTrue(counts.fromCache)
    }

    @Test fun `四格计数等于清单条目数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(nasOnlyItem("a", now), nasOnlyItem("b", now)),
            quarantineItems = listOf(quarantineItem("q1", now), quarantineItem("q2", now)),
            quarantineCount = 0, showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        assertEquals(2, counts.nasOnly)
        assertEquals(2, counts.quarantine)
    }

    @Test fun `今天范围不影响四格计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(nasOnlyItem("today", now), nasOnlyItem("yesterday", now - 86_400_000L)),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(time = TimePreset.TODAY), nowMillis = now
        )!!
        assertEquals(2, counts.nasOnly)
    }

    @Test fun `往年今日范围不影响四格计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(
                nasOnlyItem("thisyear", now),
                nasOnlyItem("lastyear", millisAt(2025, 11, 3, 9, 0)),
                nasOnlyItem("otherday", millisAt(2025, 11, 4, 9, 0))
            ),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(time = TimePreset.ANNIVERSARY), nowMillis = now
        )!!
        assertEquals(3, counts.nasOnly)
    }

    @Test fun `类型筛选不影响四格计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = BacklogReport(
                nasOnly = emptyList(),
                phoneOnlyCount = 2,
                phoneOnly = listOf(
                    PhoneOnlyItem(
                        identity = Identity("v.mp4@1"), uris = listOf("content://media/external/video/media/1"),
                        relativePaths = listOf("DCIM/"), mediaType = MediaType.VIDEO, takenAtMillis = now
                    ),
                    PhoneOnlyItem(
                        identity = Identity("p.jpg@1"), uris = listOf("content://media/external/images/media/2"),
                        relativePaths = listOf("DCIM/"), mediaType = MediaType.IMAGE, takenAtMillis = now
                    )
                ),
                block = null, alignedCount = 0, phoneTotal = 2, nasTotal = 0
            ),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(filter = MediaFilter.VIDEO), nowMillis = now
        )!!
        assertEquals(2, counts.phoneOnly)
    }

    @Test fun `periods单段不影响四格计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(
                nasOnlyItem("sep", millisAt(2026, 9, 15, 10, 0)),
                nasOnlyItem("oct", millisAt(2026, 10, 15, 10, 0))
            ),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(time = TimePreset.RANGE, periods = listOf(TimePeriod(2026, 9, 1, 30))),
            nowMillis = now
        )!!
        assertEquals(2, counts.nasOnly)
    }

    @Test fun `periods多段不影响四格计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(
                nasOnlyItem("sep", millisAt(2026, 9, 15, 10, 0)),
                nasOnlyItem("oct", millisAt(2026, 10, 15, 10, 0)),
                nasOnlyItem("nov", millisAt(2026, 11, 5, 10, 0))
            ),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(
                time = TimePreset.RANGE,
                periods = listOf(TimePeriod(2026, 9, 1, 30), TimePeriod(2026, 11, 1, 30))
            ),
            nowMillis = now
        )!!
        assertEquals(3, counts.nasOnly)
    }

    @Test fun `时间读不到的条目仍计入`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(nasOnlyItem("unknown", null), nasOnlyItem("sep", millisAt(2026, 9, 15, 10, 0))),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(time = TimePreset.RANGE, periods = listOf(TimePeriod(2026, 9, 1, 30))),
            nowMillis = now
        )!!
        // NAS 远端条目读不到时间时也要显示（清单页的 items 里有它），不能凭空少一项。
        assertEquals(2, counts.nasOnly)
    }

    @Test fun `旧单区间不影响四格计数`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(
                nasOnlyItem("sep", millisAt(2026, 9, 15, 10, 0)),
                nasOnlyItem("oct", millisAt(2026, 10, 15, 10, 0))
            ),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(
                time = TimePreset.RANGE,
                rangeStartMillis = millisAt(2026, 9, 1, 0, 0),
                rangeEndMillis = millisAt(2026, 9, 30, 23, 59)
            ),
            nowMillis = now
        )!!
        assertEquals(2, counts.nasOnly)
    }

    @Test fun `隔离区取实时条目数且不受范围筛`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true, report = null,
            quarantineItems = listOf(
                quarantineItem("sep", millisAt(2026, 9, 15, 10, 0)),
                quarantineItem("oct", millisAt(2026, 10, 15, 10, 0))
            ),
            quarantineCount = 2126, showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(time = TimePreset.RANGE, periods = listOf(TimePeriod(2026, 9, 1, 30))),
            nowMillis = now
        )!!
        // r454 拍板：隔离区不特殊化，与另三格同一口径（清单页 listing 有几项就显示几项）。
        assertEquals(2, counts.quarantine)
    }
}
