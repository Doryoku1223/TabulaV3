package com.tabula.v3.data.repository

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r240：连边规则与「两两配对」的红测试。
 * r242：用户要求「内容一样、分辨率不一样」也要认出来 —— 同分辨率硬门槛下线。
 *
 * 保险丝不能一起拆：指纹算不出来（真机 G18 曾 51307 条全 FAILED）时，
 * 仍只认「字节数 + 分辨率全等」的真副本，否则连拍会靠元数据硬连滚回几千组。
 */
class SimilarPairPolicyTest {

    private fun member(
        key: String,
        size: Long = 1_000L,
        width: Int = 100,
        height: Int = 100,
        time: Long = 1_000L
    ) = DupMember(key, size, width, height, time)

    // ---- 连边：画面指纹说了算，元数据只做下限 ----

    @Test
    fun `指纹距离 7 到 14 不再连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(7, 60f, false))
        assertFalse(SimilarPairPolicy.shouldConnect(10, 60f, false))
        assertFalse(SimilarPairPolicy.shouldConnect(14, 60f, false))
    }

    @Test
    fun `指纹缺失时不再靠元数据硬连`() {
        assertFalse(SimilarPairPolicy.shouldConnect(null, 60f, false))
    }

    @Test
    fun `r242 指纹一致时分辨率不同也能连边`() {
        // 压缩 / 转存过的副本：画面一样、尺寸与字节数都变了。
        assertTrue(SimilarPairPolicy.shouldConnect(0, 60f, false))
        assertTrue(SimilarPairPolicy.shouldConnect(3, 60f, false))
        assertTrue(SimilarPairPolicy.contentMatches(0, false))
    }

    @Test
    fun `r242 指纹缺失时跨分辨率绝不连边`() {
        // 保险丝：没有指纹就不许放宽，避免退回元数据硬连。
        assertFalse(SimilarPairPolicy.shouldConnect(null, 60f, false))
        assertFalse(SimilarPairPolicy.contentMatches(null, false))
    }

    @Test
    fun `指纹相近才连边且元数据只设下限`() {
        assertTrue(SimilarPairPolicy.shouldConnect(0, 15f, false))
        assertTrue(SimilarPairPolicy.shouldConnect(6, 60f, false))
        assertFalse(SimilarPairPolicy.shouldConnect(6, 14f, false))
    }

    // ---- 指纹不可用：只认字节数 + 分辨率全等的真副本 ----

    @Test
    fun `指纹缺失时硬相等的真副本仍可连边`() {
        assertTrue(SimilarPairPolicy.shouldConnect(null, 60f, true))
        assertTrue(SimilarPairPolicy.contentMatches(null, true))
    }

    @Test
    fun `指纹缺失但字节不同绝不连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(null, 60f, false))
        assertFalse(SimilarPairPolicy.contentMatches(null, false))
    }

    @Test
    fun `指纹不相似时即便硬相等也不连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(9, 60f, true))
        assertFalse(SimilarPairPolicy.contentMatches(9, true))
    }

    // ---- 配对：以建议保留那张为基准，每张各配一对 ----

    @Test
    fun `空组和单张没有可比对`() {
        assertTrue(SimilarPairPolicy.pairKeys(emptyList()).isEmpty())
        assertTrue(SimilarPairPolicy.pairKeys(listOf(member("a"))).isEmpty())
    }

    @Test
    fun `两张配一对且保留字节大的那张`() {
        val pairs = SimilarPairPolicy.pairKeys(
            listOf(member("small", size = 500L), member("big", size = 900L))
        )
        assertEquals(listOf("big" to "small"), pairs)
    }

    @Test
    fun `三张配两对、都以保留张为基准且不重复`() {
        val pairs = SimilarPairPolicy.pairKeys(
            listOf(
                member("a", size = 500L),
                member("b", size = 900L),
                member("c", size = 700L)
            )
        )
        assertEquals(2, pairs.size)
        assertTrue(pairs.all { it.first == "b" })
        assertEquals(setOf("a", "c"), pairs.map { it.second }.toSet())
    }

    @Test
    fun `字节相同取时间更早的为保留张`() {
        val pairs = SimilarPairPolicy.pairKeys(
            listOf(member("later", time = 2_000L), member("earlier", time = 1_000L))
        )
        assertEquals(listOf("earlier" to "later"), pairs)
    }

    // ---- 标签：task: i18n-tail-3 起返回「资源键 + 参数」，档位划分必须原样保留 ----

    @Test
    fun `间隔标签按档位给资源键`() {
        val base = 10_000_000L
        assertEquals(
            R.string.spp_gap_seconds,
            SimilarPairPolicy.timeGapLabel(base, base + 1_500).resId
        )
        assertEquals(listOf<Any>(1.5), SimilarPairPolicy.timeGapLabel(base, base + 1_500).args)
        assertEquals(
            R.string.spp_gap_within_minute,
            SimilarPairPolicy.timeGapLabel(base, base + 20_000).resId
        )
        assertEquals(
            R.string.spp_gap_minutes,
            SimilarPairPolicy.timeGapLabel(base, base + 5 * 60_000).resId
        )
        assertEquals(
            R.string.spp_gap_hours,
            SimilarPairPolicy.timeGapLabel(base, base + 3 * 3_600_000L).resId
        )
        assertEquals(
            R.string.spp_gap_days,
            SimilarPairPolicy.timeGapLabel(base, base + 2 * 24 * 3_600_000L).resId
        )
    }

    @Test
    fun `字节相同是完全相同的副本 否则只是视觉相似`() {
        assertEquals(R.string.spp_pair_exact, SimilarPairPolicy.pairKindLabel(1_000L, 1_000L).resId)
        assertEquals(R.string.spp_pair_similar, SimilarPairPolicy.pairKindLabel(1_000L, 1_001L).resId)
    }
}
