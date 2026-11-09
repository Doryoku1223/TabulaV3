package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r308（用户 2026-11-09 拍板「方案 A 逐行两端对齐」）：
 * Compose 的 `TextAlign.Justify` 只按词间空白拉伸，中文没有空格 ⇒ 不生效，
 * 所以说明小字每行右缘由文案字数决定（实测 995 / 993 / 520px，图标 1027px）。
 *
 * 这里把「拉伸量」抽成纯函数钉死：
 * - 末行**不拉伸**（用户拍板接受「短文案页 / 末行右边仍空一截」为标准排版）；
 * - 单行 = 末行 ⇒ 不拉伸（手机独有那句短提示保持原样）；
 * - 超宽、单字、非法密度一律返回 0，不能出现负字距或除零。
 */
class JustifySpacingTest {

    private fun line(text: String, natural: Float) = JustifySpacing.Line(text, natural)

    @Test
    fun lastLineIsNeverStretched() {
        val plan = JustifySpacing.plan(
            lines = listOf(line("第一行很长很长", 900f), line("末行", 100f)),
            targetWidthPx = 1000f,
            pxPerSp = 3f
        )
        assertTrue("第一行应该被拉伸", plan[0] > 0f)
        assertEquals(0f, plan[1])
    }

    @Test
    fun singleLineIsNeverStretched() {
        // 手机独有页只有一行短句，属于「末行」，必须原样保留。
        val plan = JustifySpacing.plan(
            lines = listOf(line("本轮被熔断，这份清单先不给。", 400f)),
            targetWidthPx = 1000f,
            pxPerSp = 3f
        )
        assertEquals(1, plan.size)
        assertEquals(0f, plan[0])
    }

    /** 拉伸后：natural + 字数 × spacing × pxPerSp 恰好等于目标满宽。 */
    @Test
    fun stretchFillsRemainingWidthExactly() {
        val text = "只存在于NAS上的照片和视频"
        val natural = 900f
        val target = 1000f
        val pxPerSp = 2.748f * 1f
        val spacing = JustifySpacing.plan(
            lines = listOf(line(text, natural), line("末行", 100f)),
            targetWidthPx = target,
            pxPerSp = pxPerSp
        )[0]
        val filled = natural + text.length * spacing * pxPerSp
        assertEquals(target, filled, 0.001f)
    }

    @Test
    fun overWideLineGetsZeroSpacing() {
        val plan = JustifySpacing.plan(
            lines = listOf(line("这行已经比可用宽度还宽了", 1100f), line("末行", 100f)),
            targetWidthPx = 1000f,
            pxPerSp = 3f
        )
        assertEquals(0f, plan[0])
    }

    @Test
    fun singleCharacterLineGetsZeroSpacing() {
        val plan = JustifySpacing.plan(
            lines = listOf(line("一", 10f), line("末行", 100f)),
            targetWidthPx = 1000f,
            pxPerSp = 3f
        )
        assertEquals(0f, plan[0])
    }

    @Test
    fun zeroOrNegativePxPerSpDoesNotCrash() {
        val lines = listOf(line("第一行", 900f), line("末行", 100f))
        assertEquals(0f, JustifySpacing.plan(lines, 1000f, 0f)[0])
        assertEquals(0f, JustifySpacing.plan(lines, 1000f, -1f)[0])
    }

    @Test
    fun emptyLinesReturnEmptyPlan() {
        assertTrue(JustifySpacing.plan(emptyList(), 1000f, 3f).isEmpty())
    }

    @Test
    fun planSizeAlwaysMatchesLineCount() {
        val lines = listOf(
            line("一", 900f), line("二", 880f), line("三", 700f), line("末", 200f)
        )
        val plan = JustifySpacing.plan(lines, 1000f, 3f)
        assertEquals(lines.size, plan.size)
        assertEquals(0f, plan.last())
    }
}
