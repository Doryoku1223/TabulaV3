package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r766 收口护栏：玻璃「强度读取」与「上缘柔光画刷」全库唯一实现。
 *
 * 以前：
 * - `LocalLiquidGlassIntensity.current.coerceIn(0, 100) / 100f` 在 6 个调用点逐字重复；
 * - `Brush.verticalGradient(listOf(White·highlightTopAlpha, White·(深 0.02 / 浅 0.08)))` 在 5 个
 *   调用点逐字重复。
 * 改一处漏一处就会漂（r487「风格没统一」的直接成因）。现在统一走
 * `glassIntensityNormalized(...)` 与 `glassHighlightBrush(tokens, isDarkTheme)`。
 *
 * 防两件事：
 * ① 有人又在调用点内联手写强度归一（`coerceIn(0,100)/100f`）；
 * ② 有人又内联上缘柔光渐变（`tokens.highlightTopAlpha`）而不走 helper。
 */
class GlassDedupGuardrailTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private val glassCallPoints = listOf(
        "com/tabula/v3/ui/components/TopBar.kt",
        "com/tabula/v3/ui/components/ModeToggle.kt",
        "com/tabula/v3/ui/components/FilterDockSheet.kt",
        "com/tabula/v3/ui/components/FixedTagBar.kt",
        "com/tabula/v3/ui/components/AlbumDropTarget.kt",
        "com/tabula/v3/ui/screens/DeckGalleryGrid.kt"
    )

    @Test
    fun `glass intensity is normalized through the shared function only`() {
        glassCallPoints.forEach { path ->
            val s = source(path)
            assertFalse(
                "$path 又内联手写强度归一（应走 glassIntensityNormalized）",
                s.contains("LocalLiquidGlassIntensity.current.coerceIn(0, 100) / 100f")
            )
        }
        val mapping = source("com/tabula/v3/ui/components/GlassIntensityMapping.kt")
        assertTrue("glassIntensityNormalized 必须存在（唯一归一入口）",
            mapping.contains("internal fun glassIntensityNormalized(raw: Int): Float"))
    }

    @Test
    fun `highlight brush comes from the single shared helper`() {
        assertTrue("glassHighlightBrush 必须存在（唯一柔光画刷）",
            source("com/tabula/v3/ui/components/GlassIntensityMapping.kt")
                .contains("internal fun glassHighlightBrush(tokens: GlassDockTokens, isDarkTheme: Boolean): Brush"))
        // 5 处曾内联该渐变的调用点，现在都必须走 helper，且不许再直接读 highlightTopAlpha。
        val brushCallPoints = listOf(
            "com/tabula/v3/ui/components/ModeToggle.kt",
            "com/tabula/v3/ui/components/FilterDockSheet.kt",
            "com/tabula/v3/ui/components/FixedTagBar.kt",
            "com/tabula/v3/ui/components/AlbumDropTarget.kt",
            "com/tabula/v3/ui/screens/DeckGalleryGrid.kt"
        )
        brushCallPoints.forEach { path ->
            val s = source(path)
            assertTrue("$path 上缘柔光应走 glassHighlightBrush", s.contains("glassHighlightBrush("))
            assertFalse("$path 不应再内联读 tokens.highlightTopAlpha", s.contains("tokens.highlightTopAlpha"))
        }
    }

    @Test
    fun `border brushes come from the single shared helpers`() {
        val mapping = source("com/tabula/v3/ui/components/GlassIntensityMapping.kt")
        assertTrue("glassBorderBrush 必须存在",
            mapping.contains("internal fun glassBorderBrush(tokens: GlassDockTokens): Brush"))
        assertTrue("glassBorderFade 必须存在",
            mapping.contains("internal fun glassBorderFade(color: Color): Brush"))
        // 令牌版：ModeToggle / FilterDock 不许再内联 brightEdgeAlpha*0.35f
        listOf(
            "com/tabula/v3/ui/components/ModeToggle.kt",
            "com/tabula/v3/ui/components/FilterDockSheet.kt"
        ).forEach { path ->
            val s = source(path)
            assertTrue("$path 描边应走 glassBorderBrush", s.contains("glassBorderBrush(tokens)"))
            assertFalse("$path 不应再内联 brightEdgeAlpha * 0.35f", s.contains("brightEdgeAlpha * 0.35f"))
        }
        // 本地色版：FixedTagBar / AlbumDropTarget 不许再内联 borderColor.alpha*0.5
        listOf(
            "com/tabula/v3/ui/components/FixedTagBar.kt",
            "com/tabula/v3/ui/components/AlbumDropTarget.kt"
        ).forEach { path ->
            val s = source(path)
            assertTrue("$path 描边应走 glassBorderFade", s.contains("glassBorderFade(borderColor)"))
            assertFalse("$path 不应再内联 borderColor.alpha * 0.5f", s.contains("borderColor.alpha * 0.5f"))
        }
    }
}
