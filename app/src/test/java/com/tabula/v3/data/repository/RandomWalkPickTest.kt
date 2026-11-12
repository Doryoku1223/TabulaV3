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
}
