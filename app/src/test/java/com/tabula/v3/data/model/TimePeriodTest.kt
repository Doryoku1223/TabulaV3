package com.tabula.v3.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

/**
 * r222：月份 Tab 三级下钻的时间段纯逻辑。
 * 重点钉住：整月/日段的当天边界（与 CleanupScopeFilter 的口径一致）、同月重叠合并、序列化 roundtrip。
 * 挂 Robolectric：最后一个用例要构造带 Uri 的 ImageFile。
 */
@RunWith(RobolectricTestRunner::class)
class TimePeriodTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `整月段包含全月每天含边界时刻`() {
        val p = TimePeriod.wholeMonth(2026, 2)
        assertTrue(p.isWholeMonth)
        assertEquals(28, 2026.let { TimePeriod.daysInMonth(2026, 2) })
        assertTrue(p.contains(at(2026, 2, 1, 0)))
        assertTrue(p.contains(at(2026, 2, 28, 23)))
        assertFalse(p.contains(at(2026, 1, 31, 23)))
        assertFalse(p.contains(at(2026, 3, 1, 0)))
    }

    @Test
    fun `闰年2月整月到29天`() {
        val p = TimePeriod.wholeMonth(2024, 2)
        assertEquals(29, TimePeriod.daysInMonth(2024, 2))
        assertTrue(p.contains(at(2024, 2, 29, 12)))
    }

    @Test
    fun `日段边界当天起止毫秒与月历口径一致`() {
        val p = TimePeriod.days(2026, 11, 3, 5)
        assertTrue(p.contains(at(2026, 11, 3, 0)))
        assertTrue(p.contains(at(2026, 11, 5, 23)))
        assertFalse(p.contains(at(2026, 11, 2, 23)))
        assertFalse(p.contains(at(2026, 11, 6, 0)))
    }

    @Test
    fun `normalize_同月重叠与相邻段合并`() {
        val merged = TimePeriod.normalize(
            listOf(
                TimePeriod.days(2026, 11, 20, 22),
                TimePeriod.days(2026, 11, 3, 5),
                TimePeriod.days(2026, 11, 5, 7),   // 与 3-5 重叠 → 3-7
                TimePeriod.wholeMonth(2026, 10),
                TimePeriod.days(2026, 12, 1, 2)
            )
        )
        assertEquals(
            listOf(
                TimePeriod.wholeMonth(2026, 10),
                TimePeriod.days(2026, 11, 3, 7),
                TimePeriod.days(2026, 11, 20, 22),
                TimePeriod.days(2026, 12, 1, 2)
            ),
            merged
        )
    }

    @Test
    fun `normalize_相邻两天合并为一段`() {
        val merged = TimePeriod.normalize(
            listOf(TimePeriod.days(2026, 11, 3, 3), TimePeriod.days(2026, 11, 4, 4))
        )
        assertEquals(listOf(TimePeriod.days(2026, 11, 3, 4)), merged)
    }

    @Test
    fun `serialize_roundtrip与坏数据兜底`() {
        val list = listOf(
            TimePeriod.wholeMonth(2026, 10),
            TimePeriod.days(2026, 11, 3, 7)
        )
        val raw = TimePeriod.serialize(list)
        assertEquals(list, TimePeriod.deserialize(raw))

        // 坏段跳过；2月30日钳回28；乱序重排；空/null = 空
        assertEquals(emptyList<TimePeriod>(), TimePeriod.deserialize(null))
        assertEquals(emptyList<TimePeriod>(), TimePeriod.deserialize(""))
        val fixed = TimePeriod.deserialize("2026|11|3|7;abc;2026|2|30|30;2025|1|1|5")
        assertEquals(
            listOf(TimePeriod.days(2025, 1, 1, 5), TimePeriod.days(2026, 2, 28, 28), TimePeriod.days(2026, 11, 3, 7)),
            fixed
        )
    }

    @Test
    fun `label_整月与日段两种形态`() {
        assertEquals("2026年11月", TimePeriod.wholeMonth(2026, 11).label())
        assertEquals("11/3", TimePeriod.days(2026, 11, 3, 3).label())
        assertEquals("11/3 – 11/5", TimePeriod.days(2026, 11, 3, 5).label())
    }

    @Test
    fun `CleanupScope的periods优先于单区间`() {
        // 11/3-11/5 的 period 与一个故意错开的旧单区间（10月）同时存在：periods 优先，10月不命中
        val scope = CleanupScope(
            time = TimePreset.RANGE,
            rangeStartMillis = at(2026, 10, 1),
            rangeEndMillis = at(2026, 10, 31),
            periods = listOf(TimePeriod.days(2026, 11, 3, 5))
        )
        val img1 = ImageFile(
            id = 1, uri = android.net.Uri.parse("content://test/1"), displayName = "a.jpg",
            dateModified = at(2026, 11, 4), size = 1, width = 1, height = 1,
            bucketDisplayName = "Camera"
        )
        val img2 = img1.copy(id = 2, uri = android.net.Uri.parse("content://test/2"), dateModified = at(2026, 10, 15))
        val out = CleanupScopeFilter.apply(listOf(img1, img2), scope)
        assertEquals(listOf(img1), out)
        assertFalse(scope.isDefault)
    }
}
