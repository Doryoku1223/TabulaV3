package com.tabula.v3.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabula.v3.data.model.ImageFile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlinx.collections.immutable.persistentListOf

/**
 * r599（P2-5 截图回归铺开）：**回收站页 golden**（浅色，空态→有项两种形态）。
 *
 * RecycleBinScreen 直渲参数多但必填回调都能传空实现；deletedImages 造两条
 * 隔离测试样本（name 带回收站前缀避免与其他测试混淆）。r570 占用提醒行也在
 * 本页——golden 顺带钉住「N 项待处理 · 约 M」的口径渲染。
 * 跑法见 docs/SCREENSHOT-TESTS.md。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class RecycleBinScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun image(id: Long, size: Long) = ImageFile(
        id = id,
        uri = android.net.Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_TRASH_$id.jpg",
        dateModified = 1_700_000_000_000L + id,
        size = size,
        width = 100,
        height = 100,
        bucketDisplayName = "Camera",
        deletedAt = 1_700_000_100_000L
    )

    @Test
    fun recycleBinEmptyGolden() {
        compose.setContent {
            MaterialTheme {
                RecycleBinScreen(
                    deletedImages = persistentListOf(),
                    onRestore = {},
                    onPermanentDelete = {},
                    onPermanentDeleteBatch = {},
                    onClearAll = {},
                    onNavigateBack = {}
                )
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r599_recycle_empty.png")
    }

    @Test
    fun recycleBinWithItemsGolden() {
        compose.setContent {
            MaterialTheme {
                RecycleBinScreen(
                    deletedImages = persistentListOf(image(1, 1000L), image(2, 2000L)),
                    onRestore = {},
                    onPermanentDelete = {},
                    onPermanentDeleteBatch = {},
                    onClearAll = {},
                    onNavigateBack = {}
                )
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r599_recycle_items.png")
    }
}
