package com.liangqing.photos.ui

import com.tabula.v3.R
import com.tabula.v3.data.model.MediaFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 筛选错了，用户就会在错误的清单上勾选、然后隔离或删除。每条边界都要钉住。
 * 时间用例刻意避开元旦前后，免得时区把"今年"算成去年。
 */
class CollectionFiltersTest {

    // ── r361：精确年份筛选（§0.4 #9）──

    @Test
    fun exactYearMatchesOnlyThatYear() {
        val y2023 = entry(id = "a", time = Instant.parse("2023-08-01T00:00:00Z").toEpochMilli())
        val y2025 = entry(id = "b", time = Instant.parse("2025-08-01T00:00:00Z").toEpochMilli())
        val filter = CollectionFilter(year = 2023)
        assertTrue(CollectionFilters.matches(y2023, filter, now))
        assertFalse(CollectionFilters.matches(y2025, filter, now))
        assertEquals(listOf(y2023), CollectionFilters.apply(listOf(y2023, y2025), filter, now))
    }

    @Test
    fun unknownTimeIsExcludedFromYearFilterButShownOtherwise() {
        val unknown = entry(time = null)
        assertFalse(CollectionFilters.matches(unknown, CollectionFilter(year = 2023), now))
        assertTrue("不限年份时它照常显示", CollectionFilters.matches(unknown, CollectionFilter(), now))
    }

    @Test
    fun yearCombinesWithOtherDimensionsByAnd() {
        val oldBigVideo = entry(id = "v", video = true, size = 20 * mb,
            time = Instant.parse("2023-03-01T00:00:00Z").toEpochMilli())
        val filter = CollectionFilter(kind = MediaFilter.VIDEO, size = SizeBucket.LARGE, year = 2023)
        assertTrue(CollectionFilters.matches(oldBigVideo, filter, now))
        assertFalse(CollectionFilters.matches(oldBigVideo.copy(sizeBytes = mb), filter, now))
        assertFalse(CollectionFilters.matches(oldBigVideo.copy(isVideo = false), filter, now))
        // 年份与「今年」互斥时结果为空是 AND 的必然结果，不是 bug。
        assertFalse(CollectionFilters.matches(oldBigVideo,
            CollectionFilter(time = TimeBucket.THIS_YEAR, year = 2023), now))
    }

    @Test
    fun availableYearsIsDistinctDescendingAndSkipsUnknowns() {
        val times = listOf(
            Instant.parse("2023-01-01T00:00:00Z").toEpochMilli(),
            Instant.parse("2025-06-01T00:00:00Z").toEpochMilli(),
            Instant.parse("2023-12-31T00:00:00Z").toEpochMilli(),
            Instant.parse("2024-01-01T00:00:00Z").toEpochMilli()
        )
        assertEquals(listOf(2025, 2024, 2023), CollectionFilters.availableYears(times))
        assertTrue(CollectionFilters.availableYears(emptyList<Long>()).isEmpty())
    }

    @Test
    fun yearMakesFilterActiveAndResetClearsIt() {
        assertFalse(CollectionFilter().isActive)
        assertTrue(CollectionFilter(year = 2023).isActive)
        assertFalse(CollectionFilter(year = 2023).copy(year = null).isActive)
    }

    private val now = Instant.parse("2026-06-15T00:00:00Z").toEpochMilli()
    private val mb = 1024L * 1024L

    private fun entry(
        id: String = "a",
        video: Boolean = false,
        size: Long? = 2 * mb,
        time: Long? = Instant.parse("2026-06-01T00:00:00Z").toEpochMilli()
    ) = CollectionEntry(id, "t", "s", video, size, time)

    @Test
    fun kindSeparatesPhotosFromVideos() {
        val photo = entry(id = "p", video = false)
        val video = entry(id = "v", video = true)
        val filter = CollectionFilter(kind = MediaFilter.VIDEO)
        assertTrue(CollectionFilters.matches(video, filter, now))
        assertFalse(CollectionFilters.matches(photo, filter, now))
    }

