package com.tabula.v3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

// task: P1-3a i18n 资源护栏
//
// 守的是什么：
// 1. 文件级：values/strings*.xml 与 values-en/strings*.xml 必须成对出现（新增/删除文件不能只落一边）。
// 2. 键级：同一个文件名下，中英两份的 <string name> 集合必须相等；缺键/多键要在失败信息里点名。
// 3. 占位符级：同一个键下，中英 value 抽取出的格式化占位符多重集必须相等。
//    `%1$s` 写成 `%s`、`%1$d` 漏掉、`%1$d` 被调换成 `%2$d` 都会在这里被抓住。
// 4. plurals / string-array：只比对「名字集合」，不比对内容（见「plurals 与 string-array 的名字集合必须相等」用例的注释）。
//
// 不依赖 Android 运行时：直接按文件路径读 XML，用 JDK 的 DOM 解析，因此纯 JVM 单测即可，
// 不需要 Robolectric / 不需要 Resources。

class I18nResourceParityTest {

    /** values 目录（默认语言，中文）。 */
    private val zhDirName = "values"

    /** 英文目录。 */
    private val enDirName = "values-en"

    private val stringFilePattern = Regex("^strings.*\\.xml")

    /**
     * Android 格式化占位符：%(位置$)?(标志)(宽度)(.精度)(转换符)
     * 例：%1$s、%2$d、%s、%d、%.2f、%1$02d
     */
    private val placeholderPattern =
        Regex("%(?:([0-9]+)\\$)?([-+#0,(<]*)([0-9]*)(?:\\.([0-9]+))?([a-zA-Z%])")

    // ---------------------------------------------------------------- 用例

    @Test
    fun `中英 strings 文件必须成对存在`() {
        val res = requireResDir()
        val zh = stringFiles(File(res, zhDirName))
        val en = stringFiles(File(res, enDirName))

        val onlyZh = (zh.keys - en.keys).sorted()
        val onlyEn = (en.keys - zh.keys).sorted()

        assertTrue(
            "仅存在于 $zhDirName 的文件：$onlyZh\n仅存在于 $enDirName 的文件：$onlyEn\n" +
                "新增/删除 strings 文件时必须中英同时落地，否则英文环境会直接回落中文。",
            onlyZh.isEmpty() && onlyEn.isEmpty()
        )
    }

    /**
     * 逐文件比对键集合。失败信息里给出具体键名（分别列出只在中 / 只在英的键），
     * 而不是只说「集合不同」——1800 条迁移时人肉 diff 靠这句话。
     */
    @Test
    fun `每个 strings 文件的中英键集合必须相等`() {
        val res = requireResDir()
        var comparedFiles = 0
        var comparedKeys = 0
        val problems = mutableListOf<String>()

        for ((name, zhFile) in stringFiles(File(res, zhDirName)).toSortedMap()) {
            val enFile = File(res, "$enDirName/$name")

            // English file missing entirely is reported by the file-parity test; skip here to
            // avoid a duplicate (and confusing) failure.
            if (!enFile.exists()) continue

            val zhStrings = parseStrings(zhFile)
            val enStrings = parseStrings(enFile)
            comparedFiles++
            comparedKeys += zhStrings.size

            // translatable="false" 的键（纯品牌名、格式模板等）允许只存在于默认语言池，
            // Android lint 的 MissingTranslation 也忽略它们。
            val requiredInEn = zhStrings.filterValues { it.translatable }.keys
            val onlyZh = (requiredInEn - enStrings.keys).sorted()
            val onlyEn = (enStrings.keys - zhStrings.keys)
                .filter { enStrings.getValue(it).translatable }
                .sorted()

            if (onlyZh.isNotEmpty() || onlyEn.isNotEmpty()) {
                problems += buildString {
                    append("  [$name]")
                    if (onlyZh.isNotEmpty()) append("\n    只在中文字典里（英文缺失）：$onlyZh")
                    if (onlyEn.isNotEmpty()) append("\n    只在英文字典里（中文缺失）：$onlyEn")
                    if (onlyZh.isNotEmpty()) {
                        append("\n    提示：若确实不需要翻译，请在中文字典里给这些键加 translatable=\"false\"")
                    }
                }
            }
        }

        assertTrue("没有比到任何 strings 文件，护栏形同虚设（res=$res）", comparedFiles > 0)
        assertTrue(
            "键集合不一致，共 ${problems.size} 个文件：\n" + problems.joinToString("\n"),
            problems.isEmpty()
        )
        println("[i18n] 键集合比对通过：$comparedFiles 个文件 / $comparedKeys 个键")
    }

