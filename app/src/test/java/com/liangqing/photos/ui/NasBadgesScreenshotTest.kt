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
 * r544：**NAS 四清单宫格的标注**截图回归。
 *
 * 钉的是 r541/r542 两次返工的那块：
 * - 实况必须是**右下角同心圆**（不是右上角「Live」文字方签）；
 * - 「录屏」仍是右上角文字方签；
 * - 两者都在 `BrowserItem` 里由 `entryBadges(showMotionBadges)` 决定是否给。
 *
 * 真机上这三条靠肉眼验过，这里把它固化成图：以后谁动了 `MediaBrowser` 的角标层，
 * `compareRoborazziDebug` 会直接红。
 *
 * 跑法见 `docs/SCREENSHOT-TESTS.md`。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class NasBadgesScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun gridShowsLiveCircleAndRecordingChip() {
        val items = listOf(
            BrowserItem(id = "live", title = "IMG_0001.jpg", subtitle = "", isVideo = false, isLive = true),
            BrowserItem(
                id = "rec",
                title = "screen.mp4",
                subtitle = "",
                isVideo = false,
                badges = listOf("录屏")
            ),
            BrowserItem(id = "plain", title = "IMG_0002.jpg", subtitle = "", isVideo = false)
        )

        compose.setContent {
            MaterialTheme {
                Box(
                    Modifier
                        .size(width = 360.dp, height = 200.dp)
                        .background(Color(0xFFF5F6F8))
                ) {
                    MediaBrowser(
                        items = items,
                        mode = MediaViewMode.GRID,
                        selected = emptySet(),
                        onToggle = {},
                        onDeselect = {},
                        columns = 3,
                        tileColor = Color(0xFFE7EAF0),
                        textColor = Color(0xFF1C1C1E),
                        secondaryTextColor = Color(0xFF6B7280),
                        thumbnail = { _, m -> Box(m.background(Color(0xFFBFC6D1))) }
                    )
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r544_nas_badges.png")
    }
}
