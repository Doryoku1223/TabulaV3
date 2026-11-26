package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r872：**i18n 防回退护栏**。
 *
 * 背景：全 App 有 2700+ 处中文硬编码，一次迁不完（迁移计划见 `docs/I18N-PLAN.md`）。
 * 但如果只在"有空时迁"、不设闸，边迁边加回来是必然的 —— 这个测试就是那道闸：
 *
 * - 每个文件的中文字面量数量**不得超过** `docs/i18n-baseline.txt` 里的基线（只减不增）；
 * - 基线里没有的文件（新增文件）一旦含中文就红 —— 新代码应当直接用 `stringResource` / `getString`。
 *
 * 迁完一个文件后，用 `python tools/lq_i18n_baseline.py --write --file <路径>` 调小基线，
 * 让闸保持精确（否则改回中文也不会被发现）。
 *
 * 口径与脚本一致：只统计**字符串字面量**里的 CJK 字符（注释里的中文不算 —— 注释该写中文就写）。
 */
class I18nBaselineTest {

    /** 与本测试同源的正则：抓含 CJK 的字符串字面量。 */
    private val cjkLiteral = Regex("\"([^\"\\\\\\n]*[\\u4e00-\\u9fff][^\"\\\\\\n]*)\"")


    /**
     * 剥掉注释、保留字符串字面量 —— 与 `tools/lq_i18n_baseline.py` 的 `strip_comments` 同口径。
     *
     * 为什么必须剥：注释里也会出现引号中文（`// 叠一条"每侧至少 16dp"`），不剥就会被数成字面量，
     * 基线虚高（r876 实测修前 2696 / 修后 2093）。两边口径不一致时，测试会误报"某文件已下降"。
     */
    private fun stripComments(src: String): String {
        val out = StringBuilder(src.length)
        var i = 0
        var inStr = false
        var inBlock = false
        while (i < src.length) {
            val c = src[i]
            val nxt = if (i + 1 < src.length) src[i + 1] else '\u0000'
            if (inBlock) {
                if (c == '*' && nxt == '/') { inBlock = false; i += 2; continue }
                out.append(if (c == '\n') '\n' else ' ')
                i++
                continue
            }
            if (inStr) {
                out.append(c)
                if (c == '\\') {
                    if (i + 1 < src.length) out.append(nxt)
                    i += 2
                    continue
                }
                if (c == '"') inStr = false
                i++
                continue
            }
            if (c == '"') { inStr = true; out.append(c); i++; continue }
            if (c == '/' && nxt == '/') {
                while (i < src.length && src[i] != '\n') i++
                continue
            }
            if (c == '/' && nxt == '*') { inBlock = true; i += 2; continue }
            out.append(c)
            i++
        }
        return out.toString()
    }

    private fun root(vararg candidates: String): File =
        candidates.map { File(it) }.firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到目录 ${candidates.toList()}，测试需在 app 模块目录下运行")

    private fun loadBaseline(): Map<String, Int> {
        val f = listOf(File("../docs/i18n-baseline.txt"), File("docs/i18n-baseline.txt"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 docs/i18n-baseline.txt（基线文件被删了？）")
        return f.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                val parts = line.split(' ')
                if (parts.size == 2 && parts[1].toIntOrNull() != null) parts[0] to parts[1].toInt() else null
            }
            .toMap()
    }

    @Test
    fun `no file may exceed its i18n baseline`() {
        val main = root("src/main/java", "app/src/main/java")
        val baseline = loadBaseline()
        assertTrue("基线文件是空的，护栏会失去意义", baseline.isNotEmpty())

        val problems = mutableListOf<String>()
        var scanned = 0
        main.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val count = cjkLiteral.findAll(stripComments(file.readText())).count()
                scanned += 1
                val rel = file.relativeTo(main).path.replace("\\", "/")
                val allowed = baseline[rel]
                when {
                    allowed == null && count > 0 ->
                        problems += "新增文件含 $count 处中文字面量：$rel —— 请用 stringResource/getString，" +
                            "确属暂不迁移再用 --write --file 显式入基线"
                    allowed != null && count > allowed ->
                        problems += "$rel 的中文字面量从 $allowed 涨到 $count —— i18n 基线只减不增"
                    allowed != null && count < allowed ->
                        problems += "$rel 已降到 $count（基线还记 $allowed）—— 请运行 " +
                            "tools/lq_i18n_baseline.py --write --file $rel 让闸保持精确"
                }
            }

        assertTrue("扫描到的源文件太少（$scanned），目录定位可能错了", scanned > 100)
        assertTrue(
            "i18n 基线被突破：\n" + problems.joinToString("\n"),
            problems.isEmpty()
        )
    }
}