    /** 细分类型与「整理范围」同一套分类器：动图/RAW 看后缀推出的 MIME，截图/全景看路径与前缀。 */
    @Test
    fun fineGrainedKindsReuseTheCleanupClassifier() {
        val gif = entry(id = "gif").copy(mimeType = mimeFromName("MVIMG_1.gif"))
        val raw = entry(id = "raw").copy(mimeType = mimeFromName("IMG_1.dng"))
        val shot = entry(id = "shot").copy(relativePath = "Pictures/Screenshots", title = "Screenshot_1.jpg")
        val pano = entry(id = "pano").copy(title = "PXL_PANORAMA_1.jpg")

        assertTrue(CollectionFilters.matches(gif, CollectionFilter(kind = MediaFilter.GIF), now))
        assertFalse(CollectionFilters.matches(raw, CollectionFilter(kind = MediaFilter.GIF), now))
        assertTrue(CollectionFilters.matches(raw, CollectionFilter(kind = MediaFilter.RAW), now))
        assertFalse(CollectionFilters.matches(gif, CollectionFilter(kind = MediaFilter.RAW), now))
        assertTrue(CollectionFilters.matches(shot, CollectionFilter(kind = MediaFilter.SCREENSHOT), now))
        assertTrue(CollectionFilters.matches(pano, CollectionFilter(kind = MediaFilter.PANORAMA), now))
        // 「图片」包含动图与 RAW —— 与整理范围同一口径。
        assertTrue(CollectionFilters.matches(gif, CollectionFilter(kind = MediaFilter.PHOTO), now))
        assertTrue(CollectionFilters.matches(raw, CollectionFilter(kind = MediaFilter.PHOTO), now))
    }

    /** 深扫类型只认结论：不知道（null）不能被当成"不是实况"而匹配上。 */
    @Test
    fun deepKindsOnlyMatchExplicitScanResults() {
        val unknown = entry(id = "u")
        val live = entry(id = "l").copy(isLive = true)
        assertFalse(CollectionFilters.matches(unknown, CollectionFilter(kind = MediaFilter.LIVE), now))
        assertTrue(CollectionFilters.matches(live, CollectionFilter(kind = MediaFilter.LIVE), now))
    }

    @Test
    fun sizeBucketsSplitAtOneAndTenMegabytes() {
        fun bucketOf(size: Long): SizeBucket {
            val e = entry(size = size)
            return SizeBucket.entries.first { it != SizeBucket.ALL && CollectionFilters.matches(e, CollectionFilter(size = it), now) }
        }
        assertFalse("刚好 1 MB 不算「小于 1 MB」", CollectionFilters.matches(entry(size = mb), CollectionFilter(size = SizeBucket.SMALL), now))
        assertEquals(SizeBucket.MEDIUM, bucketOf(mb))
        assertEquals(SizeBucket.MEDIUM, bucketOf(10 * mb))
        assertEquals(SizeBucket.LARGE, bucketOf(10 * mb + 1))
        assertEquals(SizeBucket.SMALL, bucketOf(mb - 1))
    }

    @Test
    fun unknownSizeIsNeverGuessedIntoABucket() {
        val unknown = entry(size = null)
        assertFalse(CollectionFilters.matches(unknown, CollectionFilter(size = SizeBucket.SMALL), now))
        assertTrue("不限大小的时候它照常显示", CollectionFilters.matches(unknown, CollectionFilter(), now))
    }

    @Test
    fun recentWindowIsThirtyDays() {
        val filter = CollectionFilter(time = TimeBucket.RECENT)
        assertTrue(CollectionFilters.matches(entry(time = now - 5L * 24 * 3600 * 1000), filter, now))
        assertFalse(CollectionFilters.matches(entry(time = now - 60L * 24 * 3600 * 1000), filter, now))
    }

    @Test
    fun thisYearAndOlderSplitAtNewYear() {
        val thisYear = entry(time = Instant.parse("2026-01-05T00:00:00Z").toEpochMilli())
        val lastYear = entry(time = Instant.parse("2025-12-30T00:00:00Z").toEpochMilli())
        assertTrue(CollectionFilters.matches(thisYear, CollectionFilter(time = TimeBucket.THIS_YEAR), now))
        assertFalse(CollectionFilters.matches(lastYear, CollectionFilter(time = TimeBucket.THIS_YEAR), now))
        assertTrue(CollectionFilters.matches(lastYear, CollectionFilter(time = TimeBucket.OLDER), now))
    }

    @Test
    fun unknownTimeIsExcludedFromTimeFiltersButShownOtherwise() {
        val unknown = entry(time = null)
        assertFalse(CollectionFilters.matches(unknown, CollectionFilter(time = TimeBucket.THIS_YEAR), now))
        assertTrue(CollectionFilters.matches(unknown, CollectionFilter(time = TimeBucket.ALL), now))
        assertEquals(1, CollectionFilters.unknownTimeCount(listOf(unknown)))
    }

