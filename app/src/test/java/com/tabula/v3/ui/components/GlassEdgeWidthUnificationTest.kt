package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r766 收边批次 1 护栏：暗边宽度全库唯一 1.2dp + 顶栏浅色亮边改用共享白令牌。
 *
 * 用户拍板（G-01/G-02/G-03）：
 * - 暗边统一 1.2dp（r689 ModeToggle 真机验证过「不读成框」的档位）；
 * - 浅色亮边统一白色 brightEdgeAlpha（顶栏从黑 6%/0.5dp 改白，外层 1dp 黑 8% hairline 保留）；
 * - 不加投影（G-04 不在本批次）。
 *
 * 防三件事：
 * ① 有人把某处暗边改回 1.8dp（#3 FilterDock / #4 chip / #5 拖选 chip / #6 图库顶栏的旧值）；
 * ② 有人把 BackdropGlassSurface 默认暗边改回 1.8dp；
 * ③ 有人把顶栏浅色亮边改回黑 6% 或绕开 brightEdgeAlpha 令牌。
 *
 * 查看器页码条 / 提示胶囊刻意 0dp + Transparent（r473b clear 语义），不在钉死范围。
 */
class GlassEdgeWidthUnificationTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `all real-backdrop dark edges use the unified 1_2dp width`() {
        // 6 处调用点 + 组件默认值，全部 1.2dp；viewer 两处 0dp 是 clear 语义，刻意不钉。
        val callPoints = listOf(
            "com/tabula/v3/ui/components/TopBar.kt",
            "com/tabula/v3/ui/components/ModeToggle.kt",
            "com/tabula/v3/ui/components/FilterDockSheet.kt",
            "com/tabula/v3/ui/components/FixedTagBar.kt",
            "com/tabula/v3/ui/components/AlbumDropTarget.kt",
            "com/tabula/v3/ui/screens/DeckGalleryGrid.kt"
        )
        callPoints.forEach { path ->
            val s = source(path)
            assertTrue("$path 暗边未统一到 1.2dp（G-01）", s.contains("darkEdgeWidth = 1.2.dp"))
            assertFalse("$path 仍有旧 1.8dp 暗边（G-01）", s.contains("darkEdgeWidth = 1.8.dp"))
        }
        val surface = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
        assertTrue("BackdropGlassSurface 默认暗边必须是 1.2dp",
            surface.contains("darkEdgeWidth: Dp = 1.2.dp"))
    }

    @Test
    fun `top bar light bright edge uses the shared white token`() {
        val topBar = source("com/tabula/v3/ui/components/TopBar.kt")
        assertTrue("顶栏浅色亮边必须走 glassBrightEdgeAlpha 白令牌（G-02 拍板 A）",
            topBar.contains("Color.White.copy(alpha = glassBrightEdgeAlpha(glassIntensity, isDarkGlass))"))
        assertFalse("不许退回浅色黑 6% 亮边（G-02）",
            topBar.contains("Color.Black.copy(alpha = 0.06f)"))
        // r591 的轮廓保证：外层 1dp 黑 8% hairline 必须保留，白边在近白底消失也不丢轮廓。
        assertTrue("外层黑 8% hairline 是 r591 修「边框不清楚」的保证，不许删",
            topBar.contains("Color.Black.copy(alpha = 0.08f)"))
    }
}
