package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset

class CollectionViewInfoTest {

    /** 2026-10-31T00:00:00Z，用 UTC 固定结果，避免测试机时区影响。 */
    private val oct31 = 1793404800000L // 2026-10-31T00:00:00Z（命令实测，不手算）
    private val nov1 = 1793491200000L // 2026-11-01T00:00:00Z
    private val zone = ZoneOffset.UTC

    @Test
    fun `顶部信息标注文件日期 不冒充拍摄日期`() {
        assertEquals("文件日期 2026年10月31日", CollectionViewInfo.topInfoText(oct31, zone))
        assertEquals(null, CollectionViewInfo.topInfoText(null, zone))
    }

    @Test
    fun `微秒时间戳按 r186 同源规则纠偏`() {
        assertEquals(oct31, CollectionViewInfo.normalizeMillis(oct31))
        assertEquals(oct31, CollectionViewInfo.normalizeMillis(oct31 * 1000L))
        assertEquals("文件日期 2026年10月31日", CollectionViewInfo.topInfoText(oct31 * 1000L, zone))
    }

    @Test
    fun `月份序列按月去重并保持出现顺序 时间未知跳过`() {
        // 2026-11-01 与 2026-10-31（倒序，与默认 TIME_NEWEST 一致）
        val keys = CollectionViewInfo.monthKeys(listOf(nov1, oct31, null, oct31, nov1), zone)
        assertEquals(2, keys.size)
        assertEquals(listOf("2026年11月", "2026年10月"), keys.map { CollectionViewInfo.monthLabel(it) })
    }

    @Test
    fun `月份标签跨年正确`() {
        assertEquals("2026年1月", CollectionViewInfo.monthLabel(2026 * 12))
        assertEquals("2025年12月", CollectionViewInfo.monthLabel(2025 * 12 + 11))
    }

    @Test
    fun `时间轴比例映射到条目下标并夹紧边界`() {
        assertEquals(0, CollectionViewInfo.scrubTarget(0f, 100))
        assertEquals(99, CollectionViewInfo.scrubTarget(1f, 100))
        assertEquals(50, CollectionViewInfo.scrubTarget(0.5f, 101))
        assertEquals(0, CollectionViewInfo.scrubTarget(-1f, 100))
        assertEquals(99, CollectionViewInfo.scrubTarget(2f, 100))
        assertNull(CollectionViewInfo.scrubTarget(0.5f, 0))
    }
}
