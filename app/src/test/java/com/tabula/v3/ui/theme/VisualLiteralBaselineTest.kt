package com.tabula.v3.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r953：视觉字面量**只许降，不许升**。
 *
 * ## 为什么需要这条
 *
 * 2026-12-10 那轮 UI 重构（`## r951`）铺了 19 个文件才被否（`## r952`）。根因之一是
 * 页面里散着大量 `Color(0x…)` / `RoundedCornerShape(数字.dp)` —— token 改了它们不动，
 * 于是"换一套界面"必然变成"人工扫全仓"，且一定会漏。
 *
 * 这条护栏不要求一次清完（461 处存量），只要求**新代码不再往里加**：
 * 加一处 `Color(0xFF…)` 就红，逼你用 `LqTheme.color.xxx` 或 `LqColor.xxx(dark)`。
 *
 * ## 怎么改
 *
 * - 要新增配色 → 加进 `LqPalette` / `ClassicDesign`（再同步 `LqColorTokenTest`）；
 * - 要新增圆角 → 加进 `LqShapes`；
 * - 清掉存量后 → `python tools/lq_visual_baseline.py --write` 收紧基线（**不许手改**）。
 *
 * ## 什么不算
 *
 * `Color.White.copy(alpha = …)` / `Color.Black.copy(alpha = …)` 这类**效果叠加**
 * （阴影、照片上压暗、亮边）不在统计范围内 —— 它们表达的是"在基色上叠一层"，
 * 不是角色色，token 化会把设计细节抹平（`ImageCard` 里 0.72 的渐变盖就是例子）。
 */
class VisualLiteralBaselineTest {

    /**
     * 兼容两种工作目录：Gradle 单测跑在 `app/` 下，而脚本/人工从仓库根跑。
     * 与 `SourceScan.sourceRoot()` 同一套写法，避免"本地绿、CI 红"。
     */
    private fun root(): File =
        listOf(File("app/src/main/java"), File("src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录（工作目录既不是仓库根也不是 app/）")

    private fun baseFile(): File =
        listOf(
            File("docs/visual-literal-baseline.txt"),
            File("../docs/visual-literal-baseline.txt")
        ).firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 docs/visual-literal-baseline.txt（跑 tools/lq_visual_baseline.py --write）")

    /** 统一成脚本的写法：`app/src/main/java/...`（相对仓库根）。 */
    private fun relPath(f: File): String {
        val norm = f.path.replace(File.separatorChar, '/')
        return if (norm.startsWith("app/")) norm else "app/$norm"
    }

    /** 与 `tools/lq_visual_baseline.py` 必须逐字一致，否则基线与护栏会错位。 */
    private val colorRe = Regex("""Color\(0x[0-9A-Fa-f]{6,8}\)""")
    private val radiusRe = Regex("""RoundedCornerShape\(\s*[0-9.]+\s*\.dp""")

    private fun loadBaseline(): Map<String, Int> =
        baseFile().readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size == 2) parts[0] to parts[1].toInt() else null
            }
            .toMap()

    private fun scanCurrent(): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        root().walkTopDown()
            .filter { it.isFile && it.name.endsWith(".kt") }
            .forEach { f ->
                val norm = f.path.replace(File.separatorChar, '/')
                // 与 tools/lq_visual_baseline.py 的 SKIP_DIR_PARTS / SKIP_FILES 保持一致。
                if (norm.contains("/ui/theme/")) return@forEach
                if (norm.endsWith("components/GlassShape.kt")) return@forEach
                val text = f.readText()
                val n = colorRe.findAll(text).count() + radiusRe.findAll(text).count()
                if (n > 0) counts[relPath(f)] = n
            }
        return counts
    }

    @Test
    fun `视觉字面量不比基线多`() {
        val base = loadBaseline()
        assertTrue(
            "基线文件不存在或为空：${baseFile().path}",
            base.isNotEmpty()
        )
        val current = scanCurrent()

        val violations = mutableListOf<String>()
        current.forEach { (file, n) ->
            val allowed = base[file] ?: 0
            if (n > allowed) violations += "$file: 基线 $allowed → 当前 $n"
        }

        assertTrue(
            buildString {
                appendLine("有 ${violations.size} 个文件新增了视觉字面量（只许降不许升）：")
                violations.sorted().forEach { appendLine("  $it") }
                appendLine()
                appendLine("改法：颜色用 LqTheme.color.xxx / LqColor.xxx(dark)，圆角用 LqTheme.shape / LqRadius.xxx；")
                appendLine("确实需要新档位就先加进 LqPalette / LqShapes，再跑 tools/lq_visual_baseline.py --write。")
            },
            violations.isEmpty()
        )
    }

    private fun relExists(rel: String): Boolean =
        File(rel).exists() || File(rel.removePrefix("app/")).exists()

    @Test
    fun `基线里的文件路径都还在`() {
        // 文件被删/改名后基线会残留，导致额度被"幽灵文件"占着，慢慢失去约束力。
        val missing = loadBaseline().keys.filterNot { relExists(it) }
        assertEquals("基线里残留了不存在的文件（删文件后请跑 --write 收紧）：$missing", emptyList<String>(), missing)
    }
}
