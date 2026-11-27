package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * P3-06（r868）：CSV 导出的纯函数护栏。
 *
 * 钉住六件事：排序、表头（含 BOM）、日期格式、空账本、列数（钉住「不转义」这个前提）、畸形键不抛。
 *
 * task: i18n-18 —— 表头迁进资源后 `render` 需要 `Resources`，所以本类改跑 Robolectric 并固定 zh：
 * 断言的**中文字面量一个都没改**，它仍是「中文逐字不变」的最后一道防线。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh")
class CleanupLedgerCsvTest {

    private val res get() = RuntimeEnvironment.getApplication().resources

    private fun day(key: Int, count: Long = 3, bytes: Long = 5_000_000) =
        CleanupLedger.Day(dayKey = key, count = count, bytes = bytes)

    @Test
    fun `rows are sorted by day key ascending`() {
        val csv = CleanupLedgerCsv.render(listOf(day(20261120), day(20261105), day(20261126)), res)
        val dates = csv.removePrefix(CleanupLedgerCsv.BOM).split("\r\n").drop(1).map { it.substringBefore(',') }
        assertEquals(listOf("2026-11-05", "2026-11-20", "2026-11-26"), dates)
    }

    @Test
    fun `header carries the BOM and four column names`() {
        val csv = CleanupLedgerCsv.render(emptyList(), res)
        assertTrue("必须带 UTF-8 BOM，否则 Excel 把中文表头读成乱码", csv.startsWith(CleanupLedgerCsv.BOM))
        assertEquals("日期,张数,字节,可读大小", csv.removePrefix(CleanupLedgerCsv.BOM))
    }

    @Test
    fun `day key is rendered as iso-ish date`() {
        val csv = CleanupLedgerCsv.render(listOf(day(20261126)), res)
        assertTrue("20261126 要渲染成 2026-11-26", csv.contains("2026-11-26"))
    }

    @Test
    fun `empty ledger yields header only and does not throw`() {
        val csv = CleanupLedgerCsv.render(emptyList(), res)
        assertEquals("空账本只能有表头一行", 1, csv.split("\r\n").size)
    }

    @Test
    fun `every row has exactly four fields`() {
        val csv = CleanupLedgerCsv.render(
            listOf(day(20261126, 12, 5_242_880), day(20260101, 0, 0)),
            res
        )
        csv.split("\r\n").forEachIndexed { index, line ->
            assertEquals(
                "第 ${index + 1} 行不是 4 段 —— 说明有字段含逗号而没转义（当前前提是四列全为数字/固定格式）",
                4,
                line.removePrefix(CleanupLedgerCsv.BOM).split(',').size
            )
        }
    }

    @Test
    fun `malformed day key does not throw`() {
        // parse 已丢弃 <19000101 的坏行，这里仍验证纯函数不会因畸形值崩掉。
        // 19000101 是合法日期（1900-01-01），20261399 的月/日非法 ⇒ 应原样输出数字，而不是编一个假日期。
        val csv = CleanupLedgerCsv.render(listOf(day(19000101), day(20261399)), res)
        assertEquals("两行输入 + 表头 = 3 行，且不得抛异常", 3, csv.split("\r\n").size)
        assertTrue("非法月/日应原样输出数字", csv.contains("20261399"))
        assertTrue("合法边界日期正常格式化", csv.contains("1900-01-01"))
    }
}