    /**
     * 逐文件、逐键比对占位符多重集。
     * 失败信息包含：文件名、键名、中英原文、中英各自的占位符列表。
     */
    @Test
    fun `每个键的中英占位符多重集必须相等`() {
        val res = requireResDir()
        var comparedKeys = 0
        val problems = mutableListOf<String>()

        for ((name, zhFile) in stringFiles(File(res, zhDirName)).toSortedMap()) {
            val enFile = File(res, "$enDirName/$name")
            if (!enFile.exists()) continue

            val zhStrings = parseStrings(zhFile)
            val enStrings = parseStrings(enFile)

            for (key in (zhStrings.keys intersect enStrings.keys).sorted()) {
                comparedKeys++
                val zhValue = zhStrings.getValue(key).value
                val enValue = enStrings.getValue(key).value
                val zhPlaceholders = placeholdersOf(zhValue)
                val enPlaceholders = placeholdersOf(enValue)

                if (zhPlaceholders != enPlaceholders) {
                    problems += buildString {
                        append("  [$name] :: $key")
                        append("\n    中：$zhValue")
                        append("\n    英：$enValue")
                        append("\n    中占位符：$zhPlaceholders")
                        append("\n    英占位符：$enPlaceholders")
                        if (zhPlaceholders.size != enPlaceholders.size) {
                            append("\n    原因：占位符数量不同（英文运行时会崩或字面量泄漏）")
                        } else {
                            append("\n    原因：占位符不一致（顺序/类型/编号被改写，String.format 会抛异常或错位）")
                        }
                    }
                }
            }
        }

        assertTrue("没有比到任何键，护栏形同虚设（res=$res）", comparedKeys > 0)
        assertTrue(
            "占位符不一致，共 ${problems.size} 处：\n" + problems.joinToString("\n"),
            problems.isEmpty()
        )
        println("[i18n] 占位符比对通过：$comparedKeys 个键")
    }

    /**
     * plurals / string-array 单独处理，只比名字集合。
     *
     * 为什么只比名字：这两类资源的「条目」自身没有跨语言的统一标识（plurals 用 quantity，
     * array 用下标），逐条比对文本/占位符属于另一套规则，超出 P1-3a 的范围。
     * 但「英文整段漏掉一个 plurals/string-array」是低成本就能守住的高危错误，所以比名字。
     *
     * 当前仓库基线里这两类资源数量为 0，本用例处于「空转但一旦出现就生效」的状态。
     */
    @Test
    fun `plurals 与 string-array 的名字集合必须相等`() {
        val res = requireResDir()

        for ((name, zhFile) in stringFiles(File(res, zhDirName)).toSortedMap()) {
            val enFile = File(res, "$enDirName/$name")
            if (!enFile.exists()) continue

            val zhGroups = parseNonStringGroups(zhFile)
            val enGroups = parseNonStringGroups(enFile)
            for (tag in listOf("plurals", "string-array", "integer-array")) {
                val zhNames = zhGroups[tag].orEmpty().toSortedSet()
                val enNames = enGroups[tag].orEmpty().toSortedSet()
                assertEquals(
                    "[$name] <$tag> 名字集合不一致（内容比对本护栏不覆盖，仅守名字）",
                    zhNames,
                    enNames
                )
            }
        }
    }

