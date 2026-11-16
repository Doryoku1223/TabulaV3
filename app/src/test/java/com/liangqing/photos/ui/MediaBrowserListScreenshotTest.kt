package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r563（P2-5 截图回归铺开）：**四清单 LIST 模式行布局**截图回归。
 *
 * NasBadgesScreenshotTest（r544）只钉了 GRID 宫格的角标层；列表模式（56dp 缩略图 +
 * 名称/副标题 + 勾选框）没有 golden，改 MediaBrowser 行布局或勾选层时是裸奔。
 * 这里固化两张：列表常规态 + 列表选中态（勾选框已亮）。
 *
 * 跑法见 `docs/SCREENSHOT-TESTS.md`（record 录制 / compare 对比）。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class MediaBrowserListScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val items = listOf(
        BrowserItem(id = "a", title = "IMG_0001.jpg", subtitle = "2026-11-16 · 2.3 MB", isVideo = false),
        BrowserItem(id = "b", title = "VID_0002.mp4", subtitle = "2026-11-15 · 18.7 MB", isVideo = true),
        BrowserItem(id = "c", title = "IMG_0003.jpg", subtitle = "2026-11-14 · 1.1 MB", isVideo = false)
    )

    @Test
    fun listModeRowsRender() {
        compose.setContent {
            MaterialTheme {
                Box(
                    Modifier
                        .size(width = 360.dp, height = 240.dp)
                        .background(Color(0xFFF5F6F8))
                ) {
                    MediaBrowser(
                        items = items,
                        mode = MediaViewMode.LIST,
                        selected = emptySet(),
                        onToggle = {},
                        onDeselect = {},
                        tileColor = Color(0xFFE7EAF0),
                        textColor = Color(0xFF1C1C1E),
                        secondaryTextColor = Color(0xFF6B7280),
                        thumbnail = { _, m -> Box(m.background(Color(0xFFBFC6D1))) }
                    )
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r563_media_list.png")
    }

    @Test
    fun listModeSelectionRenders() {
        compose.setContent {
            MaterialTheme {
                Box(
                    Modifier
                        .size(width = 360.dp, height = 240.dp)
                        .background(Color(0xFFF5F6F8))
                ) {
                    MediaBrowser(
                        items = items,
                        mode = MediaViewMode.LIST,
                        selected = setOf("b"),
                        selectionMode = true,
                        onToggle = {},
                        onDeselect = {},
                        tileColor = Color(0xFFE7EAF0),
                        textColor = Color(0xFF1C1C1E),
                        secondaryTextColor = Color(0xFF6B7280),
                        thumbnail = { _, m -> Box(m.background(Color(0xFFBFC6D1))) }
                    )
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r563_media_list_selected.png")
    }
}
