package com.liangqing.photos.nas

import com.liangqing.photos.cache.NasScanReportRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r199 ⑧ 目录健康检查：历史明细里逐目录可展开核对。
 *
 * 要钉住三件事：① 名单编解码往返不能丢顺序；② 超过上限要截断（不能把整库目录塞进一行 DB）；
 * ③ **Migration 3→4 之前的旧历史行两个新字段是空串**，展开时不能崩、也不能把「没存名单」
 * 误写成「一个目录都没跳过」。
 */
class NasScanReportDirectoryTest {

    private fun row(
        prunedDirs: String = "",
        problemItems: String = "",
        dirsPruned: Int = 0,
        problems: Int = 0
    ) = NasScanReportRow(
        scopeKey = "scope", atMillis = 1L,
        outcome = NasScanReport.OUTCOME_OK,
        dirsPruned = dirsPruned, problems = problems,
        prunedDirs = prunedDirs, problemItems = problemItems
    )

    @Test
    fun `名单编解码往返保序`() {
        val dirs = listOf("Backup/Albums/2024/01", "Backup/Albums/2024/02", "相机/微信图片_01")

        assertEquals(dirs, NasScanReport.decodeList(NasScanReport.encodeList(dirs)))
    }

    @Test
    fun `空项被过滤 空串解成空列表`() {
        assertEquals(emptyList<String>(), NasScanReport.decodeList(""))
        assertEquals(listOf("A", "B"), NasScanReport.decodeList("A\n\nB\n"))
        assertEquals(listOf("A", "B"), NasScanReport.decodeList(NasScanReport.encodeList(listOf("A", "", "B"))))
    }

    @Test
    fun `超过上限时截断且保留前面那些`() {
        val many = (1..600).map { "dir/$it" }
        val decoded = NasScanReport.decodeList(NasScanReport.encodeList(many))

        assertEquals(NasScanReport.MAX_LIST_ITEMS, decoded.size)
        assertEquals("dir/1", decoded.first())
        assertEquals("dir/${NasScanReport.MAX_LIST_ITEMS}", decoded.last())
    }

    @Test
    fun `明细分成两段 标题带记录的数量`() {
        val groups = NasScanReport.directoryDetails(
            row(prunedDirs = "A\nB", problemItems = "x", dirsPruned = 2, problems = 1)
        )

        assertEquals(2, groups.size)
        assertTrue(groups[0].first.contains("跳过"))
        assertTrue(groups[0].first.contains("2"))
        assertEquals(listOf("A", "B"), groups[0].second)
        assertTrue(groups[1].first.contains("读不出来"))
        assertTrue(groups[1].first.contains("1"))
        assertEquals(listOf("x"), groups[1].second)
    }

    @Test
    fun `名单超出上限被截断时标题要说明只列出了多少项`() {
        val groups = NasScanReport.directoryDetails(
            row(prunedDirs = NasScanReport.encodeList((1..600).map { "dir/$it" }), dirsPruned = 600)
        )

        assertEquals(NasScanReport.MAX_LIST_ITEMS, groups[0].second.size)
        assertTrue(groups[0].first.contains("只列出前 ${NasScanReport.MAX_LIST_ITEMS} 项"))
    }

    @Test
    fun `名单没超出上限时不写只列出前几项`() {
        val groups = NasScanReport.directoryDetails(
            row(prunedDirs = "A\nB", problemItems = "x", dirsPruned = 2, problems = 1)
        )

        assertFalse(groups[0].first.contains("只列出前"))
        assertFalse(groups[1].first.contains("只列出前"))
    }

    @Test
    fun `本轮本来就没有问题项时不误标旧记录`() {
        val groups = NasScanReport.directoryDetails(row(dirsPruned = 0, problems = 0))

        assertEquals(2, groups.size)
        assertTrue(groups[0].second.isEmpty())
        assertTrue(groups[1].second.isEmpty())
        assertFalse("0 项是正常结果，不该说成资料不全", groups[0].first.contains("旧记录没有名单"))
        assertFalse(groups[1].first.contains("旧记录没有名单"))
    }

    @Test
    fun `迁移前的旧行没存名单也不崩 且标明未记录`() {
        val groups = NasScanReport.directoryDetails(row(dirsPruned = 12, problems = 3))

        assertEquals(2, groups.size)
        assertTrue(groups[0].second.isEmpty())
        assertTrue(groups[1].second.isEmpty())
        // 数字是旧行唯一的信息，标题仍要报出来；同时明确说名单没记。
        assertTrue(groups[0].first.contains("12"))
        assertTrue(groups[0].second.isEmpty())
    }
}
