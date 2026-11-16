package com.tabula.v3.ui.screens

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot

/**
 * r569（P2-5 截图回归铺开）：**收藏页空态**截图回归。
 *
 * r566 新增的页面钉一张 golden：空态标题/计数/引导文案的观感，
 * 以后动 FavoritesScreen 布局（或改引导文案）时 compareRoborazziDebug 直接红。
 * （库里有照片的态走真机/模拟器目视——Robolectric 里 LocalImageRepository 恒空。）
 *
 * 跑法见 `docs/SCREENSHOT-TESTS.md`。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class FavoritesScreenScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun favoritesEmptyStateRenders() {
        compose.setContent {
            FavoritesScreen(
                backgroundColor = androidx.compose.ui.graphics.Color(0xFFF5F6F8),
                textColor = androidx.compose.ui.graphics.Color(0xFF1C1C1E),
                secondaryTextColor = androidx.compose.ui.graphics.Color(0xFF6B7280),
                onNavigateBack = {}
            )
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r569_favorites_empty.png")
    }
}
