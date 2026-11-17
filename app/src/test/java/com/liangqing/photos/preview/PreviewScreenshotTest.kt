package com.liangqing.photos.preview

import android.content.res.Configuration
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview

/**
 * r588：ComposablePreviewScanner 截图回归。
 * 预览在测试源集 [ComponentPreviews]（产码零改动）；每个 @Preview 一条用例，
 * 浅色/深色由预览显式传 isDarkTheme，不依赖系统 night qualifier。
 * golden 落 build/outputs/roborazzi/preview_*.png（与 r543/r544 同目录）。
 * 跑法：record 加 -Proborazzi.test.record=true，回归加 -Proborazzi.test.compare=true。
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewScreenshotTest(private val preview: ComposablePreview<AndroidPreviewInfo>) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun previews(): List<ComposablePreview<AndroidPreviewInfo>> =
            AndroidComposablePreviewScanner()
                .scanPackageTrees("com.liangqing.photos.preview")
                .getPreviews()
    }

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun snapshot() {
        compose.setContent { preview() }
        val theme = if (preview.previewInfo.uiMode == Configuration.UI_MODE_NIGHT_YES) "dark" else "light"
        // 文件名必须带 methodName：@Preview(name="light"/"dark") 在多个函数间重名，只用 name 会互相覆盖
        compose.onRoot().captureRoboImage(
            "build/outputs/roborazzi/preview_${preview.methodName}_${theme}.png"
        )
    }
}