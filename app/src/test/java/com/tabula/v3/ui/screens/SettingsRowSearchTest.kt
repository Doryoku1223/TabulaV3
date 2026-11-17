package com.tabula.v3.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r596 护栏：设置页搜索必须是**逐行**匹配，不是「命中分组就整组端上来」。
 *
 * 报障现场（r595 第一版）：搜「NAS」时，因为「NAS 同步 / 提醒设置 / 通知权限 / 模拟流体云」
 * 同属「备份与提醒」一组，结果四条一起出现 —— 用户 2026-11-17 要求「把逐行搜索补上」。
 *
 * 这里只测纯匹配内核（[settingsTitleMatches] / [settingsSectionMatches]）；
 * 渲染与分隔线归 [SettingsRows]，属 Compose 侧，靠真机观感把关。
 */
class SettingsRowSearchTest {

    private val nasKeys = listOf("nas", "同步", "备份", "备份盘", "webdav")
    private val reminderKeys = listOf("提醒", "通知", "每日", "每周")
    private val themeKeys = listOf("主题", "深色", "浅色", "跟随系统", "外观", "夜间")

    @Test
    fun `空查询命中一切`() {
        assertTrue(settingsTitleMatches("NAS 同步", nasKeys, ""))
        assertTrue(settingsTitleMatches("提醒设置", reminderKeys, "   "))
        assertTrue(settingsSectionMatches("", arrayOf("备份与提醒")))
    }

    @Test
    fun `搜 NAS 只命中 NAS 那一行_同组的提醒设置不再被带出来`() {
        assertTrue(settingsTitleMatches("NAS 同步", nasKeys, "NAS"))
        assertFalse(
            "「提醒设置」不该因为和 NAS 同组就被带出来 —— 这就是 r595 的手感问题",
            settingsTitleMatches("提醒设置", reminderKeys, "NAS")
        )
        assertFalse(settingsTitleMatches("模拟流体云", listOf("流体云", "状态栏"), "NAS"))
    }

    @Test
    fun `别名能命中_用户敲的是深色不是主题模式`() {
        assertTrue(settingsTitleMatches("主题模式", themeKeys, "深色"))
        assertTrue(settingsTitleMatches("主题模式", themeKeys, "夜间"))
        assertTrue(settingsTitleMatches("桌面小组件", listOf("小组件", "桌面"), "桌面"))
    }

    @Test
    fun `大小写不敏感`() {
        assertTrue(settingsTitleMatches("NAS 同步", nasKeys, "nas"))
        assertTrue(settingsTitleMatches("NAS 同步", nasKeys, "Nas"))
    }

    @Test
    fun `查询词前后空格不影响命中`() {
        assertTrue(settingsTitleMatches("NAS 同步", nasKeys, "  NAS  "))
    }

    @Test
    fun `完全没有命中时返回 false_页面才能提示没找到`() {
        assertFalse(settingsTitleMatches("NAS 同步", nasKeys, "喷泉"))
        assertFalse(settingsTitleMatches("主题模式", themeKeys, "喷泉"))
    }

    @Test
    fun `命中分组标题时整组显示_保留 r595 的老手感`() {
        assertTrue(settingsSectionMatches("备份与提醒", arrayOf("备份与提醒", "备份")))
        assertTrue(settingsSectionMatches("数据", arrayOf("数据与存储", "数据")))
        assertFalse(settingsSectionMatches("NAS", arrayOf("备份与提醒", "备份")))
    }
}
