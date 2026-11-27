package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r859 护栏：**卡片元数据单行文本必须显式省略号**，不许让系统按默认 Clip 硬裁。
 *
 * 背景（实测，不是推测）：`font_scale 2.0` + 320dp 宽的模拟器上，手机牌堆卡片第二行
 * 「2026-09-01_13-31-00 · 0 B」被裁成「2026-09-01_13-31」—— 尾部「-00 · 0 B」整段消失，
 * 且没有省略号，看起来像文件名本来就这么长。原因：`ImageCard` 的两行元数据写了
 * `maxLines = 1` 却没写 `overflow`，默认 `TextOverflow.Clip`。
 *
 * NAS 牌堆的同一位置（`NasDeckCard`）一直带 `TextOverflow.Ellipsis`，两边本来就不一致；
 * 本护栏同时钉住「两处都显式省略号」，防止以后只改一边。
 *
 * 只钉**牌堆卡片**这两个文件：别处（如图集宫格标题）有自己的截断口径，不在本条范围。
 */
class CardMetadataOverflowTest {

    private fun source(path: String): String = File("src/main/java/$path").readText()

    /** 每个 `maxLines = 1` 都必须在同一行或下一行给出 overflow（写法允许单行/多行两种）。 */
    private fun assertEverySingleLineHasOverflow(path: String) {
        val lines = source(path).lines()
        val offenders = mutableListOf<Int>()
        lines.forEachIndexed { index, line ->
            if (!line.contains("maxLines = 1")) return@forEachIndexed
            // 单行写法：同一行就有 overflow；多行写法：下一行是 overflow。
            val sameLine = line.contains("overflow = TextOverflow.Ellipsis")
            val nextLine = lines.getOrNull(index + 1)
                ?.contains("overflow = TextOverflow.Ellipsis") == true
            if (!sameLine && !nextLine) offenders += index + 1
        }
        assertTrue(
            "$path 里这些行的 maxLines = 1 没写 overflow = TextOverflow.Ellipsis（默认 Clip 会硬裁）：$offenders",
            offenders.isEmpty()
        )
    }

    /**
     * task: guardrail —— 锚到**那一处 Text** 的窗口，只在窗口里找单行 + 省略号。
     *
     * 原来这里写的是 `s.contains("metadataLine1")`：`metadataLine1` 在 ImageCard.kt 里出现 4 次
     * （解构声明、两处判空、Text 实参），只要变量名还在就绿 —— 那一行 Text 改成换行/去掉 overflow
     * 都发现不了（「断言存在」不等于「断言行为」）。
     *
     * 窗口长度取到「下一个 Text 的锚点之前」：第一行 650、第二行 300（实测两处
     * `text = metadataLineN,` → `overflow` 的距离分别是 581 / 248 字符），
     * 不会串到相邻的 Text 上去。
     */
    private fun assertMetadataTextIsSingleLine(
        src: String,
        anchor: String,
        windowSize: Int,
        what: String
    ) {
        val at = src.indexOf(anchor)
        assertTrue("找不到锚点 '$anchor'（元数据 Text 被改名/搬走了？护栏要跟着改）", at >= 0)
        val window = src.substring(at, minOf(src.length, at + windowSize))
        assertTrue("$what 仍要单行（maxLines = 1）", window.contains("maxLines = 1"))
        assertTrue(
            "$what 仍要省略号（overflow = TextOverflow.Ellipsis）",
            window.contains("overflow = TextOverflow.Ellipsis")
        )
    }

    @Test
    fun `phone deck card metadata ellipsizes instead of clipping`() {
        val path = "com/tabula/v3/ui/components/ImageCard.kt"
        assertTrue(
            "ImageCard 要 import TextOverflow",
            source(path).contains("import androidx.compose.ui.text.style.TextOverflow")
        )
        assertEverySingleLineHasOverflow(path)
        // 两行元数据都走 bodyMedium / labelSmall，钉住它们仍是「单行 + 省略号」而不是改成换行。
        val s = source(path)
        assertMetadataTextIsSingleLine(s, "text = metadataLine1,", 650, "元数据第一行")
        assertMetadataTextIsSingleLine(s, "text = metadataLine2,", 300, "元数据第二行")
    }

    @Test
    fun `nas deck card metadata keeps the same rule`() {
        val path = "com/liangqing/photos/ui/NasDeckCard.kt"
        assertTrue(
            "NasDeckCard 要 import TextOverflow",
            source(path).contains("import androidx.compose.ui.text.style.TextOverflow")
        )
        assertEverySingleLineHasOverflow(path)
    }
}
