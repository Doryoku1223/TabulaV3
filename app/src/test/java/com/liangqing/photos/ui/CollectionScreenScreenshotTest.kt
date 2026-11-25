package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlinx.collections.immutable.toImmutableList

/**
 * r599（P2-5 截图回归铺开）：**四清单页（NAS 独有样式）golden**。
 *
 * CollectionScreen 是 NAS 独有 / 手机独有 / 隔离区 / 大小不同四页共用的外壳——
 * 顶栏 / 计数 / 筛选 Dock / MediaBrowser 宫格全在这里。r595-r596 的设置页大改
 * 不经过这里，但 MediaBrowser（MediaBrowser.kt 的 modifier 三处复用曾是 r347
 * 出货级崩溃）一变就会波及，钉一张 golden 防回归。
 *
 * 浅色主题（Robolectric 的 LocalIsDarkTheme 默认 false，且 CollectionScreen 内部
 * 自画 lqScreenBackground——外层包深色 Box 也会被盖住）。
 * 跑法见 docs/SCREENSHOT-TESTS.md。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class CollectionScreenScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val entries = listOf(
        CollectionEntry(
            id = "e1",
            title = "IMG_20231012_095447.jpg",
            subtitle = "2023-10-12 01:54",
            isVideo = false,
            sizeBytes = 6_700_000L,
            timeMillis = 1_696_967_640_000L,
            relativePath = "NAS/备份/2023-10/"
        ),
        CollectionEntry(
            id = "e2",
            title = "IMG_20231012_095501.jpg",
            subtitle = "2023-10-12 01:55",
            isVideo = false,
            sizeBytes = 6_600_000L,
            timeMillis = 1_696_967_700_000L,
            relativePath = "NAS/备份/2023-10/"
        )
    )

    @Test
    fun collectionLightGolden() {
        compose.setContent {
            MaterialTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                ) {
                    CollectionScreen(
                        title = "NAS 独有",
                        subtitle = "共 2 项 · 12.6 MB",
                        entries = entries.toImmutableList(),
                        emptyText = "没有需要整理的照片",
                        onBack = {},
                        onOpen = { _, _, _ -> },
                        showMotionBadges = true,
                        actions = { _ -> },
                        thumbnail = { entry, m ->
                            Box(
                                m.background(Color(0xFF2C2C2E))
                            )
                        }
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r599_collection_light.png")
    }
}
