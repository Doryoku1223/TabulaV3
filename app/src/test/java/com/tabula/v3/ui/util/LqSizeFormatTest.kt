package com.tabula.v3.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r743：全 App 唯一的文件大小格式化。口径 = **1000 进制 + 最多两位小数（去尾零）**。
 *
 * 这两条都是用户拍板的：选图时要看得出 5.62 KB 与 5.24 MB 的差别，
 * 所以不能再把 KB 取整（收口前 5620 B 会被压成 `5 KB`）。
 */
class LqSizeFormatTest {

    @Test
    fun `bytes below one thousand stay raw`() {
        assertEquals("0 B", LqSizeFormat.of(0L))
        assertEquals("1 B", LqSizeFormat.of(1L))
        assertEquals("512 B", LqSizeFormat.of(512L))
        assertEquals("999 B", LqSizeFormat.of(999L))
    }

    @Test
    fun `kb keeps two decimals so small screenshots are distinguishable`() {
        // 收口前这里显示 "5 KB"（1000 进制取整），查看器显示 "5.49 KB"（1024 进制）。
        assertEquals("1 KB", LqSizeFormat.of(1_000L))
        assertEquals("5.62 KB", LqSizeFormat.of(5_620L))
        assertEquals("20.48 KB", LqSizeFormat.of(20_480L))
        assertEquals("999.99 KB", LqSizeFormat.of(999_994L))
    }

    @Test
    fun `rounding up does not produce a thousand of the smaller unit`() {
        // 999_999 B = 999.999 KB，两位小数会四舍五入成 "1000.00" —— 必须进位成 MB。
        assertEquals("1 MB", LqSizeFormat.of(999_999L))
        assertEquals("1 MB", LqSizeFormat.of(1_000_000L))
    }

    @Test
    fun `mb and gb trim trailing zeros`() {
        assertEquals("5 MB", LqSizeFormat.of(5_000_000L))
        assertEquals("5.24 MB", LqSizeFormat.of(5_242_880L))
        assertEquals("3.6 MB", LqSizeFormat.of(3_600_000L))
        assertEquals("1.61 GB", LqSizeFormat.of(1_610_612_736L))
        assertEquals("1.2 GB", LqSizeFormat.of(1_200_000_000L))
    }

    @Test
    fun `negative is treated as zero and null stays null`() {
        assertEquals("0 B", LqSizeFormat.of(-5L))
        assertNull(LqSizeFormat.ofOrNull(null))
        assertNull(LqSizeFormat.ofOrNull(-1L))
        assertEquals("5.62 KB", LqSizeFormat.ofOrNull(5_620L))
    }
}
