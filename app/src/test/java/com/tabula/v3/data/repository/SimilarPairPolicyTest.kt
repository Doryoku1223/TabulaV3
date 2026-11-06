package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r240：连边规则与「两两配对」的红测试。
 *
 * 用户报「太粗暴、容易误删」的根因在算法侧是：指纹距离放宽到 14、指纹缺失也能靠元数据连边、
 * 并查集传递合并把整段连拍串成 30 张一组。这几条必须被单测钉死，不能只靠改常量。
 */
class SimilarPairPolicyTest {

    private fun member(
        key: String,
        size: Long = 1_000L,
        width: Int = 100,
        height: Int = 100,
        time: Long = 1_000L
    ) = DupMember(key, size, width, height, time)

    // ---- 连边：内容优先，元数据只做下限 ----

    @Test
    fun `指纹距离 7 到 14 不再连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(7, 60f, true))
        assertFalse(SimilarPairPolicy.shouldConnect(10, 60f, true))
        assertFalse(SimilarPairPolicy.shouldConnect(14, 60f, true))
    }

    @Test
    fun `指纹缺失时不再靠元数据硬连`() {
        assertFalse(SimilarPairPolicy.shouldConnect(null, 60f, true))
    }

    @Test
    fun `分辨率不同即便指纹一样也不连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(0, 60f, false))
    }

    @Test
    fun `指纹相近且同分辨率才连边`() {
        assertTrue(SimilarPairPolicy.shouldConnect(0, 15f, true))
        assertTrue(SimilarPairPolicy.shouldConnect(6, 60f, true))
        assertFalse(SimilarPairPolicy.shouldConnect(6, 14f, true))
    }

    // ---- 指纹不可用：只认字节数 + 分辨率全等的真副本，不回到「拍得近」----

    @Test
    fun `指纹缺失时硬相等的真副本仍可连边`() {
        assertTrue(SimilarPairPolicy.shouldConnect(null, 60f, true, true))
        assertTrue(SimilarPairPolicy.contentMatches(null, true, true))
    }

    @Test
    fun `指纹缺失但字节不同绝不连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(null, 60f, true, false))
        assertFalse(SimilarPairPolicy.contentMatches(null, true, false))
    }

    @Test
    fun `指纹不相似时即便硬相等也不连边`() {
        assertFalse(SimilarPairPolicy.shouldConnect(9, 60f, true, true))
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
}
