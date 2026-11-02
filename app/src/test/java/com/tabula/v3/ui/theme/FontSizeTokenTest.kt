package com.tabula.v3.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 字号必须走 [LqFont] 八档，不许在调用点写字面量。
 *
 * r107 之前全 App 有 24 种硬编码字号（11/11.5/12/12.5/13…），同一层级的文字在不同页面
 * 差半档是常态。这条测试是那次收敛的护栏：新页面写 `fontSize = 13.sp` 会直接红。
 *
 * 允许例外：`fontSize = 表达式.sp`（运行时算出来的，如 ModeToggle 透传参数）——
 * 它本来就不是"档位"，不该被 token 化。
 */
class FontSizeTokenTest {

    @Test
    fun `no hardcoded fontSize literals outside LqFont`() {
        val root = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
        assertTrue("找不到源码目录，测试需在 app 模块目录下运行", root != null)

        val offenders = mutableListOf<String>()
        val literal = Regex("""fontSize = \d+(\.\d+)?\.sp""")

        root!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filterNot { it.name == "FontSizes.kt" } // 八档的定义处，字面量只允许出现在这里
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    if (literal.containsMatchIn(line)) {
                        offenders += "${file.name}:${index + 1} ${line.trim()}"
                    }
                }
            }

        assertTrue(
            "字号请改用 LqFont 的八档（Micro/Caption/Body/Callout/Title/Headline/Display/Hero）；" +
                "确需新增档位先改 FontSizes.kt。\n" + offenders.joinToString("\n"),
            offenders.isEmpty()
        )
    }
}
