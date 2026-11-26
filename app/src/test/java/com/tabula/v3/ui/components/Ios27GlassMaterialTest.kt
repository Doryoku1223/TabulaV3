package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r451 护栏：iOS 27 Liquid Glass 对标（N3 更强扩散 / N4 暗化边缘 + 更亮高光 /
 * N5 强度滑块）+ 总闸失效修复 + Q3 撤销决定。
 *
 * 权威来源：WWDC26《Discover what's next》49:0x、Apple Newsroom 2026-09、
 * HIG Materials（规则文字最后更新 2025-09-09，iOS 27 改的是系统渲染实现）。
 *
 * 这条测试防三件事：
 * ① 有人把「暗化边缘」当成脏灰边删掉，退回 r450 的纯白亮边；
 * ② 有人把强度滑块只接到设置页却忘了 provide / 忘了总闸；
 * ③ 下一手 agent 看到「跨页一致性」又把玻璃加回 ViewModeToggle（Q3 已拍板撤销）。
 */
class Ios27GlassMaterialTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /**
     * r851（P1-02 大文件拆分）：设置页的共享构件搬到了同包的 `SettingsComponents.kt`。
     * 拼接后再断言，语义仍是「这段内容必须存在」，不再绑定具体文件；组件文件尚未拆出时自动跳过。
     */
    private fun mergedSource(vararg paths: String): String {
        val parts = paths.mapNotNull { path -> File(sourceRoot(), path).takeIf { it.isFile }?.readText() }
        if (parts.isEmpty()) throw AssertionError("找不到 ${paths.joinToString()}")
        return parts.joinToString("\n")
    }

    @Test
    fun `real backdrop glass obeys the master switch`() {
        val s = source("com/tabula/v3/ui/components/ModeToggle.kt")
        assertTrue(
            "r451：ModeToggle 必须读 LocalLiquidGlassEnabled 并把它接进 useRealBackdrop。" +
                "此前真玻璃只看 layer/canBlur，关掉「液态玻璃主题」胶囊仍是真玻璃，开关形同虚设",
            s.contains("glassEnabled = LocalLiquidGlassEnabled.current") &&
                Regex("val useRealBackdrop[\\s\\S]{0,240}glassEnabled").containsMatchIn(s)
        )
    }

    @Test
    fun `ios27 material keeps stronger diffusion darkened edge and brighter highlight`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
        assertTrue(
            "N4：iOS 27 用「暗化边缘」制造分离度，不能退回 r450 的纯白亮边",
            s.contains("darkEdgeColor: Color") && s.contains("border(width = darkEdgeWidth")
        )
        assertTrue(
            "N4：暗边之后必须再压一道更亮的 specular 高光边（两层叠加才叫 iOS 27）",
            s.indexOf("border(width = darkEdgeWidth") < s.indexOf("border(width = borderWidth")
        )
        assertTrue(
            "N3：模糊半径 14dp（r483 从 26dp 回调）——26dp 在三倍屏是 78px，≈ 半个胶囊高，" +
                "背后内容会被拌成均匀灰白，读作毛玻璃而非液态玻璃；>20dp 同样会糊死",
            s.contains("blurRadius: Dp = 14.dp")
        )
    }

    @Test
    fun `intensity slider is wired end to end and drives control layer only`() {
        val prefs = source("com/tabula/v3/data/preferences/AppPreferences.kt")
        val theme = source("com/tabula/v3/ui/theme/Theme.kt")
        val settings = mergedSource("com/tabula/v3/ui/screens/SettingsScreen.kt",
            "com/tabula/v3/ui/screens/SettingsComponents.kt",
            "com/tabula/v3/ui/screens/VibrationSoundScreen.kt",
            "com/tabula/v3/ui/screens/DisplaySettingsScreen.kt",
            // r854：标签收纳也从设置页搬成独立文件，拼接后语义仍是「设置族里必须有这段内容」。
            "com/tabula/v3/ui/screens/TagOrganizeScreen.kt",
            "com/tabula/v3/ui/screens/ReminderSettingsScreen.kt", // r854：提醒设置也独立成文件
            // r862：外观/手势两组的行构造搬进 SettingsRowEnv.kt（强度滑块也在那块），拼接后语义不变。
            "com/tabula/v3/ui/screens/SettingsRowEnv.kt")
        val toggle = source("com/tabula/v3/ui/components/ModeToggle.kt")

        assertTrue("偏好里缺少 liquidGlassIntensity（滑块值重启后应保留）",
            prefs.contains("var liquidGlassIntensity"))
        assertTrue("TabulaTheme 未 provide 强度或写入口，设置页滑块改了不会重组",
            theme.contains("LocalLiquidGlassIntensity provides") &&
                theme.contains("LocalGlassIntensityChange provides"))
        // r595：液态玻璃从实验室迁到「设置 → 外观与显示」。滑块仍然只能跟着总闸走，
        // 只是判据从「滑块 enabled 绑总闸」变成「滑块整块挂 if (liquidGlassLabEnabled) 下」——
        // 关掉总闸时滑块连渲染都没有，比禁用更彻底。
        assertTrue("设置页缺少强度滑块", settings.contains("StyledSlider("))
        assertTrue(
            "强度滑块必须仍受总闸控制（r595 起是整块 if (liquidGlassLabEnabled) 包住，不是 enabled=false；" +
                "r603 参数收进 SettingsDisplayState 后判据是 if (display.liquidGlassLabEnabled)）",
            (settings.contains("if (display.liquidGlassLabEnabled)") ||
                settings.contains("if (liquidGlassLabEnabled)")) &&
                settings.contains("onGlassIntensityChange")
        )
        // r487：ModeToggle 改为经共享 glassDockTokens 取四个通道，强度滑块仍端到端生效。
        assertTrue("ModeToggle 未读强度或未走共享 token ⇒ 滑块只改数字不改观感",
            toggle.contains("LocalLiquidGlassIntensity.current") &&
                toggle.contains("glassDockTokens(intensity, isDarkTheme)"))
    }

    @Test
    fun `q3 decision keeps view mode toggle as bare icon`() {
        val s = source("com/liangqing/photos/ui/MediaBrowser.kt")
        assertTrue(
            "Q3 已拍板撤销：ViewModeToggle 是顶栏次要的宫格/列表切换（r295/r298 拍板裸图标），" +
                "与首页底部 ModeToggle 主模式胶囊是两个不同层级控件；iOS 27 要求玻璃克制使用。" +
                "不许再把 backdrop 玻璃加回来",
            !s.contains("BackdropGlassSurface") && !s.contains("recordBackdrop")
        )
    }
}
