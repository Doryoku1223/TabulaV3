package com.liangqing.photos.nas

import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.sync.AbortReason
import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 历史报告的定性与文案。
 *
 * 钉的是"同一轮扫描不能有两种说法"：结论来自 `plan.abort`、`backlog.block`、`scanProblems` 三处，
 * 界面若各自解释就会出现"引擎判熔断、界面显示两端一致"。
 *
 * task: nas-scan-report-i18n —— 文案已迁进资源，这里改为断言「资源键 + 格式化参数」：
 * 纯 JVM 测试没有 Context，拼不出整句；键与参数相同即等价于原来那句相同。
 * [res] 顺带钉住"这段必须走资源、不能退化成原文"。
 */
class NasScanReportTest {

    private fun NasScanReport.ReportText.res(): NasScanReport.ReportText.Res =
        this as NasScanReport.ReportText.Res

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
        val ok = NasScanReport.headline(row()).res()
        assertEquals(R.string.nsr_headline_ok, ok.resId)
        assertEquals(listOf(232, 2563, 2000), ok.args)

        // 失败句的模板只有一个 %1$s（原因），参数里没有三个总数 —— 等价于原先"不给数字"。
        val failed = NasScanReport.headline(
            row(outcome = NasScanReport.OUTCOME_FAILED, nasTotal = 0, note = "HTTP 401")
        ).res()
        assertEquals(R.string.nsr_headline_failed_note, failed.resId)
        assertEquals(listOf("HTTP 401"), failed.args)
    }

    @Test
    fun `熔断那句要说清匹配率，不能只说熔断`() {
        val breaker = row(outcome = NasScanReport.OUTCOME_BREAKER_SCALE, alignedCount = 0)
        val line = NasScanReport.headline(breaker).res()
        assertEquals(R.string.nsr_headline_breaker_scale, line.resId)
        // 模板里只有一个匹配率占位符，参数就是这个百分比。
        assertEquals(listOf(0), line.args)
    }

    @Test
    fun `匹配率的分母是手机侧，手机为 0 时不炸`() {
        assertEquals(0, NasScanReport.matchPercent(row(phoneTotal = 0, alignedCount = 0)))
        assertEquals(50, NasScanReport.matchPercent(row(phoneTotal = 4, alignedCount = 2)))
    }

    @Test
    fun `隔离区没数过就写未知，不能写 0 也不能写 -1`() {
        val unknown = row().copy(quarantined = -1)

        val quarantine = NasScanReport.details(unknown)
            .first { it.first == R.string.nsr_detail_quarantine }.second.res()
        assertEquals(R.string.nsr_count_unknown, quarantine.resId)
        assertEquals(emptyList<Any>(), quarantine.args)

        // 副句末尾那一段是「 · 隔离 %1$s」，参数嵌套一条计数："未知" 走 unknown 键，不走 N 项模板。
        val quarantinePart = NasScanReport.subline(unknown)[1].res()
        assertEquals(R.string.nsr_subline_quarantine, quarantinePart.resId)
        val countText = quarantinePart.args.single() as NasScanReport.ReportText.Res
        assertEquals(R.string.nsr_count_unknown, countText.resId)
        assertEquals("未知不能退化成 0 项模板", emptyList<Any>(), countText.args)
    }

    @Test
    fun `明细里 0 也要照样列出来，原因只在有内容时出现`() {
        val details = NasScanReport.details(row(note = ""))
        val labels = details.map { it.first }
        assertTrue(
            "缺数据的那行不能省",
            labels.containsAll(
                listOf(
                    R.string.nsr_detail_nas_total,
                    R.string.nsr_detail_phone_total,
                    R.string.nsr_detail_aligned,
                    R.string.nsr_detail_problems,
                )
            )
        )
        assertFalse("没有原因就别占一行", labels.contains(R.string.nsr_detail_note))
        val problems = details.first { it.first == R.string.nsr_detail_problems }.second.res()
        assertEquals(R.string.nsr_count_items, problems.resId)
        assertEquals(listOf(0), problems.args)
        assertTrue(
            NasScanReport.details(row(note = "boom")).map { it.first }
                .contains(R.string.nsr_detail_note)
        )
    }
}
