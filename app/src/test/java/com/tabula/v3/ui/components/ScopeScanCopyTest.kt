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
        val page = source("com/tabula/v3/ui/components/AlbumCleanupScopePage.kt")
        assertFalse(
            "不许再用扫描器内部词「命中」直接显示（用户看不懂命中的是什么）",
            page.contains("项，命中 ")
        )
        assertTrue(
            "必须写明命中对象是实况 / 录屏",
            page.contains("其中实况 / 录屏 ")
        )
        assertTrue(
            "两行要写死（\\n 分隔），别让长数字把排版抖成三行",
            page.contains("\"\\n其中实况 / 录屏 ")
        )
        // r828（用户第二次报障）：上一轮 height 加到了「扫描 NAS」那行，概况行没加 ⇒ 按钮吃满剩余高度。
        // 两处 Row 同形，替换极易命中错的那个 —— 所以钉「恰好两处都写了 height」。
        val heightCount = Regex("height\\(SCAN_ROW_HEIGHT\\)").findAll(page).count()
        assertTrue("扫描概况行与扫描 NAS 行都要写死行高（实际 $heightCount 处）", heightCount == 2)

        assertTrue(
            "计数要带千分位",
            page.contains("scannedItems.grouped()") && page.contains("hits.grouped()")
        )
    }
}
