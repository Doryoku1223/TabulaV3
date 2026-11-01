package com.liangqing.photos.ui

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
}
