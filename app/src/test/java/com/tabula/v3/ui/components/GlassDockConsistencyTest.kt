package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r487 护栏：两枚底部胶囊（首页「卡片/图库」ModeToggle 与各浏览页「筛选」FilterDock）
 * 必须共用同一套玻璃参数，并且真玻璃要有可读性磨砂底。
 *
 * 防三件事：
 * ① 有人给 FilterDock 又把 tint/border/darkEdge/blur 写死回源码（r487 用户实锤「风格没统一」）；
 * ② 有人只给一枚胶囊接强度滑块或磨砂底（深浅主题/滑块一动必漂）；
 * ③ 有人把模糊半径推回 26dp（r483 真机否决）或超过 18dp。
 */
class GlassDockConsistencyTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun toggle() = source("com/tabula/v3/ui/components/ModeToggle.kt")
    private fun dock() = source("com/tabula/v3/ui/components/FilterDockSheet.kt")
    private fun surface() = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
    private fun mapping() = source("com/tabula/v3/ui/components/GlassIntensityMapping.kt")

    @Test
    fun `both bottom capsules consume the shared glass tokens`() {
        assertTrue("首页 ModeToggle 必须读玻璃强度滑块",
            toggle().contains("LocalLiquidGlassIntensity.current"))
        assertTrue("筛选 Dock 必须读玻璃强度滑块",
            dock().contains("LocalLiquidGlassIntensity.current"))
        assertTrue("ModeToggle 未调用 glassDockTokens",
            toggle().contains("glassDockTokens(intensity, isDarkTheme)"))
        assertTrue("FilterDock 未调用 glassDockTokens —— 两枚胶囊又会各写一套参数",
            dock().contains("glassDockTokens(intensity, isDarkTheme)"))
        assertTrue("共享 token 里缺少模糊半径（N5 强度联动）",
            mapping().contains("glassBlurRadiusDp(intensity"))
    }

    @Test
    fun `filter dock no longer hardcodes the old glass parameters`() {
        val s = dock()
        assertFalse("不许把 borderColor 再写死成 White 0.70（应走 tokens.brightEdgeAlpha）",
            s.contains("borderColor = Color.White.copy(alpha = 0.70f)"))
        assertFalse("不许把 darkEdgeColor 再写死成 Black 0.22（应走 tokens.darkEdgeAlpha）",
            s.contains("darkEdgeColor = Color.Black.copy(alpha = 0.22f)"))
        assertFalse("不许把 blurRadius 再写死成 14.dp（应走 tokens.blurRadiusDp）",
            s.contains("blurRadius = 14.dp"))
        assertFalse("不许把真玻璃 tint 再写死成 0.08/0.10（应走 tokens.tintAlpha）",
            Regex("tint = if \\(isDarkTheme\\) Color\\.White\\.copy\\(alpha = 0\\.10f\\)").containsMatchIn(s))
        assertTrue("两枚胶囊都要传 borderColor / darkEdgeColor 的 token",
            s.contains("tokens.brightEdgeAlpha") && s.contains("tokens.darkEdgeAlpha"))
    }

    @Test
    fun `real backdrop glass keeps the legibility underlay on both capsules`() {
        assertTrue("BackdropGlassSurface 缺少 legibilityColor 参数",
            surface().contains("legibilityColor: Color = Color.Unspecified"))
        val s = surface()
        val legibility = s.indexOf("Modifier.background(legibilityColor)")
        val tint = s.indexOf(".background(effectiveTint)")
        assertTrue("磨砂底必须先画、玻璃染色后画，否则读作一块白药丸",
            legibility >= 0 && tint > legibility)
        assertTrue("ModeToggle 未传磨砂底", toggle().contains("legibilityColor = glassLegibilityColor("))
        assertTrue("FilterDock 未传磨砂底", dock().contains("legibilityColor = glassLegibilityColor("))
    }

    @Test
    fun `blur and refraction share the draw node so the backdrop is really blurred`() {
        val s = surface()
        assertTrue("模糊与折射必须串成一条 renderEffect 链（r487 真机修复）",
            s.contains("RenderEffect.createChainEffect(blurEffect, refractionEffect)"))
        val g = s.indexOf(".graphicsLayer { renderEffect = composeEffect }")
        val d = s.indexOf(".drawWithContent {", g)
        assertTrue("graphicsLayer 必须与 drawLayer 所在的 drawWithContent 同一节点",
            g >= 0 && d > g)
        assertFalse(
            "不许退回「外层 blur / 内层 shader / 最内层 drawLayer」三层嵌套：" +
                "子 GraphicsLayer 会被单独合成，外层 renderEffect 采不到它 ⇒ 文字依旧清晰",
            s.contains(".graphicsLayer { renderEffect = blurEffect }")
        )
    }

    @Test
    fun `blur radius stays inside the validated 14 to 18 dp band`() {
        assertEquals("超清端必须是 r483 验收过的 14dp", 14f, glassBlurRadiusDp(0f), 0.001f)
        assertEquals("完全着色端上限 18dp，26dp 已被真机否决", 18f, glassBlurRadiusDp(1f), 0.001f)
        assertEquals("默认档 50 落在 16dp", 16f, glassBlurRadiusDp(0.5f), 0.001f)
        assertTrue(mapping().contains("glassMix(14f, 18f, intensity)"))
    }

    @Test
    fun `legibility alpha is bounded and r515 dark underlay blocks high contrast backdrops`() {
        val lightDefault = glassLegibilityAlpha(0.5f, false)
        val darkDefault = glassLegibilityAlpha(0.5f, true)
        assertTrue("浅色默认档磨砂底应在 0.52~0.82（0.48 实测挡不住背后图标）",
            lightDefault in 0.52f..0.82f)
        assertTrue("深色默认档磨砂底 r515 提到 0.60~0.90", darkDefault in 0.60f..0.90f)
        assertTrue("r515：深色默认须 ≥0.72 才压得住背后高对比白字截图（r514 真机实拍叠读）",
            darkDefault >= 0.72f)
        // r487 原断言「深色必须比浅色更克制，避免深底发灰」随 r515 拍板作废：
        // 深色底是 #1C1C1E 深灰黑，提高 alpha 只会更实、不会发灰；0.59 实测会叠读。
        assertTrue("强度右端更不透明", glassLegibilityAlpha(1f, false) > lightDefault)
        assertTrue("强度右端深色也更不透明", glassLegibilityAlpha(1f, true) > darkDefault)
    }

    @Test
    fun `shared token values match the individual mappings`() {
        val t = glassDockTokens(0.5f, false)
        assertEquals(glassBlurRadiusDp(0.5f), t.blurRadiusDp, 0.001f)
        assertEquals(glassTintAlpha(0.5f, false), t.tintAlpha, 0.001f)
        assertEquals(glassDarkEdgeAlpha(0.5f), t.darkEdgeAlpha, 0.001f)
        assertEquals(glassBrightEdgeAlpha(0.5f, false), t.brightEdgeAlpha, 0.001f)
        assertEquals(glassHighlightTopAlpha(0.5f, false), t.highlightTopAlpha, 0.001f)
        assertEquals(glassLegibilityAlpha(0.5f, false), t.legibilityAlpha, 0.001f)
    }

    private fun sheet() = source("com/tabula/v3/ui/components/GlassBottomSheet.kt")

    @Test
    fun `r515 glass bottom sheet is truly opaque so the grid cannot bleed through`() {
        val s = sheet()
        assertTrue("玻璃弹层背景必须完全不透明（0.92 真机挡不住背后网格，r514 实拍）",
            s.contains("val glassBackgroundAlpha: Float = 1.0f"))
        assertTrue("ModalBottomSheet 容器也要给实色，作第二道保险",
            s.contains("containerColor = effectiveContainerColor"))
        assertFalse("不许把液态玻璃分支的 sheet 容器退回全透明",
            s.contains("Color.Transparent else containerColor"))
    }

    @Test
    fun `r515 dark legibility is raised through the shared mapping only`() {
        val m = mapping()
        assertTrue("深色磨砂底要提到 0.60..0.90（默认约 0.75）",
            m.contains("glassMix(0.60f, 0.90f, intensity)"))
        assertTrue("浅色磨砂底不许跟着改（r515 只动深色）",
            m.contains("glassMix(0.52f, 0.82f, intensity)"))
        assertFalse("不许退回 r487 的深色区间",
            m.contains("glassMix(0.44f, 0.74f, intensity)"))
        assertTrue("磨砂底必须仍是所有玻璃控件共用的同一个函数（跨页一致性）",
            m.contains("internal fun glassLegibilityColor(intensity: Float, isDarkTheme: Boolean)"))
    }
}
