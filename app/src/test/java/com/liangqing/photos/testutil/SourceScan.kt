package com.liangqing.photos.testutil

import java.io.File

/**
 * 源码护栏的**唯一**取源入口。
 *
 * 为什么要有这个文件：本仓库有大量「读源码 + 断言某段代码还在」的护栏。它们原先都写成
 * `source("com/.../某个具体文件.kt").contains("……")`。代码一旦被拆到新文件
 * （r912~r914 连续三轮把 NasSyncViewModel 拆成若干专属类），断言就红 ——
 * 红的原因不是逻辑错了，而是「那句话换了个文件」。三轮连红都是这个。
 *
 * 三种取源方式，按断言钉的是什么来选：
 *
 * | 用谁 | 钉什么 |
 * |---|---|
 * | [allAppSources] | 钉**行为**：「撤销必须同时失效原目录」「这个入口必须被调」「这种写法不许出现」。删掉那句话就红，搬到哪个文件都不红。 |
 * | [sourceOf] | 钉**这个文件独有的东西**：DAO 的 SQL 字面量、某个文件的行数/组织方式、某个类不得有某成员、KDoc 说明。全 app 扫会混进别的文件，语义反而变松。 |
 * | [funBodyOf] | 只钉**某个函数的函数体**（顺序、三写齐全、局部调用）。按签名全 app 定位、按花括号配平截取 ⇒ 函数搬家不误报，也不会像 `substringAfter("签名")` 那样在签名消失后静默退化成一整份文件（假绿）。 |
 */
object SourceScan {

    /** `app/src/main/java` 根目录（兼容从 app/ 或仓库根目录运行的两种工作目录）。 */
    fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    /**
     * 全 app 生产源码按路径排序拼成一个串。
     *
     * 排序是为了跨平台稳定：`walkTopDown` 的顺序依文件系统而定，若测试里有
     * `indexOf(a) < indexOf(b)` 这类断言，顺序不稳会变成随机红。
     */
    fun allAppSources(): String = sourceRoot().walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .sortedBy { it.path }
        .joinToString("\n") { it.readText() }

    /** 单个文件的全文。文件不存在直接失败 —— 不许静默退化成空串。 */
    fun sourceOf(relativePath: String): String {
        val f = File(sourceRoot(), relativePath)
        if (!f.isFile) throw AssertionError("找不到源文件 $relativePath")
        return f.readText()
    }

    /**
     * 在**全 app** 源码里定位 [signature]（如 `private fun cleanBacklog(`）的**块体**，
     * 返回从 `{` 到配平的 `}`（含两端）。
     *
     * 为什么不用 `source("某文件").substringAfter(签名)`：
     * ① 签名被搬到新文件 ⇒ 钉文件的版本直接红（r912~r914 的连红）；
     * ② 签名被改名 ⇒ `substringAfter` 找不到分隔符**不报错**，返回整份文件，
     *    后续断言变成「在整个文件里找」⇒ 假绿（`SourceAnchorSanityTest` 记的就是这个坑）。
     *
     * 同一个签名可能同时存在「宿主里的一行转调」和「专属类里的真实现」
     * （如 `restoreQuarantinedEntries`）。转调没有块体，会被下面的
     * [nextMemberStart] 判据跳过；真有多个块体时取最长的那个（实现在哪个体量最大）。
     *
     * 局限：函数若改成**表达式体**（`fun f() = …`）且没有花括号，这里拿不到块体，
     * 会明确抛错逼人同步护栏 —— 响亮失败，好过静默变松。
     */
    fun funBodyOf(signature: String): String {
        val src = allAppSources()
        var best: String? = null
        var from = 0
        while (true) {
            val at = src.indexOf(signature, from)
            if (at < 0) break
            from = at + 1
            val after = at + signature.length
            val open = firstCodeBrace(src, after)
            if (open < 0) continue
            // 签名之后、第一个 "{" 之前又出现了新的成员声明 ⇒ 这是表达式体/抽象声明，没有块体。
            val nextMember = nextMemberStart(src, after)
            if (nextMember in 0 until open) continue
            val body = braceMatched(src, open)
            val prev = best
            if (prev == null || body.length > prev.length) best = body
        }
        return best ?: throw AssertionError(
            "在 app/src/main 里找不到 `$signature` 的块体实现（签名被改名/搬走，或改成了表达式体）。" +
                "请同步护栏，不要让 substringAfter 静默退化。"
        )
    }

    private val MEMBER_START = Regex(
        "\\n[ \\t]{0,8}(?:@|private |internal |public |protected |override |suspend |fun |val |var |class |object |companion )"
    )

    private fun nextMemberStart(src: String, from: Int): Int =
        MEMBER_START.find(src, from)?.range?.first ?: -1

    /** 从 [from] 起找第一个「代码态」的 `{`（跳过字符串、字符字面量与注释）。 */
    private fun firstCodeBrace(src: String, from: Int): Int {
        var i = from
        while (i < src.length) {
            if (src.startsWith("//", i)) {
                val nl = src.indexOf('\n', i)
                if (nl < 0) return -1
                i = nl
                continue
            }
            if (src.startsWith("/*", i)) {
                i = skipBlockComment(src, i)
                continue
            }
            if (src.startsWith(TRIPLE_QUOTE, i)) {
                i = skipRawString(src, i)
                continue
            }
            val c = src[i]
            if (c == '"') {
                i = skipQuoted(src, i, '"')
                continue
            }
            if (c == '\'') {
                i = skipQuoted(src, i, '\'')
                continue
            }
            if (c == '{') return i
            i++
        }
        return -1
    }

    /** 从 [open]（必须是 `{`）起按花括号配平，返回配平后的整段（含两端）。 */
    private fun braceMatched(src: String, open: Int): String {
        var depth = 0
        var i = open
        while (i < src.length) {
            if (src.startsWith("//", i)) {
                val nl = src.indexOf('\n', i)
                if (nl < 0) return src.substring(open)
                i = nl
                continue
            }
            if (src.startsWith("/*", i)) {
                i = skipBlockComment(src, i)
                continue
            }
            if (src.startsWith(TRIPLE_QUOTE, i)) {
                i = skipRawString(src, i)
                continue
            }
            val c = src[i]
            if (c == '"') {
                i = skipQuoted(src, i, '"')
                continue
            }
            if (c == '\'') {
                i = skipQuoted(src, i, '\'')
                continue
            }
            if (c == '{') {
                depth++
            } else if (c == '}') {
                depth--
                if (depth == 0) return src.substring(open, i + 1)
            }
            i++
        }
        return src.substring(open)
    }

    private fun skipQuoted(src: String, quoteIndex: Int, quote: Char): Int {
        var i = quoteIndex + 1
        while (i < src.length) {
            val c = src[i]
            if (c == '\\') {
                i += 2
                continue
            }
            if (c == quote) return i + 1
            i++
        }
        return src.length
    }

    private fun skipRawString(src: String, start: Int): Int {
        var i = start + 3
        while (i < src.length) {
            if (src.startsWith(TRIPLE_QUOTE, i)) return i + 3
            i++
        }
        return src.length
    }

    private fun skipBlockComment(src: String, start: Int): Int {
        var i = start + 2
        var depth = 1
        while (i < src.length) {
            if (src.startsWith("/*", i)) {
                depth++
                i += 2
                continue
            }
            if (src.startsWith("*/", i)) {
                depth--
                i += 2
                if (depth == 0) return i
                continue
            }
            i++
        }
        return src.length
    }

    private const val TRIPLE_QUOTE = "\"\"\""
}
