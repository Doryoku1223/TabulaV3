package com.liangqing.photos.deck

import com.tabula.v3.data.repository.NasDuplicatePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r651：「NAS 重复」页的批量处置计划。
 *
 * 两条最容易被写错的口径：①「各留一份」必须按路径序稳定的第一份留；②「整组都不要」
 * 不能还留一份。
 */
class NasDuplicateBatchPlanTest {

    private fun group(size: Long, vararg paths: String) = NasDuplicatePolicy.Group(
        members = paths.map {
            NasDuplicatePolicy.Entry(path = it, displayName = it.substringAfterLast('/'), sizeBytes = size)
        },
        sizeBytes = size
    )

    @Test
    fun `各留一份 按路径序留下第一份 其余全是待隔离`() {
        val g = group(100L, "/p/b.jpg", "/p/a.jpg", "/p/c.jpg")
        val victims = NasDuplicateBatchPlan.redundantOf(listOf(g))
        // 排序后第一份是 /p/a.jpg，它必须留下
        assertEquals(listOf("/p/b.jpg", "/p/c.jpg"), victims)
    }

    @Test
    fun `整组都不要 一份都不留 全部进隔离`() {
        val g = group(100L, "/p/b.jpg", "/p/a.jpg", "/p/c.jpg")
        val all = NasDuplicateBatchPlan.allOf(listOf(g))
        assertEquals(3, all.size)
        assertEquals(listOf("/p/a.jpg", "/p/b.jpg", "/p/c.jpg"), all)
    }

    @Test
    fun `多组混合 各留一份不会跨组误留`() {
        val g1 = group(100L, "/p/a1.jpg", "/p/a2.jpg")
        val g2 = group(200L, "/q/b1.jpg", "/q/b2.jpg", "/q/b3.jpg")
        val victims = NasDuplicateBatchPlan.redundantOf(listOf(g1, g2))
        assertEquals(listOf("/p/a2.jpg", "/q/b2.jpg", "/q/b3.jpg"), victims)
    }

    @Test
    fun `整组字节数 是全部份数之和`() {
        val g1 = group(100L, "/p/a1.jpg", "/p/a2.jpg")
        val g2 = group(200L, "/q/b1.jpg", "/q/b2.jpg")
        assertEquals(600L, NasDuplicateBatchPlan.allBytes(listOf(g1, g2)))
        assertEquals(4, NasDuplicateBatchPlan.memberCount(listOf(g1, g2)))
    }

    @Test
    fun `排序 可释放空间降序`() {
        val small = group(100L, "/a1", "/a2")              // wasted 100
        val big = group(300L, "/b1", "/b2", "/b3")          // wasted 600
        assertEquals(listOf(big, small), NasDuplicateSort.WASTED.apply(listOf(small, big)))
    }

    @Test
    fun `排序 份数最多优先`() {
        val two = group(900L, "/a1", "/a2")
        val three = group(300L, "/b1", "/b2", "/b3")
        assertEquals(listOf(three, two), NasDuplicateSort.MEMBERS.apply(listOf(two, three)))
    }

    @Test
    fun `排序 单份最大优先 同大按可释放决胜负`() {
        // r654 补口：SIZE 分支此前没有测试。主键=单份大小降序，同大时按 wastedBytes 决胜负。
        val video = group(3000L, "/v1", "/v2")                       // 单份最大，最前
        val tieBigWasted = group(500L, "/t1", "/t2", "/t3", "/t4")   // 与 tieSmallWasted 单份同大
        val tieSmallWasted = group(500L, "/s1", "/s2")
        val small = group(100L, "/a1", "/a2")
        assertEquals(
            listOf(video, tieBigWasted, tieSmallWasted, small),
            NasDuplicateSort.SIZE.apply(listOf(small, tieSmallWasted, video, tieBigWasted))
        )
    }
}
