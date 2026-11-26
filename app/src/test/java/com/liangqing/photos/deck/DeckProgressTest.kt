package com.liangqing.photos.deck

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r880：钉住「还剩 N 张」与「第 N 张」的口径。
 *
 * 由来：真机实测发现同屏两处差 1（卡片「共 15 张」vs 底部「14 张待整理」），
 * 根因是同一份 `currentBatch` 算了两遍、一处含当前张一处不含。
 */
class DeckProgressTest {

    @Test
    fun `remaining includes the card in hand`() {
        // 首张：15 张全部待处理 —— 必须与卡片角标「共 15 张」一致
        assertEquals(15, DeckProgress.remaining(total = 15, index = 0))
        // 中间
        assertEquals(10, DeckProgress.remaining(total = 15, index = 5))
        // 末张：还剩手里这一张
        assertEquals(1, DeckProgress.remaining(total = 15, index = 14))
    }

    @Test
    fun `remaining never goes negative or exceeds total`() {
        // 完成页/空批会传越界索引
        assertEquals(0, DeckProgress.remaining(total = 15, index = 15))
        assertEquals(0, DeckProgress.remaining(total = 15, index = 99))
        assertEquals(0, DeckProgress.remaining(total = 0, index = 0))
        assertEquals(0, DeckProgress.remaining(total = 0, index = -3))
        assertEquals(15, DeckProgress.remaining(total = 15, index = -5))
    }

    @Test
    fun `position is one based and clamped`() {
        assertEquals(1, DeckProgress.position(total = 15, index = 0))
        assertEquals(15, DeckProgress.position(total = 15, index = 14))
        assertEquals(15, DeckProgress.position(total = 15, index = 99))
        assertEquals(0, DeckProgress.position(total = 0, index = 0))
    }

    @Test
    fun `card badge and bottom counter agree at every index`() {
        // 这条就是防回归的核心：两个数字必须同时等于"还要处理几张"。
        val total = 15
        for (i in 0 until total) {
            val position = DeckProgress.position(total, i)
            val remaining = DeckProgress.remaining(total, i)
            // 走到第 N 张时，加上手里这张，剩下的正好是 remaining 张
            assertEquals(
                "第 $i 张时，第 $position 张 + 剩余 $remaining 张 应等于总数",
                total,
                position - 1 + remaining
            )
        }
    }
}
