package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 四清单网格的角标。判不了就不画是硬规矩：NAS 侧的文件深扫覆盖不到，
 * 画错一个角标，用户就会在"这到底是实况还是普通图"上做出错误的取舍。
 */
class CollectionBadgesTest {

    private fun entry(id: String, live: Boolean?, recording: Boolean?) =
        CollectionEntry(id, "t", "s", false, 1L, 1L, isLive = live, isScreenRecording = recording)

    @Test
    fun deepScanHitsGetLabels() {
        assertEquals(listOf("Live"), entry("a", true, null).badgeLabels())
        assertEquals(listOf("录屏"), entry("b", null, true).badgeLabels())
    }

    /** 两个都命中时顺序固定，避免同一张图在不同页面上角标左右换位。 */
    @Test
    fun bothHitsKeepStableOrder() {
        assertEquals(listOf("Live", "录屏"), entry("a", true, true).badgeLabels())
    }

    /** null = "不知道"，与 false 一样不画。这是 NAS 侧条目的实际状态。 */
    @Test
    fun unknownAndFalseBothDrawNothing() {
        assertEquals(emptyList<String>(), entry("a", null, null).badgeLabels())
        assertEquals(emptyList<String>(), entry("b", false, false).badgeLabels())
        assertEquals(emptyList<String>(), entry("c", false, null).badgeLabels())
    }

    /** 混一份清单：只有命中项带角标，其余必须为空。 */
    @Test
    fun onlyHitsCarryBadgesInAMixedList() {
        val mixed = listOf(
            entry("hit-live", true, false),
            entry("miss", false, false),
            entry("unknown", null, null),
            entry("hit-rec", null, true)
        )
        assertEquals(
            listOf("hit-live" to listOf("Live"), "hit-rec" to listOf("录屏")),
            mixed.map { it.id to it.badgeLabels() }.filter { it.second.isNotEmpty() }
        )
    }
}
