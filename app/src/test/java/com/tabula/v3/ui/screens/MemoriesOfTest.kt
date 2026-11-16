package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r578：往年今天过滤——month/day 命中今天、年份严格小于当前年；
 * 时间口径与分组/排序一致（dateTaken 优先，缺了退 dateModified）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoriesOfTest {

    /** 2026-11-17 当天。 */
    private val now = java.util.Calendar.getInstance().apply {
        clear(); set(2026, 10, 17, 12, 0, 0)
    }.timeInMillis

    private fun image(id: Long, y: Int, m: Int, d: Int, useDateTaken: Boolean = true) = ImageFile(
        id = id,
        uri = android.net.Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_$id.jpg",
        dateModified = if (useDateTaken) 0L else stamp(y, m, d),
        size = 100L,
        width = 100,
        height = 100,
        bucketDisplayName = "Camera",
        dateTaken = if (useDateTaken) stamp(y, m, d) else null
    )

    private fun stamp(y: Int, m: Int, d: Int): Long = java.util.Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, 9, 0, 0)
    }.timeInMillis

    @Test
    fun `往年今天命中_今年不命中`() {
        val list = listOf(
            image(1, 2025, 11, 17),  // 去年今天 ✓
            image(2, 2020, 11, 17),  // 往年今天 ✓
            image(3, 2026, 11, 17),  // 今年的今天 ✗（还没发生）
            image(4, 2025, 11, 16)   // 日期不匹配 ✗
        )
        val got = memoriesOf(list, now)
        assertEquals(listOf(1L, 2L), got.map { it.id })  // dateTaken 新→旧（2025 > 2020）
    }

    @Test
    fun `dateTaken被repo层二次放大后纠偏`() {
        // r583 破案：repo millisOrNull 对已是毫秒的 DATE_TAKEN 再 ×1000（真机 58846 年实锤）。
        // memoriesOf 过 normalizeMillis 纠偏闸后仍能命中。
        val inflated = java.util.Calendar.getInstance().apply {
            clear(); set(2025, 10, 17, 9, 0, 0)
        }.timeInMillis * 1000  // 2025-11-17 被放大成 5 万年后
        val img = ImageFile(
            id = 9,
            uri = android.net.Uri.parse("content://media/external/images/media/9"),
            displayName = "IMG_9.jpg",
            dateModified = inflated,
            size = 100L,
            width = 100,
            height = 100,
            bucketDisplayName = "Camera",
            dateTaken = inflated
        )
        assertEquals(1, memoriesOf(listOf(img), now).size)
    }

    @Test
    fun `dateTaken缺失退dateModified`() {
        val list = listOf(image(1, 2024, 11, 17, useDateTaken = false))
        assertEquals(1, memoriesOf(list, now).size)
    }

    @Test
    fun `空库返回空`() {
        assertTrue(memoriesOf(emptyList(), now).isEmpty())
    }
}
