package com.tabula.v3.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r763（用户报障「NAS 牌堆里部分横版照片会变成竖版」）。
 *
 * 牌堆同时渲染三层卡（上一张 / 下一张 / 当前），每张 NAS 卡加载完自己的图都会回报实测宽高比，
 * 而牌堆只有一个宽高比 state。以前三个回调平等写入 —— 竖版的下一张后加载完，就把当前的
 * 横版卡顶成了竖版。规则：只有当前卡的回报算数。
 */
class NasCardAspectRatioTest {

    @Test
    fun currentCardOwnsTheCardGeometry() {
        assertTrue(aspectRatioAppliesToCurrentCard("photo-b", "photo-b"))
    }

    @Test
    fun neighbouringCardsCannotOverrideTheCurrentCard() {
        // 下一张（竖版）先/后加载完都不该改当前卡。
        assertFalse(aspectRatioAppliesToCurrentCard("photo-c", "photo-b"))
        // 上一张同理。
        assertFalse(aspectRatioAppliesToCurrentCard("photo-a", "photo-b"))
    }

    @Test
    fun noCurrentCardMeansNoGeometryUpdate() {
        assertFalse(aspectRatioAppliesToCurrentCard("photo-a", null))
    }
}
