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

    // ========== r485：封面口径 ==========

    @Test fun `NAS独有封面取清单里最新的一条而非身份排序第一条`() {
        // 顺序刻意按 identity：「a_old」在前（等于报告 sortedBy{key} 的头部），
        // 但它是最旧的 2020 年那张 —— 旧实现会一直拿它当封面 ⇒「缩略图永远不刷新」。
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(
                nasOnlyItem("a_old", millisAt(2020, 12, 1, 10, 0)),
                nasOnlyItem("z_new", millisAt(2026, 10, 30, 10, 0))
            ),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        assertEquals("/nas/z_new", counts.nasOnlyCoverPath)
    }

    @Test fun `NAS独有封面在时间全缺失时退回第一条`() {
        val counts = computeNasBacklogCounts(
            nasEnabled = true,
            report = report(nasOnlyItem("a_unknown", null), nasOnlyItem("b_unknown", null)),
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        // 没有时间也不能没封面：退回清单第一条，绝不显示图标占位。
        assertEquals("/nas/a_unknown", counts.nasOnlyCoverPath)
    }

    @Test fun `手机独有封面跳视频并取最新照片`() {
        val report = BacklogReport(
            nasOnly = emptyList(),
            phoneOnlyCount = 3,
            phoneOnly = listOf(
                phoneOnlyItem("old.jpg", 100001, millisAt(2024, 1, 1, 10, 0), MediaType.IMAGE),
                phoneOnlyItem("new.mp4", 100002, millisAt(2026, 11, 13, 9, 0), MediaType.VIDEO),
                phoneOnlyItem("mid.jpg", 100003, millisAt(2026, 5, 1, 10, 0), MediaType.IMAGE)
            ),
            alignedCount = 0, phoneTotal = 3, nasTotal = 0, block = null
        )
        val counts = computeNasBacklogCounts(
            nasEnabled = true, report = report,
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        // 视频不能当封面（没有 Coil 帧管线，会变空白格）；照片里取最新的 mid.jpg。
        assertEquals("content://media/external/images/media/100003", counts.phoneOnlyCoverUri)
    }

    @Test fun `大小不同封面跳过视频`() {
        val report = BacklogReport(
            nasOnly = emptyList(), phoneOnlyCount = 0, phoneOnly = emptyList(),
            sizeMismatch = listOf(
                com.liangqing.photos.sync.SizeMismatchItem(
                    displayName = "v.mp4", nasIdentity = Identity("v.mp4@1"),
                    nasPaths = listOf("/nas/v.mp4"), nasSizeBytes = 1,
                    phoneIdentity = Identity("v.mp4@2"), phoneUris = listOf("content://v"),
                    phoneSizeBytes = 2, phoneRelativePaths = listOf("DCIM/v.mp4"),
                    isVideo = true, timeMillis = millisAt(2026, 11, 1, 10, 0)
                ),
                com.liangqing.photos.sync.SizeMismatchItem(
                    displayName = "p.jpg", nasIdentity = Identity("p.jpg@1"),
                    nasPaths = listOf("/nas/p.jpg"), nasSizeBytes = 1,
                    phoneIdentity = Identity("p.jpg@2"), phoneUris = listOf("content://p"),
                    phoneSizeBytes = 2, phoneRelativePaths = listOf("DCIM/p.jpg"),
                    isVideo = false, timeMillis = millisAt(2025, 1, 1, 10, 0)
                )
            ),
            alignedCount = 0, phoneTotal = 0, nasTotal = 0, block = null
        )
        val counts = computeNasBacklogCounts(
            nasEnabled = true, report = report,
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        assertEquals("content://p", counts.sizeMismatchCoverUri)
    }

    @Test fun `封面候选链按时间从新到旧且最多四条`() {
        val report = report(
            *(1..6).map { i -> nasOnlyItem("n$i", millisAt(2026, 1, i, 10, 0)) }.toTypedArray()
        )
        val counts = computeNasBacklogCounts(
            nasEnabled = true, report = report,
            quarantineItems = emptyList(), quarantineCount = 0,
            showingCachedBacklog = false, quarantineCoverPath = null,
            scope = CleanupScope(), nowMillis = now
        )!!
        // 缓存清单可能指向已删除文件（真机 404），组件按这个顺序逐条退让。
        assertEquals(listOf("/nas/n6", "/nas/n5", "/nas/n4", "/nas/n3"), counts.nasOnlyCoverPaths)
        // 单值字段必须与候选链首项一致，避免两套口径。
        assertEquals(counts.nasOnlyCoverPaths.first(), counts.nasOnlyCoverPath)
    }

    private fun phoneOnlyItem(
        name: String,
        mediaId: Long,
        taken: Long?,
        type: MediaType
    ) = PhoneOnlyItem(
        identity = Identity("$name@100"),
        uris = listOf("content://media/external/images/media/$mediaId"),
        relativePaths = listOf("DCIM/$name"),
        mediaType = type,
        takenAtMillis = taken
    )
}
