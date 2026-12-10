package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r958 护栏：**输入框只许有明确语义的那几个实现**。
 *
 * ## 这条测试守的是什么
 *
 * r958 把全 App 的输入框审计了一遍（21 处），结论是**四种语义、只能合两种**：
 *
 * | 语义 | 唯一实现 | 处数 |
 * |---|---|---|
 * | 清单页搜索行（放大镜 + 单行框） | `components/LqSearchRow` | 2（`AlbumTopBarArea` / `CollectionScreen`） |
 * | 表单字段（浮动标签 + 单行 + 全宽） | `components/LqFormField` | 6（`NasSyncScreen` 连接设置） |
 * | 搜索页顶栏胶囊（38dp + `ImeAction.Search` + 清除键） | `PhotoSearchScreen.SearchTopBar`，就地实现 | 1 |
 * | 设置页灰底搜索框（`fillStrong` + 1dp 描边，r596 为解决浅色看不见） | `SettingsScreen.SettingsSearchField`，就地实现 | 1 |
 * | 相册命名弹窗的居中输入（垫在玻璃标签预览下） | `AlbumDialogs`，就地实现 | 1 |
 *
 * 后三种**不是重复**，是各自页面上的设计决定（理由写在 `LqSearchRow` 的 KDoc 里）。
 * 所以护栏不要求"只剩一个输入框"，而是：
 *
 * 1. Material `OutlinedTextField` 只许在这两个组件文件里出现 —— 页面里再写一个就是回潮；
 * 2. 两个组件各自的调用点数量钉死 —— 少一个说明有人又抄了一份；
 * 3. 老名字 `AlbumSearchRow` 不许复活 —— 否则又是两份实现并存的开始。
 *
 * 按锚点句匹配、不按行号（行号每次改动都会漂）。
 */
class InputFieldOnlyTest {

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

    /** 唯一允许直接写 `OutlinedTextField(` 的两个组件文件。 */
    private val allowed = setOf("LqSearchRow.kt", "LqFormField.kt")

    @Test
    fun `outlined text field only lives in the two shared components`() {
        val offenders = mutableListOf<String>()
        sourceRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { f ->
                if (f.name in allowed) return@forEach
                // 注释里提到 "OutlinedTextField 的边框…" 不算实现，只认带左括号的调用。
                if (f.readText().contains("OutlinedTextField(")) offenders.add(f.name)
            }
        assertTrue(
            "页面里的 `OutlinedTextField(` 必须走 components/LqSearchRow 或 components/LqFormField" +
                "（r958 审计：只有这两类是同一个角色）；违例：" + offenders.joinToString("、"),
            offenders.isEmpty()
        )
    }

    @Test
    fun `search row is used by both album list pages`() {
        assertEquals(
            "相册清单页顶栏的搜索行必须走 LqSearchRow",
            1,
            countOf(source("com/tabula/v3/ui/screens/AlbumTopBarArea.kt"), "LqSearchRow(")
        )
        assertEquals(
            "四清单页的搜索行必须走 LqSearchRow",
            1,
            countOf(source("com/liangqing/photos/ui/CollectionScreen.kt"), "LqSearchRow(")
        )
        assertTrue(
            "AlbumSearchRow 已并入 components/LqSearchRow（r958），不要再定义同名函数",
            !source("com/tabula/v3/ui/screens/AlbumTopBarArea.kt").contains("fun AlbumSearchRow(")
        )
    }

    @Test
    fun `nas connection form has six shared form fields`() {
        // 6 = 地址 / 用户名 / 口令 / 共享名 / 照片目录 / 隔离区目录。
        assertEquals(
            "NAS 连接设置页的 6 个字段必须全部走 LqFormField（含口令那处的显隐开关）",
            6,
            countOf(source("com/liangqing/photos/ui/NasSyncScreen.kt"), "LqFormField(")
        )
    }

    @Test
    fun `the three deliberate single-page inputs stay in place`() {
        // 不是重复、是设计决定：断言它们仍在原处，防止后来者"顺手也合并了"。
        assertEquals(
            "搜索页顶栏胶囊是独立设计（38dp 胶囊 + ImeAction.Search），不要并进通用输入框",
            1,
            countOf(source("com/tabula/v3/ui/screens/PhotoSearchScreen.kt"), "BasicTextField(")
        )
        assertEquals(
            "设置页搜索框的灰底 + 描边是 r596 为解决「浅色看不见」定的，保持就地实现",
            1,
            countOf(source("com/tabula/v3/ui/screens/SettingsScreen.kt"), "BasicTextField(")
        )
        assertEquals(
            "相册命名弹窗的居中输入是那一处的设计决定，保持就地实现",
            1,
            countOf(source("com/tabula/v3/ui/components/AlbumDialogs.kt"), "BasicTextField(")
        )
    }
}
