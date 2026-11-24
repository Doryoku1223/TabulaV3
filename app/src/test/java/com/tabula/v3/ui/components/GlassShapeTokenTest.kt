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
        listOf(
            "com/tabula/v3/ui/components/SwipeableViewerOverlay.kt",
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
    fun `chips stay as pills and are not re-shaped`() {
        // 附录：策略表 #4 记的是「chip 14dp」，但代码里 AlbumChips 早已是 CircleShape（胶囊）。
        // 用户拍板「保留当前观感」⇒ 保持 CircleShape，不许为了凑 14dp 把它改成圆角矩形。
        val chip = source("com/tabula/v3/ui/components/AlbumChips.kt")
        assertTrue("chip 保持胶囊观感", chip.contains("clip(CircleShape)"))
    }
}
