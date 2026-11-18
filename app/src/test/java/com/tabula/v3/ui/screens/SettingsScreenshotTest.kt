package com.tabula.v3.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.liangqing.photos.app.NasSyncViewModel
import com.tabula.v3.data.preferences.AppPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r599（P2-5 截图回归铺开）：**设置页 golden**——r595 六组重排 + r596 逐行搜索
 * 两次大改后的防回归基线。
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

    @Test
    fun settingsLightGolden() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = AppPreferences(context)
        compose.setContent {
            MaterialTheme {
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
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r599_settings_light.png")
    }
}
