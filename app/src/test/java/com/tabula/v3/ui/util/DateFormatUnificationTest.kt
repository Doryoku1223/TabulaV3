package com.tabula.v3.ui.util

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r749：展示时间格式必须统一走 [LqDateFormat]。
 *
 * 收口前 15 处 `SimpleDateFormat` + 4 个私有 formatter 各写各的，
 * 同一时间在不同页面出现 `2026-11-01 09:30` / `11-01 09:30` / `2026年11月1日`。
 * 这条守卫钉住「展示格式集中」，但**故意放过**两类合理例外：
 * - `MediaInfoReader` 的 `SimpleDateFormat.parse`（那是 EXIF 输入格式，不是展示）；
 * - `yyyy-MM` 月份 key、`CrashLog` 之外的日志戳（数据/运维口径，不是界面文案）。
 */
class DateFormatUnificationTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `all known display call sites use LqDateFormat`() {
        val checks = listOf(
            "com/liangqing/photos/ui/CollectionPages.kt" to "LqDateFormat.shortDateTime",
            "com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt" to "LqDateFormat.shortDateTime",
            "com/liangqing/photos/ui/NasSyncScreen.kt" to "LqDateFormat.shortDateTime",
            "com/tabula/v3/ui/screens/NasSyncNote.kt" to "LqDateFormat.time",
            "com/tabula/v3/ui/screens/DuplicateListScreen.kt" to "LqDateFormat.shortDateTime",
            "com/tabula/v3/ui/screens/StatisticsScreen.kt" to "LqDateFormat.dateTime",
            "com/tabula/v3/ui/components/TopBar.kt" to "LqDateFormat.monthYear",
            "com/tabula/v3/ui/components/MediaInfo.kt" to "LqDateFormat.full",
            "com/tabula/v3/ui/util/CardMetadata.kt" to "LqDateFormat.dateTime",
            "com/liangqing/photos/ui/CollectionViewInfo.kt" to "LqDateFormat.chineseDay"
        )
        checks.forEach { (path, symbol) ->
            assertTrue("$path 必须走 $symbol", source(path).contains(symbol))
        }
    }

    @Test
    fun `date previews use the real top bar formatter`() {
        // task: i18n-preview —— 引导页与设置页的日期示例都曾硬编码 `Jan 2026`（月在前），
        // 而牌堆顶栏真实输出是 `2026 Nov`（年在前）。示例必须走同一函数，才能 WYSIWYG。
        listOf(
            "com/tabula/v3/ui/screens/PersonalizationScreen.kt",
            "com/tabula/v3/ui/screens/ThemeModeSheet.kt"
        ).forEach { path ->
            val text = source(path)
            assertTrue("$path 的日期示例必须走 LqDateFormat.monthYear", text.contains("LqDateFormat.monthYear"))
            assertFalse("$path 不应再硬编码词序相反的示例 Jan 2026", text.contains("\"Jan 2026\""))
        }
    }

    @Test
    fun `formatting literals are gone from display files`() {
        listOf(
            "com/liangqing/photos/ui/CollectionPages.kt",
            "com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt",
            "com/liangqing/photos/ui/NasSyncScreen.kt",
            "com/tabula/v3/ui/screens/DuplicateListScreen.kt",
            "com/tabula/v3/ui/screens/StatisticsScreen.kt",
            "com/tabula/v3/ui/components/TopBar.kt",
            "com/tabula/v3/ui/components/MediaInfo.kt"
        ).forEach { path ->
            val text = source(path)
            for (literal in listOf("MM-dd HH:mm", "yyyy-MM-dd HH:mm", "yyyy MMM")) {
                assertFalse("$path 不应再内嵌展示格式字面量 $literal", text.contains(literal))
            }
        }
    }
}
