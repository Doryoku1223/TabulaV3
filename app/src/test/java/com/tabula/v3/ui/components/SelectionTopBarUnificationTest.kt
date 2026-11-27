package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r750：四处选择态顶栏统一走 [LqSelectionTopBar]。
 *
 * 收口前四清单页 / NAS 重复组 / 相册详情 / 回收站各写一遍 Row + Close + 计数 + 全选，
 * r307/r374 那种「只改一处、别处不跟」的漂移就是这么来的。
 * 这轮只合实现、保留各自观感参数（字号 / 图标 / 居中），不改任何一页的视觉。
 */
class SelectionTopBarUnificationTest {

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
    fun `all four selection bars use the shared component`() {
        listOf(
            "com/liangqing/photos/ui/CollectionScreen.kt",
            "com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt",
            // r903：LqSelectionTopBar 的锚点随实现搬到 AlbumTopBarArea.kt
            "com/tabula/v3/ui/screens/AlbumTopBarArea.kt",
        ).forEach { path ->
            assertTrue("$path 必须调用 LqSelectionTopBar", source(path).contains("LqSelectionTopBar("))
        }
    }

    @Test
    fun `shared bar keeps the pinned visual variants`() {
        val bar = source("com/tabula/v3/ui/components/LqSelectionTopBar.kt")
        assertTrue("四清单基准：56dp + PageInsets 横距", bar.contains(".height(56.dp)") && bar.contains("PageInsets.TOP_BAR_HORIZONTAL"))
        assertTrue("r374 拍板的 Close 偏移是默认口径", bar.contains("closeIconOffset: Dp = PageInsets.CLOSE_OFFSET"))
        assertTrue("回收站仍需居中开关", bar.contains("centerCount: Boolean = false"))
        assertTrue("四清单/相册的全选仍是 TextButton 文字动作", bar.contains("TextButton(onClick = onToggleSelectAll)"))
    }

    @Test
    fun `page no longer builds the selection count text itself`() {
        // 只看顶栏区域（顶部 300 行），确认弹窗文案里的「已选 N 组」不算违规。
        val collectionTop = source("com/liangqing/photos/ui/CollectionScreen.kt")
            .lineSequence().take(400).joinToString("\n")
        val nasDupTop = source("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
            .lineSequence().take(300).joinToString("\n")
        assertFalse("顶栏不许再写死「已选 $ 项/组」",
            collectionTop.contains("\"已选 $") || nasDupTop.contains("\"已选 $"))
    }
}
