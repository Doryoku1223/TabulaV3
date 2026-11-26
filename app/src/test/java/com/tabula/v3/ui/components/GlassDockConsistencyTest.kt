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
        // r883：染色那一层从 `background(effectiveTint)` 改名为 `background(pressedTint)`
        //（按下时要在同一处提亮，避免再叠一层）。顺序语义不变：磨砂底在前、染色在后。
        val tint = s.indexOf(".background(pressedTint)")
        assertTrue("磨砂底必须先画、玻璃染色后画，否则读作一块白药丸",
            legibility >= 0 && tint > legibility)
        assertTrue("ModeToggle 未传磨砂底", toggle().contains("legibilityColor = glassLegibilityColor("))
        assertTrue("FilterDock 未传磨砂底", dock().contains("legibilityColor = glassLegibilityColor("))
    }

    @Test
    fun `blur and refraction share the draw node so the backdrop is really blurred`() {
        val s = surface()
        // r697 定稿：chain(outer=blur, inner=refraction)——模糊是核心功能（折射/色散放弃）。
        assertTrue("模糊与折射必须串成一条 renderEffect 链（r487 修复；r697 定稿=blur 外层）",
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
        // r881（用户拍板「先做通透度」）：浅色 0.52..0.82 → 0.28..0.52。
        // 原 0.67 让玻璃只透出三成背景，观感变成不透明白药丸；可读性改由
        // rememberGlassTextShadow（极性文字阴影）承担，见 GlassIntensityMapping.kt。
        // r886：再收到 0.34..0.58（默认 0.46）—— 真机在大字号文件名上 0.40 挡不住穿透。
        assertTrue("浅色默认档磨砂底应在 0.34~0.58（r886 默认 0.46）",
            lightDefault in 0.34f..0.58f)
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
    fun `r517 glass bottom sheet keeps single edge - handle lives inside content`() {
        val s = sheet()
        // r515 的「容器实色双保险」被 r516 用户报障推翻：外层实色容器自带 M3 圆角实色边，
        // 与内层玻璃上缘光两条错位 =「顶部两条边框」。r517 两刀：①外层回透明（挡透靠
        // 内层 alpha=1.0 实底）；②**dragHandle slot 整个放弃**——slot 在 content 之外，
        // 「手柄区实底 + content 玻璃盒」任何组合都是两个独立块、两条顶边错位（修法 A
        // 第一版真机实测仍是两条边+手柄不居中）；手柄条画进 content（SheetHandle）后
        // 手柄与内容同容器，整张 sheet 只剩玻璃盒顶边一条。
        assertTrue("玻璃弹层背景必须完全不透明（挡透的根本修复，不许退回 0.92）",
            s.contains("val glassBackgroundAlpha: Float = 1.0f"))
        assertTrue("液态玻璃分支外层容器必须透明（消外层 M3 实色边）",
            s.contains("containerColor = if (isLiquidGlassEnabled) Color.Transparent else containerColor"))
        assertTrue("dragHandle slot 必须放弃（slot 与 content 是两个独立块 = 两条顶边的来源）",
            s.contains("dragHandle = null"))
        assertTrue("手柄条必须画进 content（SheetHandle 构件，两分支共用）",
            s.contains("private fun SheetHandle(") && s.contains("SheetHandle(isDarkTheme = isDarkTheme)"))
    }

    @Test
    fun `r515 dark legibility is raised through the shared mapping only`() {
        val m = mapping()
        assertTrue("深色磨砂底要提到 0.60..0.90（默认约 0.75）",
            m.contains("glassMix(0.60f, 0.90f, intensity)"))
        // r881：浅色从 0.52..0.82 降到 0.28..0.52（用户拍板先做通透度），
        // 深色不动。断言的意图从「浅色不许改」变成「浅色只能是这个新口径」。
        assertTrue("浅色磨砂底 r886 改为 0.34..0.58（默认 0.46）",
            m.contains("glassMix(0.34f, 0.58f, intensity)"))
        assertFalse("不许退回 r515 的浅色 0.52..0.82",
            m.contains("glassMix(0.52f, 0.82f, intensity)"))
        assertTrue("磨砂底必须仍是所有玻璃控件共用的同一个函数（跨页一致性）",
            m.contains("internal fun glassLegibilityColor(intensity: Float, isDarkTheme: Boolean)"))
        assertTrue("r881：可读性兜底必须走共享的极性文字阴影",
            m.contains("internal fun rememberGlassTextShadow(isDarkTheme: Boolean): Shadow"))
    }
}
