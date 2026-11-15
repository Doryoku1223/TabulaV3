package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r452 护栏：修「左滑过的照片又出现在下一组」。
 *
 * 真机根因：批次生成时整批打冷却戳 → 池子抽干 → 旧实现每批都取同一批最旧 15 张
 * 且不给补回的重新打戳 ⇒ 恒定重复、不会自愈。RecommendationEngine 此前 0 单测覆盖。
 */
class RandomWalkPickTest {

    private fun keys(n: Int) = (1..n).map { "uri_$it" }

    @Test
    fun `plenty of available images picks only fresh ones`() {
        val all = keys(30)
        val cooldown = all.take(5).toSet()
        val outcome = RandomWalkPick.pick(all, cooldown, emptyMap(), 15)

        assertFalse(outcome.resetCooldown)
        assertEquals(15, outcome.batchKeys.size)
        assertTrue(outcome.batchKeys.none { it in cooldown })
        assertEquals(outcome.batchKeys, outcome.recordKeys)
    }

    @Test
    fun `exhausted pool resets cooldown and draws a fresh round`() {
        val all = keys(30)
        val pickedAt = all.mapIndexed { i, k -> k to i.toLong() }.toMap()
        val outcome = RandomWalkPick.pick(all, all.toSet(), pickedAt, 15)

        assertTrue("可用为空时必须标记重开一轮，否则调用方会继续端出同一批老照片",
            outcome.resetCooldown)
        assertEquals(15, outcome.batchKeys.size)
        assertEquals(outcome.batchKeys, outcome.recordKeys)
    }

    @Test
    fun `topped up cooldown images are recorded so next batch rotates`() {
        val all = keys(20)
        val cooldown = all.take(12).toSet()
        val pickedAt = cooldown.mapIndexed { i, k -> k to i.toLong() }.toMap()
        val outcome = RandomWalkPick.pick(all, cooldown, pickedAt, 15)

        assertFalse(outcome.resetCooldown)
        assertEquals(15, outcome.batchKeys.size)
        val toppedUp = outcome.batchKeys.filter { it in cooldown }
        assertEquals(7, toppedUp.size)
        assertTrue(
            "从冷却池补回的照片必须重新打戳；旧实现只记新抽的，" +
                "补回的时间戳不变 ⇒ 每批恒定同一组最旧 15 张",
            outcome.recordKeys.containsAll(toppedUp)
        )
    }

    @Test
    fun `two consecutive draws after reset never return the same batch`() {
        val all = keys(40)
        val pickedAt = all.mapIndexed { i, k -> k to i.toLong() }.toMap()
        val first = RandomWalkPick.pick(all, all.toSet(), pickedAt, 15)
        assertTrue(first.resetCooldown)

        // 模拟调用方：清空冷却池后，只把刚抽的这一批重新记为冷却中。
        val second = RandomWalkPick.pick(
            allKeys = all,
            cooldownKeys = first.recordKeys.toSet(),
            pickedAt = first.recordKeys.mapIndexed { i, k -> k to (1000L + i) }.toMap(),
            batchSize = 15
        )

        assertFalse(second.resetCooldown)
        assertEquals(15, second.batchKeys.size)
        assertTrue(
            "抽干重开后，下一组不应还是上一组那批照片",
            second.batchKeys.intersect(first.batchKeys.toSet()).isEmpty()
        )
    }

    // ── r504（A3 用户拍板 B「时间聚拢」）：批次内翻卡顺序 = 拍摄时间新→旧 ──

    private data class Card(val id: String, val taken: Long?)

    @Test
    fun `batch order is sorted newest first by taken time`() {
        val cards = listOf(
            Card("a", 100L), Card("b", 500L), Card("c", 300L), Card("d", 400L)
        )
        val sorted = RandomWalkPick.sortByNewestFirst(cards) { it.taken }
        assertEquals(listOf("b", "d", "c", "a"), sorted.map { it.id })
    }

    @Test
    fun `unknown taken time goes to the tail in original order`() {
        val cards = listOf(
            Card("a", null), Card("b", 500L), Card("c", null), Card("d", 100L)
        )
        val sorted = RandomWalkPick.sortByNewestFirst(cards) { it.taken }
        assertEquals(listOf("b", "d", "a", "c"), sorted.map { it.id })
    }

    @Test
    fun `sorting does not change membership and is stable for equal times`() {
        val cards = listOf(
            Card("a", 100L), Card("b", 100L), Card("c", 200L)
        )
        val sorted = RandomWalkPick.sortByNewestFirst(cards) { it.taken }
        assertEquals(setOf("a", "b", "c"), sorted.map { it.id }.toSet())
        assertEquals(listOf("c", "a", "b"), sorted.map { it.id })
    }

    @Test
    fun `sort key equals the card display clock so screenshots and micros stay inline`() {
        // r504b（用户真机反馈「新一批日期不是一路往回走」）：排序键必须与卡片显示
        // （CardMetadata.captureMillis = plausible(dateTaken ?: dateModified)）同一口径。
        // 微秒 DATE_TAKEN 不纠偏会整批冒顶、NULL DATE_TAKEN 不退落盘时间会整批沉尾。
        // 这里复现 captureMillis 的组合语义（plausible(taken ?: modified)）驱动排序；
        // captureMillis 本身的两条分支已由 ui/util/CardMetadata{Time}Test 钉住。
        data class Rec(val id: Long, val taken: Long?, val modified: Long)
        val micro = Rec(1, 1_780_000_000_000_000L, 0L) // 微秒，纠偏后显示 2026-06
        val cam1 = Rec(2, 1_770_000_000_000L, 0L)      // 2026-02
        val shot = Rec(3, null, 1_765_000_000_000L)    // 截图 NULL → 显示落盘 2025-12
        val cam2 = Rec(4, 1_760_000_000_000L, 0L)      // 2025-10

        val sorted = RandomWalkPick.sortByNewestFirst(listOf(cam2, shot, micro, cam1)) {
            com.tabula.v3.ui.util.CardMetadata.plausibleMillis(it.taken ?: it.modified)
        }
        assertEquals(listOf(1L, 2L, 3L, 4L), sorted.map { it.id })
    }
}
