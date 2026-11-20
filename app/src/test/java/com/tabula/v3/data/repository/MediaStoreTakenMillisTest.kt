package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r662 用户报障：NAS 统一牌堆左上角日期显示成「58297 Sep」。
 *
 * 根因：MediaStore 的 DATE_TAKEN 官方是**毫秒**，`LocalImageRepository.millisOrNull`
 * 却无条件 ×1000 当成秒换算 ⇒ 2026 年的时间戳暴涨成微秒级（≈5.8 万年）。
 * 手机牌堆顶栏走 `dateModified` 没暴露，只有 NAS 统一牌堆 `DeckItem.timeMillis`
 * （优先取 dateTaken）把这个值直接送进了 `yyyy MMM` 格式化。
 *
 * 归一化口径与 `GalleryGrouping.normalizeMillis` 一致（1971 前按秒 ×1000、2101 后按微秒 ÷1000）。
 */
class MediaStoreTakenMillisTest {

    private val pickedAtMillis = 1_777_758_560_000L  // 2026-04-30（用户截图里那张 WeiXin 图）

    @Test
    fun `millisecond values pass through unchanged`() {
        assertEquals(pickedAtMillis, normalizeTakenMillis(pickedAtMillis))
    }

    @Test
    fun `second values are scaled up to millis`() {
        assertEquals(pickedAtMillis, normalizeTakenMillis(pickedAtMillis / 1000))
    }

    @Test
    fun `microsecond values are scaled down to millis`() {
        assertEquals(pickedAtMillis, normalizeTakenMillis(pickedAtMillis * 1000))
    }

    @Test
    fun `missing or non-positive values become null`() {
        assertNull(normalizeTakenMillis(null))
        assertNull(normalizeTakenMillis(0L))
        assertNull(normalizeTakenMillis(-1L))
    }
}
