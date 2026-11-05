package com.liangqing.photos.nas

import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.sync.AbortReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 历史报告的定性与文案。
 *
 * 钉的是"同一轮扫描不能有两种说法"：结论来自 `plan.abort`、`backlog.block`、`scanProblems` 三处，
 * 界面若各自解释就会出现"引擎判熔断、界面显示两端一致"。
 */
class NasScanReportTest {

    private fun row(
        outcome: String = NasScanReport.OUTCOME_OK,
        nasTotal: Int = 232,
        phoneTotal: Int = 2563,
        alignedCount: Int = 2000,
        problems: Int = 0,
        note: String = ""
    ) = NasScanReportRow(
        id = 1, scopeKey = "http://nas|share|Backup", atMillis = 1_793_860_000_000L,
        outcome = outcome, nasTotal = nasTotal, phoneTotal = phoneTotal, alignedCount = alignedCount,
        problems = problems, note = note
    )

    @Test
    fun `熔断优先于扫描不完整`() {
        assertEquals(
            NasScanReport.OUTCOME_BREAKER_SCALE,
            NasScanReport.outcomeOf(AbortReason.SCALE_CIRCUIT_BREAKER, null, problems = 7)
        )
        assertEquals(
            NasScanReport.OUTCOME_BREAKER_PHONE,
            NasScanReport.outcomeOf(AbortReason.PHONE_SCALE_CIRCUIT_BREAKER, null, problems = 0)
        )
    }

    @Test
    fun `引擎没叫熔断但积压侧熔断了，也要记成熔断`() {
        // 模拟器实测：mock 那一轮 plan.abort=null、backlog.block=MATCH_RATE_TOO_LOW、
        // 匹配率 0%。只看 abort 会把"两侧从未对齐的一轮"记成"正常"。
        assertEquals(
            NasScanReport.OUTCOME_BREAKER_SCALE,
            NasScanReport.outcomeOf(null, com.liangqing.photos.sync.BacklogBlock.MATCH_RATE_TOO_LOW, 0)
        )
        assertEquals(
            NasScanReport.OUTCOME_BREAKER_PHONE,
            NasScanReport.outcomeOf(null, com.liangqing.photos.sync.BacklogBlock.PHONE_SIDE_EMPTY, 0)
        )
        assertEquals(
            NasScanReport.OUTCOME_SCAN_INCOMPLETE,
            NasScanReport.outcomeOf(null, com.liangqing.photos.sync.BacklogBlock.SCAN_INCOMPLETE, 0)
        )
    }

    @Test
    fun `没有熔断时，读不出来的项也算不完整`() {
        assertEquals(NasScanReport.OUTCOME_SCAN_INCOMPLETE, NasScanReport.outcomeOf(null, null, problems = 1))
        assertEquals(NasScanReport.OUTCOME_SCAN_INCOMPLETE, NasScanReport.outcomeOf(AbortReason.INCOMPLETE_SCAN, null, 0))
        assertEquals(NasScanReport.OUTCOME_OK, NasScanReport.outcomeOf(null, null, problems = 0))
    }

    @Test
    fun `正常轮给总数，失败轮不给数字`() {
        assertEquals("NAS 232 项 · 手机 2563 项 · 对齐 2000 项", NasScanReport.headline(row()))
        assertEquals(
            "扫描失败：HTTP 401",
            NasScanReport.headline(row(outcome = NasScanReport.OUTCOME_FAILED, nasTotal = 0, note = "HTTP 401"))
        )
    }

    @Test
    fun `熔断那句要说清匹配率，不能只说熔断`() {
        val breaker = row(outcome = NasScanReport.OUTCOME_BREAKER_SCALE, alignedCount = 0)
        assertEquals("两侧从未对齐（匹配率 0%），这份结论不给动作", NasScanReport.headline(breaker))
    }

    @Test
    fun `匹配率的分母是手机侧，手机为 0 时不炸`() {
        assertEquals(0, NasScanReport.matchPercent(row(phoneTotal = 0, alignedCount = 0)))
        assertEquals(50, NasScanReport.matchPercent(row(phoneTotal = 4, alignedCount = 2)))
    }

    @Test
    fun `隔离区没数过就写未知，不能写 0 也不能写 -1`() {
        val unknown = row().copy(quarantined = -1)
        assertEquals("未知", NasScanReport.details(unknown).first { it.first == "隔离区" }.second)
        assertTrue(NasScanReport.subline(unknown).contains("隔离 未知"))
        assertFalse(NasScanReport.subline(unknown).contains("-1"))
    }

    @Test
    fun `明细里 0 也要照样列出来，原因只在有内容时出现`() {
        val details = NasScanReport.details(row(note = ""))
        val labels = details.map { it.first }
        assertTrue("缺数据的那行不能省", labels.containsAll(listOf("NAS 上", "手机上", "两侧对齐", "读不出来")))
        assertFalse("没有原因就别占一行", labels.contains("原因"))
        assertEquals("0 项", details.first { it.first == "读不出来" }.second)
        assertTrue(NasScanReport.details(row(note = "boom")).map { it.first }.contains("原因"))
    }
}
