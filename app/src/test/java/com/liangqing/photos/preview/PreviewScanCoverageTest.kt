package com.liangqing.photos.preview

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner

/**
 * r588：扫描链路护栏——plain 门禁里也断言 CPS 真扫到了预览，
 * 预览被误删 / 包名改错 / 依赖失效时门禁红，而不是截图静默少跑。
 */
@RunWith(AndroidJUnit4::class)
class PreviewScanCoverageTest {

    @Test
    fun scanFindsLightAndDarkComponentPreviews() {
        val previews = AndroidComposablePreviewScanner()
            .scanPackageTrees("com.liangqing.photos.preview")
            .getPreviews()
        assertTrue("扫描到 0 个预览：CPS 链路或测试源集预览失效", previews.size >= 10)
        assertTrue("缺深色预览", previews.any { it.previewInfo.uiMode == Configuration.UI_MODE_NIGHT_YES })
        assertTrue("缺浅色预览", previews.any { it.previewInfo.uiMode == Configuration.UI_MODE_NIGHT_NO })
    }
}