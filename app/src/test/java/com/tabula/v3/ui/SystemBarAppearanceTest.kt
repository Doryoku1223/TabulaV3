package com.tabula.v3.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r792（真机实测 720dp + 浅色主题）：系统状态栏图标是**白色**，压在近白的 App 顶栏上
 * 几乎看不见（时间「11:10」与电量 94% 近乎消失）。
 *
 * 根因：`enableEdgeToEdge(SystemBarStyle.auto(...))` 的明暗是按**系统** uiMode 推的，
 * 而 App 支持「系统深色 + App 浅色」这种组合 —— 两者不一致时，系统栏图标就跟错人。
 * 修法：用 `WindowCompat.getInsetsController(...).isAppearanceLightStatusBars = !darkTheme`，
 * 即**跟 App 自己解析出的 darkTheme 走**。
 */
class SystemBarAppearanceTest {

    private fun source(path: String): String =
        File("src/main/java/$path").readText()

    @Test
    fun `system bar icons follow the app theme, not the system ui mode`() {
        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue(
            "状态栏图标明暗要按 App 的 darkTheme 反着设",
            main.contains("isAppearanceLightStatusBars = !darkTheme")
        )
        assertTrue(
            "导航栏同样处理（浅色下也必须是深色图标）",
            main.contains("isAppearanceLightNavigationBars = !darkTheme")
        )
        assertTrue(
            "必须在 SideEffect 里设：主题是运行时 state，切主题要立刻生效（不用重建 Activity）",
            main.contains("SideEffect {") && main.contains("WindowCompat.getInsetsController")
        )
    }
}
