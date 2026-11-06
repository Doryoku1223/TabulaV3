package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r233：重复清单的取舍规则。
 * 重点是「一键清理」那一刀划在哪 —— 划松了会把连拍删光，划紧了才是"重复"。
 */
class DuplicateInventoryTest {

    private fun m(
        key: String,
        size: Long,
        w: Int = 4000,
        h: Int = 3000,
        t: Long = 0L
    ) = DupMember(key = key, sizeBytes = size, width = w, height = h, timeMillis = t)

    private fun g(vararg members: DupMember) =
        DupGroup(id = "g", members = members.toList())

    // ── 保留哪张 ──

    @Test
    fun keepPrefersLargestBytes() {
        val group = g(m("a", 1_000), m("b", 5_000), m("c", 2_000))
        assertEquals("b", DuplicateInventory.keepOf(group)?.key)
    }

    /** 字节相同取更早的那张（原图一般先拍）。 */
    @Test
    fun keepBreaksSizeTieByEarliestTime() {
        val group = g(m("late", 5_000, t = 900L), m("early", 5_000, t = 100L))
        assertEquals("early", DuplicateInventory.keepOf(group)?.key)
    }

    /** 同样输入必须同样答案：确认框算两遍不能给出两套删除集。 */
    @Test
    fun keepIsDeterministic() {
        val group = g(m("k1", 5_000, t = 100L), m("k2", 5_000, t = 100L))
        assertEquals(DuplicateInventory.keepOf(group), DuplicateInventory.keepOf(group))
        assertEquals("k1", DuplicateInventory.keepOf(group)?.key)
    }

    @Test
    fun keepOfEmptyGroupIsNull() {
        assertEquals(null, DuplicateInventory.keepOf(DupGroup("g", emptyList())))
    }

    // ── 单组手动保留 ──

    @Test
    fun manualPlanDeletesEverythingElseOnce() {
        val group = g(m("a", 1_000), m("b", 5_000), m("c", 2_000))
        assertEquals(listOf("a", "c"), DuplicateInventory.deletePlanFor(group).map { it.key })
    }

    // ── 一键清理的边界 ──

    /** 连拍/角度相近：字节不同或分辨率不同 —— 一键清理一个都不许碰。 */
    @Test
    fun oneClickSkipsBurstsAndNearDuplicates() {
        val burst = g(m("b1", 4_200), m("b2", 4_210), m("b3", 1_100))
        val resized = g(m("r1", 5_000, w = 4000), m("r2", 5_000, w = 2000))
        assertTrue(DuplicateInventory.exactDeletePlan(listOf(burst, resized)).isEmpty())
    }

    @Test
    fun oneClickClearsOnlyByteAndResolutionIdenticalExtras() {
        val group = g(m("d1", 5_000), m("d2", 5_000), m("d3", 5_000), m("small", 900))
        val plan = DuplicateInventory.exactDeletePlan(listOf(group))
        // 保留字节最大里最早的一张，其余同字节同分辨率的进删除集；小那份不动。
        assertEquals(2, plan.size)
        assertTrue(plan.none { it.key == "small" })
    }

    /** 两张完全相同：保留一张（并列时按 key 小者），另一张进删除集 —— 不许两组都清空。 */
    @Test
    fun oneClickKeepsOnePerGroup() {
        val plan = DuplicateInventory.exactDeletePlan(listOf(g(m("x", 5_000), m("y", 5_000))))
        assertEquals(listOf("y"), plan.map { it.key })
    }

    @Test
    fun oneClickDedupesAcrossGroups() {
        val same = m("dup", 5_000)
        val plan = DuplicateInventory.exactDeletePlan(listOf(g(same, m("k", 5_000, t = -1L)), g(same)))
        assertEquals(plan.size, plan.map { it.key }.distinct().size)
    }

    // ── 汇总与文案 ──

    @Test
    fun freedBytesSumsPlan() {
        val plan = listOf(m("a", 1_500), m("b", 2_500))
        assertEquals(4_000L, DuplicateInventory.freedBytes(plan))
    }

    @Test
    fun confirmTextStatesScopeAndLimit() {
        val groups = listOf(g(m("a", 5_000), m("b", 5_000)))
        val lines = DuplicateInventory.summaryLines(groups, DuplicateInventory.exactDeletePlan(groups))
        assertEquals("共 1 组 · 要移入回收站 1 项", lines[0])
        assertTrue(lines.joinToString(), lines[1].contains("KB"))
        // 第三行必须把"只清完全相同"写在确认框里 —— 这键按下去删的是用户的照片。
        assertTrue(lines[2].contains("字节数与分辨率"))
    }
}
