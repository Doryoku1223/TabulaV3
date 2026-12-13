package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r793（`docs/GLASS-EDGE-CHECKLIST.md` G-06 策略表落地）：全 App 曾并存 5 档圆角数
 * （12 / 14 / 22 / 100 / Rectangle），看着像五套语言，拆开只有三种语义：
 * **胶囊**（半径=半高）、**圆角方**（有意留方感）、**全宽贴边**。
 *
 * 用户拍板：胶囊 #2 与提示胶囊 #3 改 `Pill`（像素不变）；chip 保留 14dp；顶栏保留 12dp。
 * 本护栏钉死两件事：
 * 1. 令牌存在且语义写清（Pill 必须用 CircleShape，不许退回 `RoundedCornerShape(100.dp)` 哨兵）；
 * 2. 该胶囊化的四处**必须**用令牌，而**不该**胶囊化的（chip 14dp / 顶栏 12dp）不许被顺手改掉。
 */
class GlassShapeTokenTest {

    private fun source(path: String): String = File("src/main/java/$path").readText()

    @Test
    fun `pill token is a real circle shape not a 100dp sentinel`() {
        val token = source("com/tabula/v3/ui/components/GlassShape.kt")
        assertTrue("Pill 必须是 CircleShape（半径由 min 边钳死）", token.contains("val Pill: Shape = CircleShape"))
        assertTrue("不许用 RoundedCornerShape(100) 这种哨兵写法", !token.contains("RoundedCornerShape(100"))
        assertTrue("顶栏 12dp 独立档要留名", token.contains("val IconButton: Shape = RoundedCornerShape(12.dp)"))
        assertTrue("全宽贴边要留名", token.contains("val FullBleed: Shape = RectangleShape"))
    }

    @Test
    fun `capsules use the token and leave no 100dp sentinel`() {
        listOf(
            "com/tabula/v3/ui/components/ModeToggle.kt",
            "com/tabula/v3/ui/components/FilterDockSheet.kt"
        ).forEach { path ->
            val s = source(path)
            assertTrue("$path 底部胶囊要走 GlassShape.Pill", s.contains("GlassShape.Pill"))
            assertEquals("$path 不许残留 100dp 哨兵", 0, Regex("RoundedCornerShape\\(100").findAll(s).count())
        }
        // task: viewer-split —— 查看器的胶囊（ViewerActionPill）随刀四进 ViewerViewChrome.kt；
        // 断言原样（必须走 GlassShape.Pill、不许 22dp 半高哨兵），只换扫哪份文件。
        listOf(
            "com/tabula/v3/ui/components/ViewerViewChrome.kt",
            "com/tabula/v3/ui/components/MediaInfoSheet.kt"
        ).forEach { path ->
            val s = source(path)
            assertTrue("$path 提示胶囊要走 GlassShape.Pill", s.contains("GlassShape.Pill"))
            assertEquals("$path 不许残留 22dp 半高哨兵", 0, Regex("RoundedCornerShape\\(22\\.dp\\)").findAll(s).count())
        }
    }

    @Test
    fun `top bar icon block keeps its own radius`() {
        // 用户拍板：顶栏图标底块保留 12dp（有意留方感，不参与胶囊化）。
        // r793 落地时把它命名成 `IconButton` 令牌 —— 数值不变，只是不再写魔法数。
        val topBar = source("com/tabula/v3/ui/components/TopBar.kt")
        assertTrue("顶栏图标底块要走 GlassShape.IconButton", topBar.contains("GlassShape.IconButton"))
        assertEquals(
            "顶栏不该残留 12dp 字面量（统一走令牌，改一处生效）",
            0,
            Regex("RoundedCornerShape\\(12\\.dp\\)").findAll(topBar).count()
        )
    }

    @Test
    fun `deck tag chip keeps the 14dp shape`() {
        // r824：这条原来钉的是 `AlbumChips.kt` 的 CircleShape —— 但那个组件**全仓零引用**（已删），
        // 真正在牌堆上显示的是 `FixedTagBar.kt` 的 `FixedTagChip`，形状是 `RoundedCornerShape(14.dp)`，
        // 与策略表 #4 的「chip 14dp」一致。护栏就此**改钉真组件**，别让"钉死件"的假绿继续存在。
        // r975：14dp 收进 `LqRadius.InnerBox`（逐位同值），钉子改守「chip 走这档令牌」；
        // 值 14dp 由 `LqShapes.innerBox` 钉住（与 r970 把 `#7C8698` 收进 `LqSurfaceTone.Stroke` 同款做法）。
        val bar = source("com/tabula/v3/ui/components/FixedTagBar.kt")
        assertTrue("牌堆标签 chip 保持 14dp 圆角", bar.contains("shape = RoundedCornerShape(LqRadius.InnerBox)"))
    }
}
