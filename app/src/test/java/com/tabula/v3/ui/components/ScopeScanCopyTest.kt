package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r826 护栏：整理范围页的扫描概况文案。
 *
 * 事故背景：界面原来直接写「已扫 X 项，命中 Y 项」——「命中」是扫描器内部词（hits），
 * 用户看不出来命中的是**什么**，真机上「扫两万多、命中九千多」被当成"扫描失败"。
 *
 * 现在钉两条：
 * 1. 必须说清命中对象（实况 / 录屏）；
 * 2. 必须是**写死的两行结构**（`\n` 分隔），不靠自动换行 —— 数字变大时行为可预期。
 */
class ScopeScanCopyTest {

    private fun source(path: String): String =
        File("src/main/java/$path").readText()

    @Test
    fun `scan summary names what was matched`() {
        // task: split-cleanup-scope —— 扫描概况/两颗扫描按钮已随「范围区段」拆到同包 CleanupScopeSection.kt，
        // 钉的仍是同一批字面量：页面 + 区段文件一起读，断言与数量都不放宽。
        val page = source("com/tabula/v3/ui/components/AlbumCleanupScopePage.kt") +
            source("com/tabula/v3/ui/components/CleanupScopeSection.kt")
        assertFalse(
            "不许再用扫描器内部词「命中」直接显示（用户看不懂命中的是什么）",
            page.contains("项，命中 ")
        )
        // r886：文案迁进 strings_scope.xml ⇒ 改读资源文件钉同两件事。
        val xml = File("src/main/res/values/strings_scope.xml").readText()
        assertTrue(
            "必须写明命中对象是实况 / 录屏",
            xml.contains("其中实况 / 录屏 ")
        )
        assertTrue(
            "两行要写死（\\n 分隔），别让长数字把排版抖成三行",
            xml.contains("""\n其中实况 / 录屏 """)
        )
        // r828（用户第二次报障）：上一轮 height 加到了「扫描 NAS」那行，概况行没加 ⇒ 按钮吃满剩余高度。
        // 两处 Row 同形，替换极易命中错的那个 —— 所以钉「恰好两处都写了 height」。
        // r830：两级副作用都实物踩过 —— 行上钉死 height 会裁字；行上只给 heightIn 下限时，
        // 里面的 fillMaxHeight 没有上限可依，会吃到整页高度（按钮竖贯全屏）。所以：
        // 行**不限制高度**，两颗按钮各自固定高。
        val btnHeight = Regex("\\.height\\(SCAN_ROW_HEIGHT\\)").findAll(page).count()
        assertTrue("两颗扫描按钮都要固定高（实际 $btnHeight 处）", btnHeight == 2)
        assertTrue("行上不许再限制高度", !Regex("heightIn\\(min = SCAN_ROW_HEIGHT\\)\\s*,\\s*\\n\\s*verticalAlignment").containsMatchIn(page))
        assertTrue("这两颗按钮不许用 fillMaxHeight（会被撑满整页）", !page.contains(".fillMaxHeight()"))

        // r836：大字号（font_scale 2.0）下每行会再折行，maxLines = 2 会把第二行后半截裁掉。
        assertTrue(
            "扫描概况文案不许设 maxLines（会在大字号下裁字）",
            !page.contains("lineHeight = SCAN_LINE_HEIGHT,\n                    maxLines")
        )
        assertTrue(
            "计数要带千分位",
            page.contains("scannedItems.grouped()") && page.contains("hits.grouped()")
        )
    }
}
