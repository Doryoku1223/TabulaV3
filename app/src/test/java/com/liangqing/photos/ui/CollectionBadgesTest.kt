package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 四清单网格的角标。判不了就不画是硬规矩：NAS 侧的文件深扫覆盖不到，
 * 画错一个角标，用户就会在"这到底是实况还是普通图"上做出错误的取舍。
 *
 * r542：实况不再出文字方签（与手机图集宫格统一成右下角同心圆），
 * 且两类标注都要跟随「设置 → 标识显示 → 显示 Live 照片」开关。
 *
 * r921：`badgeLabels` / `entryBadges` 起收一个 `recordingLabel`（生产侧走
 * `R.string.cs_recording_badge`，由 `CollectionDerived.build(resources)` 传入）。
 * 这里用中文当 fixture，继续钉住「角标文案就是它」的契约。
 */
class CollectionBadgesTest {

    private val REC = "录屏"


    private fun entry(id: String, live: Boolean?, recording: Boolean?) =
        CollectionEntry(id, "t", "s", false, 1L, 1L, isLive = live, isScreenRecording = recording)

    /** 实况改走 [com.tabula.v3.ui.components.LivePhotoMiniBadge]，文字签里不能再出现「Live」。 */
    @Test
    fun liveGoesToCircleBadgeNotText() {
        val live = entry("a", true, null)
        assertEquals(emptyList<String>(), live.badgeLabels(REC))
        assertTrue(live.entryBadges(true, REC).isLive)
    }

    @Test
    fun screenRecordingKeepsTextBadge() {
        assertEquals(listOf("录屏"), entry("b", null, true).badgeLabels(REC))
    }

    /** 开关关掉 ⇒ 文字签与实况位一起消失（NAS 侧以前常显，是用户报障点）。 */
    @Test
    fun switchOffHidesBothKinds() {
        val both = entry("a", true, true)
        val off = both.entryBadges(false, REC)
        assertEquals(emptyList<String>(), off.texts)
        assertFalse(off.isLive)

        val on = both.entryBadges(true, REC)
        assertEquals(listOf("录屏"), on.texts)
        assertTrue(on.isLive)
    }

    /** null = "不知道"，与 false 一样不画。这是 NAS 侧条目的实际状态。 */
    @Test
    fun unknownAndFalseBothDrawNothing() {
        listOf(entry("a", null, null), entry("b", false, false), entry("c", false, null)).forEach {
            assertEquals(emptyList<String>(), it.badgeLabels(REC))
            assertFalse(it.entryBadges(true, REC).isLive)
        }
    }

    /** 混一份清单：只有命中项带标注，其余必须为空。 */
    @Test
    fun onlyHitsCarryBadgesInAMixedList() {
        val mixed = listOf(
            entry("hit-live", true, false),
            entry("miss", false, false),
            entry("unknown", null, null),
            entry("hit-rec", null, true)
        )
        assertEquals(
            listOf("hit-rec"),
            mixed.filter { it.badgeLabels(REC).isNotEmpty() }.map { it.id }
        )
        assertEquals(
            listOf("hit-live"),
            mixed.filter { it.entryBadges(true, REC).isLive }.map { it.id }
        )
    }
}