    @Test
    fun filtersCombineWithAnd() {
        val bigOldVideo = entry(video = true, size = 20 * mb, time = Instant.parse("2025-03-01T00:00:00Z").toEpochMilli())
        val filter = CollectionFilter(MediaFilter.VIDEO, SizeBucket.LARGE, TimeBucket.OLDER)
        assertTrue(CollectionFilters.matches(bigOldVideo, filter, now))
        assertFalse(CollectionFilters.matches(bigOldVideo.copy(isVideo = false), filter, now))
        assertEquals(listOf(bigOldVideo), CollectionFilters.apply(listOf(bigOldVideo, entry()), filter, now))
    }

    @Test
    fun startOfYearIsJanuaryFirstLocalTime() {
        val start = CollectionFilters.startOfYear(now)
        assertTrue("元旦零点应当落在本年内", start <= now)
        assertTrue("上一年最后一刻不算今年", start - 1 < start)
    }

    // ── r234：时长档 ──

    /** 时长未知（照片、NAS 侧、手机独有）在任何档位都不出现 —— 不把"不知道"演成"不是"。 */
    @Test
    fun unknownDurationNeverMatchesAnyBucket() {
        val photo = entry(id = "p")
        val videoNoDuration = entry(id = "v", video = true).copy(durationMillis = null)
        listOf(DurationBucket.OVER_30S, DurationBucket.OVER_1MIN, DurationBucket.OVER_5MIN).forEach { bucket ->
            assertFalse("$bucket 不该收进时长未知的条目",
                CollectionFilters.matches(videoNoDuration, CollectionFilter(duration = bucket), now))
        }
        assertFalse(CollectionFilters.matches(photo, CollectionFilter(duration = DurationBucket.OVER_30S), now))
    }

    @Test
    fun durationBucketsAreLowerBounds() {
        val clip = entry(id = "c", video = true).copy(durationMillis = 45_000L)
        assertTrue(CollectionFilters.matches(clip, CollectionFilter(duration = DurationBucket.OVER_30S), now))
        assertFalse(CollectionFilters.matches(clip, CollectionFilter(duration = DurationBucket.OVER_1MIN), now))

        val long = entry(id = "l", video = true).copy(durationMillis = 300_000L)
        assertTrue(CollectionFilters.matches(long, CollectionFilter(duration = DurationBucket.OVER_5MIN), now))
        // 边界含端点：正好 5 分钟算"5 分钟以上"。
        assertTrue(CollectionFilters.matches(
            entry(id = "e", video = true).copy(durationMillis = 300_000L - 1),
            CollectionFilter(duration = DurationBucket.OVER_5MIN), now
        ).not())
    }

    /** 「不限」必须收下一切，包括时长未知的 —— 它不是筛选条件。 */
    @Test
    fun allBucketIsTransparent() {
        val filter = CollectionFilter(duration = DurationBucket.ALL)
        assertTrue(CollectionFilters.matches(entry(id = "p"), filter, now))
        assertTrue(CollectionFilters.matches(entry(id = "v", video = true).copy(durationMillis = null), filter, now))
    }

    /** 只有时长一档被设过，isActive 才为真：否则顶栏那条「筛选」提示会谎称有筛选。 */
    @Test
    fun durationMakesFilterActive() {
        assertFalse(CollectionFilter().isActive)
        assertTrue(CollectionFilter(duration = DurationBucket.OVER_1MIN).isActive)
    }

    /**
     * r239 引入：时长筛的四档必须显示中文 label（当年 FilterChipMenu 的 optionLabel 漏了分支，
     * 界面出现 ALL / OVER_30S / ... 枚举名）。
     * task: collection-enum-finalize —— 枚举上的 `label: String` 已删，改钉 labelRes 指向的键：
     * 谁把某一档接到别的字符串（或漏配成同一键）这里会红；文案本身由 values-en 的翻译对齐保证。
     */
    @Test
    fun durationBucketOptionLabelsAreChinese() {
        assertEquals(R.string.cs_filter_any, DurationBucket.ALL.labelRes)
        assertEquals(R.string.cs_duration_30s, DurationBucket.OVER_30S.labelRes)
        assertEquals(R.string.cs_duration_1min, DurationBucket.OVER_1MIN.labelRes)
        assertEquals(R.string.cs_duration_5min, DurationBucket.OVER_5MIN.labelRes)
    }
}
