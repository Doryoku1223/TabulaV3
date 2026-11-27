package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r839 护栏（P2-04）：整理完成页显示「已移入回收站 XX MB」。
 *
 * 口径：只说**事实**（已移入回收站多少），不说「已释放」—— 真正释放要等用户清空回收站，
 * 文案不许代替用户宣告 App 没做的事（这条是项目里的老规矩，r799 踩过）。
 */
class CompletionFreedBytesTest {

    private fun source(path: String) = File("src/main/java/$path").readText()

    @Test
    fun `completion screen shows freed size only when positive`() {
        val s = source("com/tabula/v3/ui/components/BatchCompletionScreen.kt")
        assertTrue("要有 markedBytes 参数", s.contains("markedBytes: Long = 0L"))
        assertTrue("为 0 不显示", s.contains("if (markedBytes > 0L)"))
        // r901：文案已迁进资源（batch_done_recycled_bytes），断言改为钉资源键 ——
        // 语义不变（显示文案必须是「已移入回收站 N」这条事实陈述，不能写成「已释放」）。
        assertTrue("文案只陈述事实", s.contains("R.string.batch_done_recycled_bytes"))
        // 只查**显示文案**里没有「已释放」（注释里写了这个词是允许的，那是在解释口径）。
        assertTrue(
            "显示文案不许写「已释放」",
            !s.contains("text = \"已释放") && !s.contains("已释放 \$")
        )
        assertTrue("用统一尺寸格式化", s.contains("LqSizeFormat.of(markedBytes)"))
    }

    @Test
    fun `deck accumulates and resets bytes with the counter`() {
        val state = source("com/tabula/v3/ui/screens/DeckLocalState.kt")
        assertTrue("状态字段要在", state.contains("var markedBytes by mutableLongStateOf(0L)"))

        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue("移出时要累加字节", deck.contains("local.markedBytes += image.size"))
        // task: guardrail —— DeckScreen 里有 12 个「开新批」分支逐字重复
        // `local.markedCount = 0; local.markedBytes = 0L`。原来只断言这行字符串**出现过一次**，
        // 丢掉任意 11 个仍是绿的（永远不红的护栏）。改成对**所有**清零点做不变量检查：
        // 每一处清了 markedCount 的地方都必须同时清 markedBytes，否则完成页会显示上一批的字节。
        val resets = deck.lines().filter { it.contains("local.markedCount = 0") }
        assertTrue("至少要有一处批次清零（当前 ${resets.size} 处）", resets.isNotEmpty())
        val offenders = resets.filterNot { it.contains("local.markedBytes = 0L") }
        assertTrue(
            "这些行清了 markedCount 却没清 markedBytes（完成页会显示上一批的字节）：$offenders",
            offenders.isEmpty()
        )
        assertTrue("要传给完成页", deck.contains("markedBytes = local.markedBytes"))
    }

    @Test
    fun `size format is human readable`() {
        // 与 LqSizeFormat 的口径对齐：1 KB 起小数点后一位，B 取整。
        assertEquals("0 B", com.tabula.v3.ui.util.LqSizeFormat.of(0L))
        assertTrue(com.tabula.v3.ui.util.LqSizeFormat.of(358L * 1024 * 1024).contains("MB"))
    }
}
