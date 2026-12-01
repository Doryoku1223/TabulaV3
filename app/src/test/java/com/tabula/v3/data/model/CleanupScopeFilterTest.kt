package com.tabula.v3.data.model

import android.net.Uri
import com.tabula.v3.R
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
        // task: i18n-batch —— 文案已迁 strings_i18n_tail4.xml，纯函数只回资源键。
        assertEquals(R.string.scope_preset_anniversary, CleanupScopeFilter.labelRes(TimePreset.ANNIVERSARY))
        assertEquals(R.string.scope_preset_random_day, CleanupScopeFilter.labelRes(TimePreset.RANDOM_DAY))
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

    // ── r226：时间 Tab 多段（periods）筛选 ──
    // 这一分支以前每条目 × 每段都要 new 两个 Calendar（卡顿根因之一），改成了每次 apply 只算一次
    // 起止毫秒。**语义必须一字不差**，所以这里把边界钉住：段的两端含、跨段不含。

    private fun rangeWithPeriods(vararg periods: TimePeriod) = CleanupScope(
        time = TimePreset.RANGE, periods = TimePeriod.normalize(periods.toList())
    )

    @Test
    fun `多段并集命中段内每一天，段外一天都不多给`() {
        val images = listOf(
            image(1, at(2026, 10, 3)),
            image(2, at(2026, 10, 5)),
            image(3, at(2026, 10, 9)),   // 两段之间
            image(4, at(2026, 10, 20)),
            image(5, at(2026, 10, 31))
        )
        val scope = rangeWithPeriods(
            TimePeriod.days(2026, 10, 3, 5),
            TimePeriod.days(2026, 10, 20, 20)
        )

        assertEquals(
            listOf("1", "2", "4"),
            CleanupScopeFilter.apply(images, scope, nowMillis = now).map { it.id.toString() }
        )
    }

    @Test
    fun `段的两端含当天全天，次日零点不算`() {
        val lo = TimePeriod.days(2026, 10, 10, 12)
        val images = listOf(
            image(1, CalendarRangePolicy.dayStartMillis(2026, 10, 10)),
            image(2, CalendarRangePolicy.dayEndMillis(2026, 10, 12)),
            image(3, CalendarRangePolicy.dayStartMillis(2026, 10, 13)),
            image(4, CalendarRangePolicy.dayEndMillis(2026, 10, 9))
        )

        assertEquals(
            listOf("1", "2"),
            CleanupScopeFilter.apply(images, rangeWithPeriods(lo), nowMillis = now).map { it.id.toString() }
        )
    }

    @Test
    fun `整月段含当月每一天，不含上月末与下月初`() {
        val images = listOf(
            image(1, at(2026, 9, 30, 23)),
            image(2, at(2026, 10, 1, 0)),
            image(3, at(2026, 10, 31, 23)),
            image(4, at(2026, 11, 1, 0))
        )

        assertEquals(
            listOf("2", "3"),
            CleanupScopeFilter.apply(images, rangeWithPeriods(TimePeriod.wholeMonth(2026, 10)), nowMillis = now)
                .map { it.id.toString() }
        )
    }

    @Test
    fun `没有多段时退回单区间，r204 月历那条路径不受影响`() {
        val images = listOf(image(1, at(2026, 10, 4)), image(2, at(2026, 10, 8)))
        val scope = CleanupScope(
            time = TimePreset.RANGE,
            rangeStartMillis = CalendarRangePolicy.dayStartMillis(2026, 10, 5),
            rangeEndMillis = CalendarRangePolicy.dayEndMillis(2026, 10, 9)
        )

        assertEquals(
            listOf("2"),
            CleanupScopeFilter.apply(images, scope, nowMillis = now).map { it.id.toString() }
        )
    }

    // ── r947：时间下钻的输入池（年份条要跟着筛选联动） ──────────────────────────
    // 用户报：整理范围-时间里点筛选的「时间 / 类型」，下面的年份条不联动。

    @Test
    fun `applyForPicker 跟着类型走，年份条只看得到筛选后的年份`() {
        val images = listOf(image(1, at(2019, 3, 1)), image(2, now, isVideo = true))

        val picked = CleanupScopeFilter.applyForPicker(
            images, CleanupScope(filter = MediaFilter.VIDEO), nowMillis = now
        )

        assertEquals(listOf("2"), picked.map { it.id.toString() })
    }

    @Test
    fun `applyForPicker 跟着绝对时间预设走，今天只留今天`() {
        val images = listOf(image(1, at(2019, 10, 30)), image(2, now))

        val picked = CleanupScopeFilter.applyForPicker(
            images, CleanupScope(time = TimePreset.TODAY), nowMillis = now
        )

        assertEquals(listOf("2"), picked.map { it.id.toString() })
    }

    @Test
    fun `applyForPicker 绝不套已选段，否则选完第一段其它年就消失了`() {
        val images = listOf(image(1, at(2024, 3, 5)), image(2, now))
        val scope = CleanupScope(
            time = TimePreset.RANGE,
            periods = listOf(TimePeriod.wholeMonth(2024, 3))
        )

        val picked = CleanupScopeFilter.applyForPicker(images, scope, nowMillis = now)

        assertEquals(
            "已选段是这一页的选择结果，不能反过来裁剪选项池（否则第二段永远加不上）",
            listOf("1", "2"),
            picked.map { it.id.toString() }
        )
    }

    @Test
    fun `applyForPicker 默认范围零拷贝`() {
        val images = listOf(image(1, now))

        val picked = CleanupScopeFilter.applyForPicker(images, CleanupScope(), nowMillis = now)

        assertTrue("默认范围不该复制三万条", images === picked)
    }

    @Test
    fun `applyForPicker 类型是实况而特征库为空时给空表，不知道不等于不是`() {
        val images = listOf(image(1, now))

        assertTrue(
            CleanupScopeFilter.applyForPicker(
                images, CleanupScope(filter = MediaFilter.LIVE), nowMillis = now
            ).isEmpty()
        )
    }
}
