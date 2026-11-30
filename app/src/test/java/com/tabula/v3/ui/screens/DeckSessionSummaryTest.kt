package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r943 护栏：回收站「还原」后，「本次整理」小结要把那几张减回来 —— 但**只减本会话删过的**。
 *
 * 真机（r939）用户报障：牌堆删一张 → 回收站还原 → 计数回 N 了，可完成页仍写
 * 「1 张删除 / 已移入回收站 171.35 KB」，而那几张已经回到牌堆、回收站里没有它们。
 *
 * 两条边界比正例更容易错，所以逐条钉：
 * ① 上一次会话删的、这次才还原的，`markedCount` 从来没加过它，减了就是假账；
 * ② 同一次还原的事件重放（`DeckRestorePush.seq` 递增、内容相同）不许减第二次。
 */
class DeckSessionSummaryTest {

    private fun source(rel: String): String {
        val f = listOf(File("src/main/java/$rel"), File("app/src/main/java/$rel"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到源码 $rel")
        return f.readText()
    }

    @Test
    fun `本会话删过又被还原的那张从小结里减掉`() {
        val after = DeckSessionSummary.afterRestore(
            count = 1,
            bytes = 175_462L,
            deletedKeys = setOf("a"),
            restored = mapOf("a" to 175_462L)
        )

        assertEquals(0, after.count)
        assertEquals(0L, after.bytes)
        assertEquals(emptySet<String>(), after.deletedKeys)
    }

    @Test
    fun `上一次会话删的不减`() {
        // 本次会话只删了 a；b 是上一轮删的，这次才从回收站捞回来 —— 不能减。
        val after = DeckSessionSummary.afterRestore(
            count = 1,
            bytes = 300L,
            deletedKeys = setOf("a"),
            restored = mapOf("b" to 999L)
        )

        assertEquals(1, after.count)
        assertEquals(300L, after.bytes)
        assertEquals(setOf("a"), after.deletedKeys)
    }

    @Test
    fun `同一次还原重放不会减第二次`() {
        val first = DeckSessionSummary.afterRestore(
            count = 1,
            bytes = 300L,
            deletedKeys = setOf("a"),
            restored = mapOf("a" to 300L)
        )
        val replay = DeckSessionSummary.afterRestore(
            count = first.count,
            bytes = first.bytes,
            deletedKeys = first.deletedKeys,
            restored = mapOf("a" to 300L)
        )

        assertEquals(0, replay.count)
        assertEquals(0L, replay.bytes)
    }

    @Test
    fun `只有交集里的那张被减，字节按各自的 size`() {
        val after = DeckSessionSummary.afterRestore(
            count = 3,
            bytes = 100L + 200L + 400L,
            deletedKeys = setOf("a", "b"),
            restored = mapOf("b" to 200L, "old" to 1_000L)
        )

        assertEquals(2, after.count)
        assertEquals(500L, after.bytes)
        assertEquals(setOf("a"), after.deletedKeys)
    }

    @Test
    fun `计数与字节都夹在 0 以上`() {
        val after = DeckSessionSummary.afterRestore(
            count = 1,
            bytes = 100L,
            deletedKeys = setOf("a", "b"),
            restored = mapOf("a" to 100L, "b" to 100L)
        )

        assertEquals(0, after.count)
        assertEquals(0L, after.bytes)
    }

    @Test
    fun `没有命中时原样返回`() {
        val after = DeckSessionSummary.afterRestore(2, 500L, setOf("a"), emptyMap())

        assertEquals(2, after.count)
        assertEquals(500L, after.bytes)
        assertEquals(setOf("a"), after.deletedKeys)
    }

    @Test
    fun `DeckScreen 记账与还原两侧都接了 key 集合`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")

        // 记账（删一张）时登记 key，否则还原侧永远求不到交集。
        assertTrue("删一张时要登记 key", deck.contains("local.recycledKeys = local.recycledKeys + image.key"))
        // 牌堆内「撤销」要把 key 撤掉，否则同一次删除被减两次。
        assertTrue("撤销时要撤掉 key", deck.contains("local.recycledKeys = local.recycledKeys - image.key"))
        // 还原侧走纯函数，不许在 Composable 里手写减法。
        assertTrue("还原侧用纯函数", deck.contains("DeckSessionSummary.afterRestore("))
        assertTrue("减完要回写计数", deck.contains("local.markedCount = restoredSummary.count"))
        assertTrue("减完要回写字节", deck.contains("local.markedBytes = restoredSummary.bytes"))

        // 开新批的每一处清零点都必须连 key 集合一起清 —— 否则上一批的 key 留在集合里，
        // 下一批还原一张老的会把这一批的账减掉（跨批误减）。
        val resets = deck.lines().filter { it.contains("local.markedCount = 0") }
        assertTrue("至少要有一处批次清零（当前 ${resets.size} 处）", resets.isNotEmpty())
        val offenders = resets.filterNot { it.contains("local.recycledKeys = emptySet()") }
        assertTrue("这些行清了 markedCount 却没清 recycledKeys（跨批会误减）：$offenders", offenders.isEmpty())
    }

    @Test
    fun `状态字段在 DeckLocalState 里`() {
        val state = source("com/tabula/v3/ui/screens/DeckLocalState.kt")
        assertTrue("要有一个本会话已删 key 集合",
            state.contains("var recycledKeys by mutableStateOf(setOf<String>())"))
    }
}
