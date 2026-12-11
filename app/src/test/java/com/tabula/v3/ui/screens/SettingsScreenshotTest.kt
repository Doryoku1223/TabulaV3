package com.tabula.v3.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.ui.theme.ClassicDesign
import com.tabula.v3.ui.theme.LocalDesignSpec
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r599（P2-5 截图回归铺开）：**设置页 golden**——r595 六组重排 + r596 逐行搜索
 * 两次大改后的防回归基线。
 *
 * r965：补**深色** golden。设置族这一轮把 31 处字面量收回令牌（徽标 6dp / 图标底 8dp /
 * 分组卡 20dp / 液态玻璃深色小字），浅色 golden 继续证明「逐像素不变」，
 * 深色 golden 则第一次钉住深色档的实际观感（此前本页完全没有深色护栏）。
 *
 * SettingsScreen 直渲（Robolectric 环境：AppPreferences 走 SharedPreferences 内存实现，
 * NAS 段因 nasEnabled=false 不出现——golden 固定的就是这一基线形态）。
 * 跑法见 docs/SCREENSHOT-TESTS.md（record 录制 / compare 对比）。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(isDark: Boolean) {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = AppPreferences(context)
        compose.setContent {
            MaterialTheme {
                // r965：深色档必须同时给 [LocalDesignSpec] 换上 `ClassicDesign.Dark` ——
                // 页面里的卡片/页底读的是 `LqTheme.color.*`（spec），只翻 `LocalIsDarkTheme`
                // 会渲染出「浅色记号 + 深色判据」的假深色（白卡白字）。
                // 浅色档传入的就是默认值，所以浅色 golden 仍逐像素不变。
                CompositionLocalProvider(
                    LocalIsDarkTheme provides isDark,
                    LocalDesignSpec provides if (isDark) ClassicDesign.Dark else ClassicDesign.Light
                ) {
                    SettingsScreen(
                        preferences = prefs,
                        display = SettingsDisplayState(
                            imageCount = 27682,
                            trashCount = 67,
                            showHdrBadges = true,
                            showMotionBadges = true,
                            playMotionSound = true,
                            motionSoundVolume = 100,
                            hapticEnabled = true,
                            hapticStrength = 2,
                            swipeHapticsEnabled = true,
                        ),
                        index = SettingsIndexState(
                            ocrIndexedCount = 9679,
                            ocrIndexableCount = 27682,
                            visionIndexedCount = 3385,
                            visionIndexableCount = 27682,
                        ),
                        actions = SettingsActions(
                            onThemeChange = {},
                            onBatchSizeChange = {},
                            onTopBarModeChange = {},
                            onShowHdrBadgesChange = {},
                            onShowMotionBadgesChange = {},
                            onPlayMotionSoundChange = {},
                            onMotionSoundVolumeChange = {},
                            onHapticEnabledChange = {},
                            onHapticStrengthChange = {},
                            onSwipeHapticsEnabledChange = {},
                            onNavigateToAbout = {},
                            onNavigateBack = {},
                        ),
                    )
                }
            }
        }
    }

    @Test
    fun settingsLightGolden() {
        render(isDark = false)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r599_settings_light.png")
    }

    @Test
    fun settingsDarkGolden() {
        render(isDark = true)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r965_settings_dark.png")
    }
}
