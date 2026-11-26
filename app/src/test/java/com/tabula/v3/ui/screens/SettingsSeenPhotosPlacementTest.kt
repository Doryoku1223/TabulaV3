package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r455 护栏：「已看过的照片」并入「浏览体验 → 推荐模式」之后，不再单独分组。
 *
 * 用户 2026-11-12 拍板原话：设置里「已看过的照片」移动到浏览体验里的「推荐模式」下面，
 * 就不单独分类了。理由：推荐模式决定怎么抽，这条决定抽过的不再抽，是同一件事的两面，
 * 拆成独立分组反而让人以为它是另一套机制。
 *
 * 这条测试防下一手 agent 看到「重置入口」就习惯性地给它单独开一个 SectionHeader。
 */
class SettingsSeenPhotosPlacementTest {

    private fun readSettingsFile(name: String): String? =
        listOf(File("src/main/java/com/tabula/v3/ui/screens/$name"),
               File("app/src/main/java/com/tabula/v3/ui/screens/$name"))
            .firstOrNull { it.isFile }
            ?.readText()

    /**
     * r851（P1-02 大文件拆分）：共享构件搬去同包 `SettingsComponents.kt` 后，设置包的内容分散到
     * 两个文件。这里按 `SettingsScreen.kt` → `SettingsComponents.kt` 的顺序拼接后再断言，
     * 语义仍是「这段内容必须存在」，不再绑定具体文件；组件文件尚未拆出时自动跳过。
     */
    private fun settingsSource(): String {
        val parts = listOf(
            "SettingsScreen.kt",
            "SettingsComponents.kt",
            "VibrationSoundScreen.kt", // r852：设置二级页独立成文件后一并拼接
            "DisplaySettingsScreen.kt",
            "TagOrganizeScreen.kt", // r854：标签收纳独立成文件
            "ReminderSettingsScreen.kt",
            // r864：索引/备份两组的行构造搬进 SettingsRowEnv.kt（「已看过的照片」在那里）。
            "SettingsRowEnv.kt"
        ).mapNotNull { readSettingsFile(it) }
        if (parts.isEmpty()) {
            throw AssertionError("找不到 SettingsScreen.kt，测试需在 app 模块目录下运行")
        }
        return parts.joinToString("\n")
    }

    @Test
    fun `seen photos item sits right below recommend mode inside search group`() {
        val s = settingsSource()
        // r872：标题已迁资源，按资源键定位（顺序语义不变）。
        val recommend = s.indexOf("settings_row_recommend_mode")
        val seen = s.indexOf("settings_row_seen_photos")
        // r596：搜索改成「逐行匹配」后，一个分组的写法变成
        //   val indexRows = buildList { add(SettingsRowSpec(...)) ... }.matching(query, "搜索与索引")
        //   if (indexRows.isNotEmpty()) { SectionHeader("搜索与索引"); SettingsGroup { SettingsRows(...) } }
        // 标题字面量排在行声明**之后**，所以不能再拿「两个 SectionHeader 之间的位置」当分组边界。
        // 新边界＝这一组的行声明块（`val indexRows = buildList {` 到 `.matching(query, "搜索与索引")`）。
        // r864：这一组的构建方式从 `buildList { ... }` 变成 `buildIndexRows(rowEnv, query)`（搬进
        // SettingsRowEnv.kt）。分组边界仍以「组声明块的起点」为准，两种写法都接受。
        val groupStart = listOf("val indexRows = buildIndexRows(", "val indexRows = buildList {")
            .map { s.indexOf(it) }
            .firstOrNull { it >= 0 } ?: -1
        val groupEnd = s.indexOf(".matching(query, \"搜索与索引\")")

        assertTrue("源码里找不到「推荐模式」设置项", recommend >= 0)
        assertTrue("源码里找不到「已看过的照片」设置项（r454 的重置入口被删了？）", seen >= 0)
        assertTrue("找不到「搜索与索引」分组的行声明块（r596 的 buildList 结构被改回去了？）", groupStart >= 0)
        assertTrue("找不到「搜索与索引」分组的匹配调用，无法确认分组边界", groupEnd > groupStart)
        assertTrue(
            "「已看过的照片」必须排在「推荐模式」之后（用户 r455 拍板：同一件事的两面）",
            seen > recommend
        )
        // r595（用户拍板重排设置页）：「浏览体验」拆成三组，这条仍在同一组里，
        // 只是组名变成「搜索与索引」。要防的仍然是「给它单独开一个 SectionHeader」。
        assertTrue(
            "「已看过的照片」必须与「推荐模式」同组（r595 后＝搜索与索引组内）",
            seen > groupStart && seen < groupEnd && recommend > groupStart && recommend < groupEnd
        )
        // r596：分组标题必须仍然存在（筛完这一组还得有标题），只是位置移到行声明之后。
        assertTrue(
            "「搜索与索引」分组的 SectionHeader 丢了",
            // r872：分组标题迁进 strings.xml，改为按资源键钉（文案本身在 values/strings.xml 里受 i18n 基线管）。
            s.contains("SectionHeader(stringResource(R.string.settings_section_index)")
        )
    }

    @Test
    fun `no dedicated section header for seen photos`() {
        val s = settingsSource()
        assertTrue(
            "r455：「整理记录」这个分组已删除，别给它再加回 SectionHeader",
            !s.contains("SectionHeader(\"整理记录\"")
        )
        assertTrue(
            "重置确认必须继续走全 App 唯一的 LqConfirmDialog（不删照片、不用红色破坏态）",
            s.contains("LqConfirmDialog(")
        )
    }
}