    // ---------------------------------------------------------------- 资源定位

    /**
     * 找到 res 目录。找不到时用 assumeTrue 跳过，并打印试过的路径——
     * 「目录结构变了」不该表现为一条红测试，但也不能悄悄变绿。
     */
    private fun requireResDir(): File {
        val tried = mutableListOf<File>()
        // 从工作目录逐级向上找 app/src/main/res（覆盖在仓库根 / 在 app / 在 IDE 模块目录下运行）
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "app/src/main/res")
            tried += candidate
            if (candidate.isDirectory) return candidate
            dir = dir.parentFile
        }
        // 再试几个与 user.dir 平级的候选（老 IDE 配置、Gradle 从子目录启动）
        val cwd = File(System.getProperty("user.dir") ?: ".")
        for (candidate in listOf(
            File(cwd, "src/main/res"),
            File(cwd, "../app/src/main/res"),
            File(cwd, "../../app/src/main/res")
        )) {
            tried += candidate.absoluteFile
            if (candidate.isDirectory) return candidate.absoluteFile
        }

        assumeTrue(
            "找不到 Android res 目录，i18n 护栏本次跳过。已尝试：\n" +
                tried.joinToString("\n") { "  - ${it.absolutePath}" },
            false
        )
        error("unreachable: assumeTrue 已跳过")
    }

    /** values 目录下的 strings*.xml，按文件名 -> File 映射。 */
    private fun stringFiles(valuesDir: File): Map<String, File> {
        if (!valuesDir.isDirectory) return emptyMap()
        val files = valuesDir.listFiles() ?: return emptyMap()
        return files
            .filter { it.isFile && stringFilePattern.matches(it.name) }
            .associateBy { it.name }
    }

    // ---------------------------------------------------------------- XML 解析

    private data class StringEntry(val value: String, val translatable: Boolean)

    private fun newBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        // 资源文件不含 DTD；显式关掉外部实体解析，避免被当成 XXE 入口（纯本地文件，防御性设置）
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }

    /** 解析 <string>，key -> (文本, 是否可翻译)。CDATA / &amp; 之类的转义由 DOM 自动还原。 */
    private fun parseStrings(file: File): Map<String, StringEntry> {
        val root = newBuilder().newDocumentBuilder().parse(file).documentElement
        val out = LinkedHashMap<String, StringEntry>()
        val nodes = root.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val key = el.getAttribute("name")
            if (key.isEmpty()) continue
            // textContent 会把 CDATA 段和内联标签（<b>…</b>）的文字一并拼起来
            val value = el.textContent ?: ""
            val translatable = el.getAttribute("translatable").let { it.isEmpty() || it == "true" }
            out[key] = StringEntry(value, translatable)
        }
        return out
    }

    /** 解析 plurals / string-array / integer-array 的名字，tag -> [name]。 */
    private fun parseNonStringGroups(file: File): Map<String, List<String>> {
        val root = newBuilder().newDocumentBuilder().parse(file).documentElement
        val out = mutableMapOf<String, MutableList<String>>()
        for (tag in listOf("plurals", "string-array", "integer-array")) {
            val nodes = root.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val name = (nodes.item(i) as Element).getAttribute("name")
                if (name.isNotEmpty()) out.getOrPut(tag) { mutableListOf() } += name
            }
        }
        return out
    }

    // ---------------------------------------------------------------- 占位符

    /**
     * 抽取一条 string 里的格式化占位符，返回**排序后的多重集**（保留重复项）。
     * `%%` 是转义出来的字面百分号，不参与比较；同时抽取时会保留 `%1$02d` 的完整写法，
     * 所以「宽度/精度被改写」也会被发现。
     */
    private fun placeholdersOf(value: String): List<String> =
        placeholderPattern.findAll(value)
            .filter { it.groupValues[5] != "%" }
            .map { it.value }
            .sorted()
            .toList()
}
