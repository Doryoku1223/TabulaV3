package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r400 护栏：确认框全 App 只有一个实现 —— `LqConfirmDialog`。
 *
 * r399 真机浅+深目视发现同一件事有**两套视觉体系**：回收站「清空 / 彻底删除」用居中标题 +
 * 两个等宽胶囊按钮，相册「删除图片」用 Material `AlertDialog`（左对齐 + 右上角文字按钮）。
 * 按钮位置、尺寸、字重全不一样 ⇒ 违反「全 App 各处必须统一」。
 *
 * 现在全部收敛到 `components/LqConfirmDialog.kt`。以后有人再 new 一个 `AlertDialog` 当确认框，
 * 这条测试会立刻红灯。按锚点句匹配、不按行号（行号每次改动都会漂）。
 *
 * r758：最后三处也收进来了，**例外名单清空**——
 * - `MainActivity` 的「删除原位置的照片」：标题图标走 `icon` 槽、橙色警示块走 `content` 槽；
 * - `NasSyncScreen` 的「逐项过目并放行」：勾选列表走 `content` 槽 + `confirmEnabled`；
 * - `DuplicateListScreen` 的「全部重置」：纯确认型，直接换。
 * 收进时给组件扩了 3 个槽，于是**全库零 `AlertDialog`**，下面的全局扫描把回潮一网打尽。
 */
class LqConfirmDialogOnlyTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun countOf(s: String, needle: String): Int {
        var i = 0
        var n = 0
        while (true) {
            val k = s.indexOf(needle, i)
            if (k < 0) return n
            n++
            i = k + needle.length
        }
    }

    @Test
    fun `no material AlertDialog anywhere in the app`() {
        // r758：三处已知例外收进 LqConfirmDialog 后，这条从「局部断言」升级为全库扫描。
        val offenders = mutableListOf<String>()
        sourceRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { f ->
                if (f.readText().contains("AlertDialog(")) offenders.add(f.name)
            }
        assertTrue(
            "全 App 确认/警示框只能走 components/LqConfirmDialog（r400 + r758）；违例：" +
                offenders.joinToString("、"),
            offenders.isEmpty()
        )
    }

    @Test
    fun `r758 three remaining dialogs use the shared dialog`() {
        assertEquals(
            "原图删除警示框必须走 LqConfirmDialog（标题图标 / 警示块分别走 icon / content 槽）",
            1,
            countOf(source("com/tabula/v3/MainActivity.kt"), "LqConfirmDialog(")
        )
        assertEquals(
            "NAS 逐项放行弹窗必须走 LqConfirmDialog（勾选列表走 content 槽）",
            1,
            countOf(source("com/liangqing/photos/ui/NasSyncScreen.kt"), "LqConfirmDialog(")
        )
        assertEquals(
            "重复清单「全部重置」必须走 LqConfirmDialog",
            1,
            countOf(source("com/tabula/v3/ui/screens/DuplicateListScreen.kt"), "LqConfirmDialog(")
        )
    }

    @Test
    fun `confirm dialog lives in components and keeps its single definition`() {
        val s = source("com/tabula/v3/ui/components/LqConfirmDialog.kt")
        assertTrue(
            "LqConfirmDialog.kt 里必须定义 fun LqConfirmDialog( —— 这是全 App 确认框的唯一入口",
            s.contains("fun LqConfirmDialog(")
        )
        // 旧名字不许复活：否则又会出现第二份实现
        assertTrue(
            "TabulaDialog 已并入 LqConfirmDialog（r400），不要再定义同名函数",
            !s.contains("fun TabulaDialog(")
        )
    }

    @Test
    fun `recycle bin confirmations all use the shared dialog`() {
        val s = source("com/tabula/v3/ui/screens/RecycleBinScreen.kt")
        assertTrue(
            "RecycleBinScreen 里不应再有 fun TabulaDialog( —— 实现已搬到 components/LqConfirmDialog.kt",
            !s.contains("fun TabulaDialog(")
        )
        assertEquals(
            "回收站三个确认入口（清空 / 单张彻底删除 / 批量彻底删除）必须全部走 LqConfirmDialog",
            3,
            countOf(s, "LqConfirmDialog(")
        )
    }

    @Test
    fun `album confirmations all use the shared dialog`() {
        val s = source("com/tabula/v3/ui/screens/AlbumViewScreen.kt")
        assertTrue(
            "AlbumViewScreen 里不应再出现 Material AlertDialog —— 删除图片 / 隐藏相册已改用 LqConfirmDialog",
            !s.contains("material3.AlertDialog")
        )
        assertEquals(
            "相册侧两个确认框（删除图片 / 隐藏相册）必须走 LqConfirmDialog",
            2,
            countOf(s, "LqConfirmDialog(")
        )
    }

    @Test
    fun `cleanup scope reset confirmation uses the shared dialog`() {
        val s = source("com/tabula/v3/ui/components/AlbumCleanupScopePage.kt")
        assertTrue(
            "整理范围页的「重新整理」确认不应再用 AlertDialog",
            !s.contains("AlertDialog(")
        )
        assertEquals(
            "整理范围页的重新整理确认必须走 LqConfirmDialog",
            1,
            countOf(s, "LqConfirmDialog(")
        )
    }

    @Test
    fun `quarantine confirmations all use the shared dialog`() {
        // r507（P1-4 验收轮发现归一漏网）：r358 的「永久删除确认」与「手机上也恢复吗」
        // 两处 AlertDialog 漏在 r400 归一之外，已补归一；本测试防止再长出来。
        val s = source("com/liangqing/photos/ui/QuarantineScreen.kt")
        assertTrue(
            "QuarantineScreen 里不应再出现 Material AlertDialog —— 永久删除确认 / 恢复提示已改用 LqConfirmDialog",
            !s.contains("AlertDialog(")
        )
        assertEquals(
            "隔离区两个弹窗（永久删除确认 / 手机也恢复提示）必须走 LqConfirmDialog",
            2,
            countOf(s, "LqConfirmDialog(")
        )
    }
}
