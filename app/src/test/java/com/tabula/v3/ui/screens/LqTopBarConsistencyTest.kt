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
 * （r856：56dp 由「死高」改成「高度下限」，常规字号观感不变，字体放大时不再裁掉副标题。）
 * 之前每个页面各写一遍 —— 设置主页 56dp + 8dp + 左对齐，其余二级页 12dp 上下 padding
 * + 48dp 返回键 = 72dp 高、左右 16dp、标题居中；实测同一台设备上标题中心线相差 22px，
 * 从设置进二级页时标题横着跳一下。
 *
 * 这条测试防下一手 agent 在新页面里再手抄一遍 IconButton + Text 的顶栏。
 */
class LqTopBarConsistencyTest {

    private fun sourceRoot(): File =
        listOf("src/main/java", "app/src/main/java")
            .map(::File)
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun resolve(path: String): File? {
        val root = sourceRoot()
        val candidates = if (path.startsWith("com/")) {
            listOf(File(root, path), File(root, "com/tabula/v3/$path"))
        } else {
            listOf(File(root, "com/tabula/v3/$path"))
        }
        return candidates.firstOrNull { it.isFile }
    }

    private fun source(path: String): String =
        (resolve(path) ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")).readText()

    /**
     * r851（P1-02 大文件拆分）：共享构件搬去同包 `SettingsComponents.kt` 后，一个页面的内容
     * 可能分散在多个文件。拼接后再断言，语义仍是「这段内容必须存在」，不再绑定具体文件。
     */
    private fun mergedSource(vararg paths: String): String {
        val parts = paths.mapNotNull { resolve(it)?.readText() }
        if (parts.isEmpty()) throw AssertionError("找不到 ${paths.joinToString()}，测试需在 app 模块目录下运行")
        return parts.joinToString("\n")
    }

    @Test
    fun `top bar component keeps unified geometry`() {
        val s = source("ui/components/LqTopBar.kt")
        // r856（P2-05）：从死高 56dp 改成 **高度下限** 56dp —— 字体 2.0 时双行（标题 + 副标题）
        // 会被死高裁成一条缝（回收站实测副标题只剩 17px）。常规字号下内容 < 56dp，高度不变，
        // 「统一 56dp」的观感口径仍然成立；放大字号时顶栏自己长高，不再切字。
        assertTrue("顶栏行高下限必须是 56dp", s.contains(".heightIn(min = 56.dp)"))
        assertTrue("顶栏不能再写死 56dp 高度", !s.contains(".height(56.dp)"))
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
        val s = mergedSource(
            "ui/screens/SettingsScreen.kt",
            "ui/screens/SettingsComponents.kt",
            // r852：振动与声音、显示设置已各自独立成文件，仍属「设置页与它的二级页」这一族。
            "ui/screens/VibrationSoundScreen.kt",
            "ui/screens/DisplaySettingsScreen.kt",
            // r854：标签收纳、提醒设置也搬出去了。
            "ui/screens/TagOrganizeScreen.kt",
            "ui/screens/ReminderSettingsScreen.kt"
        )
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
