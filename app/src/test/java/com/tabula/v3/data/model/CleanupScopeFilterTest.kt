package com.tabula.v3.data.model

import android.net.Uri
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.CleanupScopeFilter
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

/**
 * 整理范围的三段与关系。
 *
 * 时间一律从外面注入，否则"今天/往年今日"这种条件在单测里只能靠机器时钟，换个时区或跨午夜就假失败。
 */
@RunWith(RobolectricTestRunner::class)
class CleanupScopeFilterTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun image(
        id: Long,
        millis: Long,
        bucket: String = "Camera",
        name: String = "IMG_$id.jpg",
        mime: String? = "image/jpeg",
        path: String = "DCIM/Camera/",
        isVideo: Boolean = false
    ) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = name,
        dateModified = millis,
        size = 1000L,
        width = 4000,
        height = 3000,
        bucketDisplayName = bucket,
        isVideo = isVideo,
        mimeType = mime,
        relativePath = path
    )

    private val now = at(2026, 10, 30, 12)

    @Test
    fun defaultScopeAdmitsEverything() {
        val images = listOf(image(1, at(2019, 3, 1)), image(2, now))

        assertEquals(2, CleanupScopeFilter.count(images, CleanupScope(), nowMillis = now))
    }

    /** 「往年今日」= 同月同日 + 必须是往年。今天那张不算，差一天也不算。 */
    @Test
    fun anniversaryMeansSameDayInEarlierYearsNotLastYearOnly() {
        val images = listOf(
            image(1, at(2024, 10, 30)),   // 往年同月同日 → 中
            image(2, at(2019, 10, 30)),   // 更早一年 → 也要中（只看去年就会漏它）
            image(3, now),                // 就是今天 → 不中
            image(4, at(2023, 10, 29))    // 差一天 → 不中
        )

        val picked = CleanupScopeFilter.apply(
            images, CleanupScope(time = TimePreset.ANNIVERSARY), nowMillis = now
        )

        assertEquals(listOf(1L, 2L), picked.map { it.id })
    }

    @Test
    fun todayPresetOnlyTakesToday() {
        val images = listOf(image(1, at(2026, 10, 30, 0)), image(2, at(2026, 10, 30, 23)), image(3, at(2026, 10, 29)))

        val picked = CleanupScopeFilter.apply(images, CleanupScope(time = TimePreset.TODAY), nowMillis = now)

        assertEquals(listOf(1L, 2L), picked.map { it.id })
    }

    /** 随机一天必须可复现（同种子同结果），且落在过去而不是今天。 */
    @Test
    fun randomDayIsDeterministicAndInthePast() {
        val images = (1L..40L).map { image(it, at(2026, 10, 30) - it * 24L * 3600 * 1000) }

        val first = CleanupScopeFilter.apply(images, CleanupScope(time = TimePreset.RANDOM_DAY, randomSeed = 7L), nowMillis = now)
        val again = CleanupScopeFilter.apply(images, CleanupScope(time = TimePreset.RANDOM_DAY, randomSeed = 7L), nowMillis = now)

        assertEquals("同种子必须给同一天", first.map { it.id }, again.map { it.id })
        assertTrue("随机一天不该总落在今天", first.isEmpty() || !first.all { it.dateModified >= at(2026, 10, 30) })
    }

    @Test
    fun rangeIsInclusiveOnBothEnds() {
        val images = listOf(image(1, at(2026, 1, 1)), image(2, at(2026, 6, 6)), image(3, at(2026, 12, 31)))

        val picked = CleanupScopeFilter.apply(
            images,
            CleanupScope(time = TimePreset.RANGE, rangeStartMillis = at(2026, 1, 1), rangeEndMillis = at(2026, 6, 6)),
            nowMillis = now
        )

        assertEquals(listOf(1L, 2L), picked.map { it.id })
    }

    /** 三段是与关系，不是各取一段再拼起来。注意 GIF 也算"图片"（见 MediaFilter.PHOTO 的定义）。 */
    @Test
    fun threeSectionsAreConjunctive() {
        val images = listOf(
            image(1, at(2024, 10, 30), bucket = "Camera"),
            image(2, at(2024, 10, 30), bucket = "WeiXin"),
            image(3, at(2024, 5, 1), bucket = "Camera"),
            image(4, at(2024, 10, 30), bucket = "Camera", mime = "image/gif", name = "a.gif")
        )

        val picked = CleanupScopeFilter.apply(
            images,
            CleanupScope(time = TimePreset.ANNIVERSARY, bucketName = "Camera", filter = MediaFilter.PHOTO),
            nowMillis = now
        )

        assertEquals(listOf(1L, 4L), picked.map { it.id })

        // 换成「动图」就只剩那一张 GIF —— 证明类型段真的在起作用，而不是被"图片"吃掉了
        val gifsOnly = CleanupScopeFilter.apply(
            images,
            CleanupScope(time = TimePreset.ANNIVERSARY, bucketName = "Camera", filter = MediaFilter.GIF),
            nowMillis = now
        )
        assertEquals(listOf(4L), gifsOnly.map { it.id })
    }

    /** GIF/RAW 靠真实 MIME 列。没有 mime（老数据/查询没带）时不能瞎猜成 GIF，但仍算图片。 */
    @Test
    fun typeFiltersUseTheRealMimeColumn() {
        val images = listOf(
            image(1, now, mime = "image/gif", name = "a.gif"),
            image(2, now, mime = "image/jpeg"),
            image(3, now, mime = null, name = "unknown")
        )

        assertEquals(
            listOf(1L),
            CleanupScopeFilter.apply(images, CleanupScope(filter = MediaFilter.GIF), nowMillis = now).map { it.id }
        )
        assertEquals(
            "「图片」段就是「非视频」，GIF 与查不出 MIME 的都在里面",
            listOf(1L, 2L, 3L),
            CleanupScopeFilter.apply(images, CleanupScope(filter = MediaFilter.PHOTO), nowMillis = now).map { it.id }
        )
    }

    @Test
    fun videoFilterTakesTheVideoTableNotTheExtension() {
        val images = listOf(
            image(1, now, name = "clip.mp4", mime = "image/jpeg"),          // 名字像视频但不是
            image(2, now, name = "IMG_1.jpg", mime = "video/mp4", isVideo = true)
        )

        assertEquals(
            listOf(2L),
            CleanupScopeFilter.apply(images, CleanupScope(filter = MediaFilter.VIDEO), nowMillis = now).map { it.id }
        )
        assertFalse(
            "视频不能同时被算进照片",
            CleanupScopeFilter.apply(images, CleanupScope(filter = MediaFilter.PHOTO), nowMillis = now).map { it.id }.contains(2L)
        )
    }

    @Test
    fun labelsAreSharedWithTheUi() {
        assertEquals("往年今日", CleanupScopeFilter.labelOf(TimePreset.ANNIVERSARY))
        assertEquals("随机一天", CleanupScopeFilter.labelOf(TimePreset.RANDOM_DAY))
    }

    @Test
    fun defaultScopeIsRecognisedAsSuch() {
        assertTrue(CleanupScope().isDefault)
        assertFalse(CleanupScope(bucketName = "Camera").isDefault)
        assertFalse(CleanupScope(filter = MediaFilter.GIF).isDefault)
    }

    // ---------- 深扫类型（实况 / 屏幕录制）----------

    /** 还没扫过时，"实况"不能返回全部 —— 不知道 ≠ 是。 */
    @Test
    fun liveFilterWithoutScanMatchesNothing() {
        val images = listOf(image(1, now), image(2, now))

        val result = CleanupScopeFilter.apply(images, CleanupScope(filter = MediaFilter.LIVE), nowMillis = now)

        assertTrue("没有缓存时必须空，否则会把整个库当成实况", result.isEmpty())
    }

    @Test
    fun liveFilterUsesCachedFeaturePerUri() {
        val images = listOf(image(1, now), image(2, now))
        val lookup = MediaFeatureLookup { uri ->
            if (uri.endsWith("/2")) MediaFeature(isLive = true, isScreenRecording = false) else MediaFeature(false, false)
        }

        val result = CleanupScopeFilter.apply(
            images, CleanupScope(filter = MediaFilter.LIVE), nowMillis = now, features = lookup
        )

        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun screenRecordingFilterUsesCachedFeature() {
        val images = listOf(
            image(1, now),
            image(2, now, isVideo = true, name = "VID_2.mp4", mime = "video/mp4")
        )
        val lookup = MediaFeatureLookup { uri ->
            if (uri.endsWith("/2")) MediaFeature(isLive = false, isScreenRecording = true) else MediaFeature(false, false)
        }

        val result = CleanupScopeFilter.apply(
            images, CleanupScope(filter = MediaFilter.SCREEN_RECORDING), nowMillis = now, features = lookup
        )

        assertEquals(listOf(2L), result.map { it.id })
    }

    /** 计数与筛选必须同源：按钮上的数字与点进去的张数不一致，比不给筛选更危险。 */
    @Test
    fun countAgreesWithApplyWhenFeaturesAreSupplied() {
        val images = (1L..10L).map { image(it, now) }
        val lookup = MediaFeatureLookup { uri ->
            if (uri.last() in "13579") MediaFeature(isLive = true, isScreenRecording = false) else MediaFeature(false, false)
        }
        val scope = CleanupScope(filter = MediaFilter.LIVE)

        assertEquals(
            CleanupScopeFilter.apply(images, scope, nowMillis = now, features = lookup).size,
            CleanupScopeFilter.count(images, scope, nowMillis = now, features = lookup)
        )
    }
}
