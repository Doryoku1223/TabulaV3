package com.tabula.v3.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r752：本地页与远端页共用缩放钳制策略。
 *
 * 收口前两份实现逐字相同（本地叫 clampOffset / animateToOriginalScale，
 * 远端叫 clampRemote / animateRemoteToOriginal），改一处不会同步到另一处。
 */
class ViewerZoomPolicyTest {

    private fun assertOffset(actual: Offset, x: Float, y: Float) {
        assertEquals(x, actual.x, 0.0001f)
        assertEquals(y, actual.y, 0.0001f)
    }

    @Test
    fun `zero size means no panning at all`() {
        assertOffset(ViewerZoomPolicy.clampOffset(Offset(50f, 50f), 2f, Size.Zero), 0f, 0f)
        assertOffset(ViewerZoomPolicy.clampOffset(Offset(50f, 50f), 2f, Size(100f, 0f)), 0f, 0f)
    }

    @Test
    fun `unzoomed image cannot be panned`() {
        val size = Size(1000f, 2000f)
        assertOffset(ViewerZoomPolicy.clampOffset(Offset(80f, -60f), 1f, size), 0f, 0f)
    }

    @Test
    fun `zoomed image clamps to half the overflow on each axis`() {
        val size = Size(1000f, 1000f)
        // 2x → 每轴最大偏移 (2000-1000)/2 = 500
        assertOffset(ViewerZoomPolicy.clampOffset(Offset(900f, -900f), 2f, size), 500f, -500f)
        // 范围内原样保留
        assertOffset(ViewerZoomPolicy.clampOffset(Offset(120f, -80f), 2f, size), 120f, -80f)
    }

    @Test
    fun `both viewer pages delegate to the shared policy`() {
        val root = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")
        val viewer = File(root, "com/tabula/v3/ui/components/SwipeableViewerOverlay.kt").readText()

        assertTrue("两页都要调用共享钳制", viewer.contains("ViewerZoomPolicy.clampOffset"))
        assertTrue("两页都要调用共享归位", viewer.contains("scope.animateToOriginal("))
        assertFalse("不许再留本地页的钳制实现", viewer.contains("fun clampOffset(offset: Offset, scale: Float, size: Size): Offset {"))
        assertFalse("不许再留远端页的钳制实现", viewer.contains("fun clampRemote(offset: Offset, scale: Float, size: Size): Offset {"))
    }
}
