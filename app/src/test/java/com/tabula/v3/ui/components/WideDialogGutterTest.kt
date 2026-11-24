package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r800：**弹层**的宽屏口径。
 *
 * 为什么单开一份：r796 那条宽屏护栏是「枚举所有 `*Screen.kt`」，而弹层不是 `*Screen.kt` ——
 * `NasSyncScreen.kt` 里第二个容器（`FolderPickerDialog`，整页式弹窗）就整页铺到 720dp 上去了。
 * 更糟的是老护栏的判据是**文件级** `file.contains("wideSideGutter")`（那份文件的主页面确实调了），
 * 于是同文件里的弹窗被"顺带"算成已覆盖 —— 与 r799「护栏钉在死文件上」是同一类假安全感。
 *
 * 所以这里钉**函数体**：从锚点截到该函数第一个顶格 `}`，只在函数内部找判据。
 */
class WideDialogGutterTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun read(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /** 取函数的源码切片：从锚点（含 KDoc 之后的签名行）到该函数第一个顶格右花括号。 */
    private fun bodyOf(src: String, anchor: String, where: String): String {
        val start = src.indexOf(anchor)
        assertTrue("$where 里找不到锚点 '$anchor'（函数改名了？护栏要跟着改，别让它悄悄失效）", start >= 0)
        val end = src.indexOf("\n}\n", start)
        return if (end < 0) src.substring(start) else src.substring(start, end)
    }

    /** 同一个符号在仓库里至少出现两次 = 有定义也有调用（防 r799 那种「钉了零引用死件」）。 */
    private fun usageCount(path: String, symbol: String): Int =
        Regex(Regex.escape(symbol)).findAll(read(path)).count()

    /**
     * 整页式弹窗（`Dialog` + `usePlatformDefaultWidth = false` + `fillMaxSize`）自己就是"一页"，
     * 必须像页面一样补白；它们的 top bar 仍贴边（所以补白只加在内容上，不加在整页 Column 上）。
     */
    @Test
    fun `full page dialogs add the wide gutter inside their own body`() {
        val dialogs = mapOf(
            // NAS 同步 → 备份范围：文件夹勾选列表
            ("com/liangqing/photos/ui/NasSyncScreen.kt" to "private fun FolderPickerDialog(") to "FolderPickerDialog",
            // 重复对比 → 已处理记录
            ("com/tabula/v3/ui/screens/DuplicateListScreen.kt" to "private fun HandledRecordsDialog(") to "HandledRecordsDialog",
        )
        dialogs.forEach { (anchor, name) ->
            val (path, sig) = anchor
            val body = bodyOf(read(path), sig, path)
            assertTrue(
                "$name 是整页式弹窗，720dp 上内容会铺满整宽 —— 函数体里要加 LqResponsive.wideSideGutter()",
                body.contains("wideSideGutter")
            )
            assertTrue(
                "$name 只有定义、没有调用点（护栏钉在死代码上了）",
                usageCount(path, "$name(") >= 2
            )
        }
    }

    /**
     * 卡片式弹窗（`usePlatformDefaultWidth = false` 且自己 `fillMaxWidth`）：宽屏必须收最大宽，
     * 否则 720 − 24×2 = 672dp 的输入框横跨平板。
     */
    @Test
    fun `card dialogs cap their width on wide screens`() {
        val path = "com/tabula/v3/ui/components/AlbumDialogs.kt"
        val body = bodyOf(read(path), "fun AlbumEditDialog(", path)
        assertTrue(
            "AlbumEditDialog 要按 dialogCardMaxWidth() 收最大宽（先 widthIn 再 fillMaxWidth）",
            body.contains("LqResponsive.dialogCardMaxWidth()")
        )
        assertTrue(
            "顺序错了等于没生效：必须 widthIn 紧跟 fillMaxWidth（r784 反着写过一次）",
            body.contains(
                ".widthIn(max = LqResponsive.dialogCardMaxWidth())\n" +
                    "                    .fillMaxWidth()"
            )
        )
        // 三个调用点都还在（牌堆两处 + 图集内一处）
        assertTrue(
            "AlbumEditDialog 的调用点少于 3 处（弹层被摘掉了？）",
            countInRepo("AlbumEditDialog(") >= 4
        )
    }

    /** 全仓库计数（定义 + 调用），用来防「护栏钉在死代码上」。 */
    private fun countInRepo(symbol: String): Int =
        sourceRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sumOf { f -> Regex(Regex.escape(symbol)).findAll(f.readText()).count() }

    /** 令牌本体：宽屏才有值，其余返回 Infinity（不许在手机尺寸上改变观感）。 */
    @Test
    fun `dialog card token only caps on expanded`() {
        val src = read("com/tabula/v3/ui/components/LqResponsive.kt")
        assertTrue("没有 dialogCardMaxWidth 令牌", src.contains("fun dialogCardMaxWidth()"))
        assertTrue(
            "dialogCardMaxWidth 必须在非宽屏返回 Dp.Infinity",
            src.contains("if (widthClass() == LqWidthClass.EXPANDED) dialogWidth() else Dp.Infinity")
        )
    }
}
