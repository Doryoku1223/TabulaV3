package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r601 护栏：二级页顶栏只走 `LqTopBar`，不再各写一套。
 *
 * 用户 2026-11-18 拍板（选项 A）：顶栏统一成 **56dp 高 / 左右 12dp / 标题居中**。
 * 之前每个页面各写一遍 —— 设置主页 56dp + 8dp + 左对齐，其余二级页 12dp 上下 padding
 * + 48dp 返回键 = 72dp 高、左右 16dp、标题居中；实测同一台设备上标题中心线相差 22px，
 * 从设置进二级页时标题横着跳一下。
 *
 * 这条测试防下一手 agent 在新页面里再手抄一遍 IconButton + Text 的顶栏。
 */
class LqTopBarConsistencyTest {

    private fun source(path: String): String {
        val roots = listOf("src/main/java", "app/src/main/java")
            .firstOrNull { File(it).isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")
        val candidates = if (path.startsWith("com/")) {
            listOf(File(roots, path), File(roots, "com/tabula/v3/$path"))
        } else {
            listOf(File(roots, "com/tabula/v3/$path"))
        }
        val f = candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }

    @Test
    fun `top bar component keeps unified geometry`() {
        val s = source("ui/components/LqTopBar.kt")
        assertTrue("顶栏行高必须是 56dp", s.contains(".height(56.dp)"))
        assertTrue("顶栏左右内边距必须是 12dp", s.contains(".padding(horizontal = 12.dp)"))
        assertTrue("标题默认必须居中", s.contains("Alignment.Center"))
        assertTrue("返回图标必须是 24dp（触摸区 44dp 另算）", s.contains("Modifier.size(24.dp)"))
    }

    @Test
    fun `second level pages no longer hand roll arrow back top bars`() {
        val pages = listOf(
            "ui/screens/StatisticsScreen.kt",
            "ui/screens/OcrIndexScreen.kt",
            "ui/screens/AboutScreen.kt",
            "ui/screens/SupportScreen.kt",
            "ui/screens/TutorialScreen.kt",
            "ui/screens/PrivacyPolicyScreen.kt",
            "ui/screens/AlbumTagManagementScreen.kt",
            "ui/screens/TopLargeFilesScreen.kt",
            "ui/screens/OtherAlbumsScreen.kt",
            "ui/screens/DuplicateListScreen.kt",
            "ui/screens/RecycleBinScreen.kt"
        )
        pages.forEach { page ->
            val s = source(page)
            assertTrue("$page 应该用 LqTopBar 而不是自写顶栏", s.contains("LqTopBar("))
            assertTrue(
                "$page 里还有手写的 ArrowBack（顶栏没走 LqTopBar？）",
                !s.contains("Icons.AutoMirrored.Outlined.ArrowBack")
            )
        }
    }

    @Test
    fun `r754 nas pages also use the shared top bar`() {
        val pages = listOf(
            "com/liangqing/photos/ui/NasHistoryScreen.kt",
            "com/liangqing/photos/ui/NasSyncScreen.kt",
            "com/tabula/v3/ui/components/AlbumCleanupScopePage.kt"
        )
        pages.forEach { page ->
            val s = source(page)
            assertTrue("$page 观感统一后应走 LqTopBar", s.contains("LqTopBar("))
            assertFalse(
                "$page 不应再手写 ArrowBack",
                s.contains("Icons.AutoMirrored.Outlined.ArrowBack")
            )
        }
    }

    @Test
    fun `settings page and its four sub pages all use the shared top bar`() {
        val s = source("ui/screens/SettingsScreen.kt")
        // 主页 + 振动与声音 + 显示设置 + 标签收纳 + 提醒设置
        val count = Regex("LqTopBar\\(").findAll(s).count()
        assertEquals("设置主页与 4 个二级页都应调用 LqTopBar（现在是 $count 处）", 5, count)
        assertTrue(
            "设置页里还有手写的 ArrowBack（顶栏没走 LqTopBar？）",
            !s.contains("Icons.AutoMirrored.Outlined.ArrowBack")
        )
    }

    @Test
    fun `dense top bars keep left alignment instead of colliding`() {
        // 回收站右侧常驻「宫格切换 + ⋮ + 清空」，居中会撞车 —— 允许 START，但必须显式写出来。
        val s = source("ui/screens/RecycleBinScreen.kt")
        assertTrue(
            "回收站顶栏右侧控件密集，必须显式用 START 对齐并写清原因",
            s.contains("titleAlignment = LqTopBarTitleAlignment.START")
        )
    }
}
