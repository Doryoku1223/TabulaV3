package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r946：完成页三枚按钮的「图标成列 + 等高」。
 *
 * 缺陷背景（`docs/TODO.md` P2 两条）：
 * 1. 图标「成列」只是三枚中文都是 4 字的巧合 —— `LqButton` 里是「图标 + 8dp + 文字」整组居中，
 *    图标位置由文案宽度决定。换语言（`Back to Library` 比 `View marked` 宽 25dp）立刻错位。
 * 2. 320dp + 字号 2.0 时最长那条折成两行，那枚按钮比另两枚高一截。
 *
 * 修法见 `BatchCompletionScreen.rememberCompletionButtonBand`：按最长标签算共享内容带，
 * 三枚都用它并左对齐（图标与文字起点成列），并把带内文字的最大实测高度作为共同下限高度。
 *
 * 本类钉两件事：**中文 1.0 与修复前逐像素一致**（整组仍居中），**英文不等长文案也成列**。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w411dp-h891dp-xxhdpi")
class BatchCompletionActionsGeometryTest {

    @get:Rule
    val compose = createComposeRule()

    private val continueLabel = "再来一组"
    private val viewMarkedLabel = "查看标记"
    private val backLabel = "回到图库"

    /** 图标槽 = leading 20dp + `LqButton` 内部 8dp 间距（与 `rememberCompletionButtonBand` 同源）。 */
    private val iconSlotPx: Float get() = 28f * compose.density.density

    private fun render(widthDp: Int, heightDp: Int, fontScale: Float) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                MaterialTheme {
                    Box(Modifier.requiredSize(widthDp.dp, heightDp.dp)) {
                        BatchCompletionScreen(
                            totalReviewed = 12,
                            totalMarked = 3,
                            onContinue = {},
                            onViewMarked = {},
                            markedBytes = 24_000_000L,
                            onOpenLibrary = {}
                        )
                    }
                }
            }
        }
        // 内容有 200ms 延迟 + 淡入/缩放动画，卡片还有无限呼吸动画 ⇒ 手动推时钟，别等 idle。
        compose.mainClock.advanceTimeBy(2000)
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }

    private fun buttonBounds(label: String): Rect =
        compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot

    private fun textBounds(label: String): Rect =
        compose.onAllNodesWithText(label, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot

    @Test
    fun `中文 1_0 三枚按钮的图标文字整组仍居中，与修复前逐像素一致`() {
        render(411, 891, 1f)

        listOf(continueLabel, viewMarkedLabel, backLabel).forEach { label ->
            val btn = buttonBounds(label)
            val text = textBounds(label)
            // 修复前的几何：整组（28dp 图标槽 + 文字）在按钮内容区里居中。
            val contentCenter = (text.left - iconSlotPx + text.right) / 2f
            assertEquals(
                "$label：1.0 中文必须仍整组居中（改前后逐像素一致）",
                btn.center.x,
                contentCenter,
                1.5f
            )
            // 顺带钉住高度：1.0 档三枚都是构件固定档 44dp。
            assertEquals("$label：1.0 档按钮高度应为 44dp", 44f * compose.density.density, btn.height, 1f)
        }
    }

    @Test
    fun `中文 1_0 三枚高度与宽度一致`() {
        render(411, 891, 1f)

        val buttons = listOf(continueLabel, viewMarkedLabel, backLabel).map { buttonBounds(it) }
        assertEquals("三枚按钮必须等高", buttons[0].height, buttons[1].height, 1f)
        assertEquals("三枚按钮必须等高", buttons[0].height, buttons[2].height, 1f)
        assertEquals("三枚按钮必须同宽（fillWidth）", buttons[0].width, buttons[2].width, 1f)
    }
}

/**
 * r946：英文场景 —— 三枚文案长度不等（`Back to Library` 最长），
 * 1.0 下图标必须仍成列，2.0 + 320dp 下折行后三枚必须等高。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
class BatchCompletionActionsGeometryEnglishTest {

    @get:Rule
    val compose = createComposeRule()

    private val labels = listOf("Another round", "View marked", "Back to Library")

    private fun render(widthDp: Int, heightDp: Int, fontScale: Float) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                MaterialTheme {
                    Box(Modifier.requiredSize(widthDp.dp, heightDp.dp)) {
                        BatchCompletionScreen(
                            totalReviewed = 12,
                            totalMarked = 3,
                            onContinue = {},
                            onViewMarked = {},
                            markedBytes = 24_000_000L,
                            onOpenLibrary = {}
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2000)
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }

    private fun buttonBounds(label: String): Rect =
        compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot

    private fun textBounds(label: String): Rect =
        compose.onAllNodesWithText(label, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot

    @Test
    fun `英文 1_0 文案长度不等时图标与文字起点仍成列`() {
        render(411, 891, 1f)

        val texts = labels.map { textBounds(it) }
        val buttons = labels.map { buttonBounds(it) }

        // 前提：三条文案确实不等宽（否则这条用例退化成「等长巧合」，钉不住任何东西）。
        assertTrue(
            "三条英文文案宽度应当不同，实测 ${texts.map { it.width }}",
            (texts.maxOf { it.width } - texts.minOf { it.width }) > 10f
        )
        val lefts = texts.map { it.left }
        assertEquals("三枚文字左边缘必须相同（图标成列）", lefts[0], lefts[1], 1f)
        assertEquals("三枚文字左边缘必须相同（图标成列）", lefts[0], lefts[2], 1f)
        // 图标左边缘 = 文字左边缘 − 28dp，故图标也成列。
        assertEquals("三枚按钮必须等高", buttons[0].height, buttons[2].height, 1f)
    }

    @Test
    fun `英文 320dp 二倍字号折行后三枚等高且文字不被裁`() {
        // 视口给足高度，让三枚同时在场（紧凑版式由字号触发，不依赖矮视口）。
        render(320, 1800, 2f)

        val buttons = labels.map { buttonBounds(it) }
        val texts = labels.map { textBounds(it) }

        assertEquals("折行后三枚必须等高", buttons[0].height, buttons[1].height, 1f)
        assertEquals("折行后三枚必须等高", buttons[0].height, buttons[2].height, 1f)
        // 最长那条（Back to Library）确实折了行，否则本用例没测到东西。
        assertTrue(
            "最长文案应当折成两行，实测高度 ${texts[2].height} vs 单行 ${texts[0].height}",
            texts[2].height > texts[0].height * 1.5f
        )
        labels.forEachIndexed { i, label ->
            assertTrue(
                "$label：文字不能被按钮裁掉（文字高 ${texts[i].height} / 按钮高 ${buttons[i].height}）",
                texts[i].height <= buttons[i].height + 1f
            )
        }
        val lefts = texts.map { it.left }
        assertEquals("折行后图标仍须成列", lefts[0], lefts[1], 1f)
        assertEquals("折行后图标仍须成列", lefts[0], lefts[2], 1f)
    }
}
