package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r867：**源码锚点元护栏** —— 防止 `substringAfter("...")` 在锚点消失后静默退化。
 *
 * 为什么需要它（今天踩了 4 次）：
 * `String.substringAfter(delimiter)` 找不到分隔符时**不报错**，默认返回**原字符串**。
 * 于是 `src.substringAfter("suspend fun foo()")` 在 `foo` 被改名/搬走后，会拿到**整份文件**，
 * 后续断言就变成"在整个文件里找某段代码" —— 该失败的会意外通过（假绿），该通过的也可能莫名变红
 * （r861 的 `PhoneOnlyGridHdrTest`、r862 的 `Ios27GlassMaterialTest`、r864 的两个都是这么红的）。
 *
 * 这条护栏不评价各测试的逻辑，只做一件事：把测试里**所有** `substringAfter("<字面量>")` 的锚点
 * 收集起来，逐个确认它仍存在于 `app/src/main/java` 的生产代码里。锚点没了就立刻红，
 * 逼着改代码的人同步护栏，而不是让护栏悄悄失效。
 *
 * 只检查长度 ≥ 8 的锚点：短串（如 `": "`）多半是运行时数据的分隔符，不属于源码锚点。
 */
class SourceAnchorSanityTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun testRoot(): File =
        listOf(File("src/test/java"), File("app/src/test/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到测试目录")

    @Test
    fun `substringAfter anchors still exist in production sources`() {
        val production = StringBuilder()
        sourceRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { production.append(it.readText()).append('\n') }
        val allSource = production.toString()

        // 匹配 substringAfter("<字面量>")，字面量里允许转义引号之外的任意字符
        val anchor = Regex("""substringAfter\("((?:[^"\\]|\\.){8,})"\)""")
        val missing = mutableListOf<String>()
        var scanned = 0

        testRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "SourceAnchorSanityTest.kt" }
            .forEach { file ->
                anchor.findAll(file.readText()).forEach { m ->
                    val literal = m.groupValues[1]
                    // 源码里不可能出现转义后的形态，比对时把常见转义还原
                    val plain = literal.replace("\\\"", "\"").replace("\\\\", "\\")
                    scanned += 1
                    if (!allSource.contains(plain)) {
                        missing += "${file.name}: substringAfter(\"$literal\")"
                    }
                }
            }

        // 反空转：正则若因写法变化失效，这条会先把护栏自己红掉，而不是永远绿。
        assertTrue(
            "只扫到 $scanned 个锚点 —— 扫描逻辑或正则失效了（当前基线是 10+ 处），元护栏不能空转",
            scanned >= 8
        )
        assertTrue(
            "这些护栏的锚点在源码里已经不存在了 —— substringAfter 会退化成「整份文件」，" +
                "断言随之变假绿或莫名变红。请同步改护栏：\n" + missing.joinToString("\n"),
            missing.isEmpty()
        )
    }
}
