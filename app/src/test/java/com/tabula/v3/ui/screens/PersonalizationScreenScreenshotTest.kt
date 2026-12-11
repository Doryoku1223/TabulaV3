package com.tabula.v3.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r963（P1-16 设置族字面量收口）：**个性化首屏 golden**——本页原先没有任何截图护栏，
 * 11 处描边色换令牌时无法用像素证明「浅色零差异」。
 *
 * r964：补**深色** golden——预览小卡原先写死 `Color.White`，深色下白底白字（用户报障）。
 * 底色换 [com.tabula.v3.ui.theme.LqColor.cardElevated] 后由深色 golden 钉住，
 * 浅色 golden 继续证明「浅色逐像素不变」。
 *
 * PersonalizationScreen 直渲（Robolectric：AppPreferences 走 SharedPreferences 内存实现）。
 * 配色全走 `LqColor.*(dark)`，深浅由 [LocalIsDarkTheme] 决定（默认 false）。
 * 跑法见 docs/SCREENSHOT-TESTS.md（record 录制 / compare 对比）。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class PersonalizationScreenScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun personalizationLightGolden() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = AppPreferences(context)
        compose.setContent {
            MaterialTheme {
                PersonalizationScreen(
                    preferences = prefs,
                    onComplete = {},
                    onSkip = {},
                )
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r963_personalization_light.png")
    }

    @Test
    fun personalizationDarkGolden() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = AppPreferences(context)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides true) {
                    PersonalizationScreen(
                        preferences = prefs,
                        onComplete = {},
                        onSkip = {},
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r964_personalization_dark.png")
    }
}
