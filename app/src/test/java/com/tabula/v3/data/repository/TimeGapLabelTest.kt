package com.tabula.v3.data.repository

import com.tabula.v3.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r576（查重余量②）：当前对的拍摄间隔标签。
 *
 * 钉四档：≤5s 连拍级别 / ≤10 分钟同场景重拍 / ≤24 小时按小时 / 更长按天。
 * 阈值与 metaScore「连拍级别」25 分档同口径（≤5s），不许漂移。
 *
 * task: i18n-tail-3：标签改成「资源键 + 参数」⇒ 断言资源键与档位参数，
 * 并用读 XML 的方式保住「同场景重拍 / 小时 / 天」这些措辞，原意不丢。
 */
class TimeGapLabelTest {

    private val base = 1_700_000_000_000L

    private fun stringXml(name: String): String {
        val xml = File("src/main/res/values/strings_i18n_tail2.xml").readText()
        val match = Regex("<string name=\"$name\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)
        assertTrue("缺少资源键 $name", match != null)
        return match!!.groupValues[1]
    }

    @Test
    fun `五秒内是连拍级别`() {
        val oneSecond = SimilarPairPolicy.timeGapLabel(base, base + 1_000)
        assertEquals(R.string.spp_gap_seconds, oneSecond.resId)
        assertEquals(listOf<Any>(1.0), oneSecond.args)
        assertEquals(
            listOf<Any>(5.0),
            SimilarPairPolicy.timeGapLabel(base, base + 5_000).args
        )
    }

    @Test
    fun `五秒外进同场景重拍档`() {
        val label = SimilarPairPolicy.timeGapLabel(base, base + 6_000)
        assertEquals(R.string.spp_gap_within_minute, label.resId)
        assertTrue(stringXml("spp_gap_within_minute").contains("同场景重拍"))
    }

    @Test
    fun `十分钟档与检测器时间窗同值`() {
        // TIME_WINDOW_MS = 10 分钟：窗内还能进「同场景重拍」，窗外就该按小时算
        val nineMinutes = SimilarPairPolicy.timeGapLabel(base, base + 9 * 60_000)
        assertEquals(R.string.spp_gap_minutes, nineMinutes.resId)
        assertEquals(listOf<Any>(9L), nineMinutes.args)
        assertTrue(stringXml("spp_gap_minutes").contains("同场景重拍"))

        val outOfWindow = SimilarPairPolicy.timeGapLabel(base, base + 11 * 60_000)
        assertTrue(
            outOfWindow.resId == R.string.spp_gap_hours || outOfWindow.resId == R.string.spp_gap_days
        )
    }

    @Test
    fun `按小时与按天`() {
        val hours = SimilarPairPolicy.timeGapLabel(base, base + 3 * 3_600_000L)
        assertEquals(R.string.spp_gap_hours, hours.resId)
        assertEquals(listOf<Any>(3L), hours.args)

        val days = SimilarPairPolicy.timeGapLabel(base, base + 2 * 3_600_000L * 24)
        assertEquals(R.string.spp_gap_days, days.resId)
        assertEquals(listOf<Any>(2L), days.args)
        assertTrue(stringXml("spp_gap_hours").contains("小时"))
        assertTrue(stringXml("spp_gap_days").contains("天"))
    }

    @Test
    fun `pairKindLabel_字节相等为完全相同副本_不等为视觉相似`() {
        assertEquals(R.string.spp_pair_exact, SimilarPairPolicy.pairKindLabel(1000L, 1000L).resId)
        assertEquals(R.string.spp_pair_similar, SimilarPairPolicy.pairKindLabel(1000L, 2000L).resId)
        assertTrue(stringXml("spp_pair_exact").contains("完全相同"))
        assertTrue(stringXml("spp_pair_similar").contains("视觉相似"))
    }

    @Test
    fun `先后顺序不影响标签`() {
        assertEquals(
            SimilarPairPolicy.timeGapLabel(base, base + 2_000),
            SimilarPairPolicy.timeGapLabel(base + 2_000, base)
        )
    }
}
