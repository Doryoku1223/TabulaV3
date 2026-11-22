package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r602 护栏：文档类页面（关于 / 支持开发者 / 隐私政策）走同一套版式 `LqDocPage`。
 *
 * 用户 2026-11-18 拍板（选项 A）：左右 20dp、正文 15sp·行高 24sp、小标题 17sp 半粗、章节 20dp、段落 14dp。
 * 改前三页各写一套（边距 20/24/24dp、正文 bodyMedium 与 22/24sp 行高混用、小标题 16sp 与 Bold 混用），
 * 翻页时不像同一个 App。
 */
class LqDocPageConsistencyTest {

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/com/tabula/v3/$path"),
                       File("app/src/main/java/com/tabula/v3/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }

    @Test
    fun `doc tokens keep one set of numbers`() {
        val s = source("ui/components/LqDocTokens.kt")
        assertTrue("左右边距必须 20dp", s.contains("val Horizontal = 20.dp"))
        assertTrue("正文行高必须 24sp（15sp × 1.6）", s.contains("val BodyLineHeight = 24.sp"))
        assertTrue("章节间距必须 20dp", s.contains("val SectionGap = 20.dp"))
        assertTrue("段落间距必须 14dp", s.contains("val ParagraphGap = 14.dp"))
    }

    @Test
    fun `doc pages use shared page container and styles`() {
        val pages = listOf(
            "ui/screens/AboutScreen.kt",
            "ui/screens/SupportScreen.kt",
            "ui/screens/PrivacyPolicyScreen.kt"
        )
        pages.forEach { page ->
            val s = source(page)
            assertTrue("$page 应该用 LqDocPage 而不是自写滚动 + 24dp 边距", s.contains("LqDocPage("))
            if (page == "ui/screens/AboutScreen.kt") {
                // r714（用户拍板：关于页精简+两端对齐）：正文改走 JustifiedNoteText
                // 两端对齐构件（style 与须知页同款纯 TextStyle）。小标题仍走 lqDocHeadingStyle。
                assertTrue(
                    "$page 的正文应走 JustifiedNoteText（两端对齐）",
                    s.contains("JustifiedNoteText(")
                )
                assertTrue(
                    "$page 的小标题仍应走 lqDocHeadingStyle()",
                    s.contains("lqDocHeadingStyle()")
                )
            } else {
                assertTrue("$page 的正文应走 lqDocBodyStyle()", s.contains("lqDocBodyStyle()"))
            }
            assertTrue(
                "$page 还在直接写 bodyMedium（正文样式没统一？）",
                !s.contains("style = MaterialTheme.typography.bodyMedium,")
            )
            assertTrue(
                "$page 还在直接写 titleMedium（小标题样式没统一？）",
                !s.contains("style = MaterialTheme.typography.titleMedium,")
            )
        }
    }
}
