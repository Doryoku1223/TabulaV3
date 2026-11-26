package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r860 护栏：**列表 / 提示条上的单行文本必须显式省略号**，不许让系统按默认 `Clip` 硬裁。
 *
 * 与 [CardMetadataOverflowTest] 同一口径（r859 在牌堆卡片上发现的问题），这条把范围扩到
 * r860 普查 `docs/SURVEY-单行文本省略号普查.md` 里判为「真问题」的 4 个文件：
 * 回收站列表主/副行、归类面板图集 chip（两态）、隔离进度与失败提示条、隔离区待删除警告条。
 *
 * 为什么必须显式写：`maxLines = 1` 不配 `overflow` 时默认 `TextOverflow.Clip` —— 直接裁掉，
 * 没有省略号；用户看不出"这里还有内容"，会以为文件名/提示语本来就这么短。
 * 320dp 宽 + `font_scale 2.0` 是最狠组合，一眼就能逼出来。
 */
class SingleLineOverflowTest {

    private fun source(path: String): String = File("src/main/java/$path").readText()

    /**
     * 该 `maxLines = 1` 是否在**紧随其后**（允许中间夹注释/空行）给出了省略号。
     *
     * 为什么不是死板"下一行"：本轮的改法就在两行之间写了「为什么加」的注释，死板匹配会把它
     * 判成没写（护栏第一版就是这么红的）。这里跳过注释与空行，遇到第一条**实代码行**才下结论 ——
     * 既容忍注释，又不会把后面无关 Text 的 overflow 误认成这一处的。
     */
    private fun hasOverflowSoon(lines: List<String>, index: Int): Boolean {
        if (lines[index].contains("overflow = TextOverflow.Ellipsis")) return true
        for (offset in 1..3) {
            val next = lines.getOrNull(index + offset) ?: return false
            val trimmed = next.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("//")) continue
            return trimmed.contains("overflow = TextOverflow.Ellipsis")
        }
        return false
    }

    /** 每个 `maxLines = 1` 都必须显式给出 overflow（单行/多行/隔注释都允许）。 */
    private fun assertEverySingleLineHasOverflow(path: String) {
        val lines = source(path).lines()
        val offenders = mutableListOf<Int>()
        lines.forEachIndexed { index, line ->
            if (!line.contains("maxLines = 1")) return@forEachIndexed
            if (!hasOverflowSoon(lines, index)) offenders += index + 1
        }
        assertTrue(
            "$path 里这些行的 maxLines = 1 没写 overflow = TextOverflow.Ellipsis（默认 Clip 会硬裁）：$offenders",
            offenders.isEmpty()
        )
    }

    @Test
    fun `recycle bin rows ellipsize instead of clipping`() {
        val path = "com/tabula/v3/ui/screens/RecycleBinScreen.kt"
        assertTrue(
            "回收站要 import TextOverflow",
            source(path).contains("import androidx.compose.ui.text.style.TextOverflow")
        )
        assertEverySingleLineHasOverflow(path)
    }

    @Test
    fun `album drop target chips ellipsize in both states`() {
        val path = "com/tabula/v3/ui/components/AlbumDropTarget.kt"
        assertTrue(
            "归类面板要 import TextOverflow",
            source(path).contains("import androidx.compose.ui.text.style.TextOverflow")
        )
        assertEverySingleLineHasOverflow(path)
        // 未选中态与选中态是同一组件的两个分支，省略行为必须一致（只改一支会前后不一致）。
        assertTrue(
            "两处 chip 都要有省略号",
            Regex("overflow = TextOverflow\\.Ellipsis").findAll(source(path)).count() >= 2
        )
    }

    @Test
    fun `quarantine banners ellipsize`() {
        val collection = "com/liangqing/photos/ui/CollectionPages.kt"
        val quarantine = "com/liangqing/photos/ui/QuarantineScreen.kt"
        assertTrue(
            "CollectionPages 要 import TextOverflow",
            source(collection).contains("import androidx.compose.ui.text.style.TextOverflow")
        )
        assertTrue(
            "QuarantineScreen 要 import TextOverflow",
            source(quarantine).contains("import androidx.compose.ui.text.style.TextOverflow")
        )
        assertEverySingleLineHasOverflow(collection)
        assertEverySingleLineHasOverflow(quarantine)
    }
}
