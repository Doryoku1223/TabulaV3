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

    /**
     * r922 查看器拆成 4 个文件。这两条测试的名字本来就是「both viewer pages」——
     * 以前两页在同一个文件里，`contains` 只能保证「至少一处调了」，另一页退回本地实现仍会绿。
     * 拆开后反而能钉得更死：**本地页和远端页各自单独检查**，比求和更强。
     */
    private fun viewerSources(): String = listOf(
        "com/tabula/v3/ui/components/SwipeableViewerOverlay.kt",
        "com/tabula/v3/ui/components/SwipeableImagePage.kt",
        "com/tabula/v3/ui/components/RemoteViewerPage.kt",
        "com/tabula/v3/ui/components/ViewerViewChrome.kt",
    ).joinToString("\n") { File(sourceRoot(), it).readText() }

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
    fun `double tap toggles zoom in and back out`() {
        // r756 用户报障：双击能放大，之后就缩不回去。根因是双击闭包读了组合期快照（恒 1f）。
        assertEquals(3f, ViewerZoomPolicy.nextDoubleTapScale(1f), 0.0001f)
        assertEquals(1f, ViewerZoomPolicy.nextDoubleTapScale(3f), 0.0001f)
        assertEquals(3f, ViewerZoomPolicy.nextDoubleTapScale(1.1f), 0.0001f)
        assertEquals(1f, ViewerZoomPolicy.nextDoubleTapScale(1.5f), 0.0001f)
        assertEquals(1f, ViewerZoomPolicy.nextDoubleTapScale(8f), 0.0001f)
        // 来回切换必须收敛，不能越点越大。
        var scale = 1f
        repeat(4) { scale = ViewerZoomPolicy.nextDoubleTapScale(scale) }
        assertEquals(1f, scale, 0.0001f)
    }

    @Test
    fun `double tap no longer uses a composition snapshot`() {
        val viewer = viewerSources()

        assertTrue("两页双击都要走共享策略", viewer.contains("ViewerZoomPolicy.nextDoubleTapScale("))
        // task: guardrail —— 本地页与远端页在同一文件里各调一次。文件级 contains 只要一处还在就绿，
        // 另一页退回旧的「×3 写死」也不会红；改成钉住两处都在。
        assertEquals(
            "本地页与远端页都要走共享双击倍率",
            2,
            Regex(Regex.escape("ViewerZoomPolicy.nextDoubleTapScale(")).findAll(viewer).count()
        )
        assertFalse(
            "双击里不许再读组合期快照 currentScale（放大后恒为 1f ⇒ 缩不回去）",
            viewer.contains("if (currentScale > 1.2f)")
        )
        assertFalse("目标倍率不许再各写一份", viewer.contains("val doubleTapScale = 3f"))
    }

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    @Test
    fun `both viewer pages delegate to the shared policy`() {
        val viewer = viewerSources()

        // task: guardrail —— 这条测试的名字就是「both viewer pages」，但两页的代码在同一文件里，
        // contains 只保证「至少一处调了」。一页退回本地实现仍会绿。改成钉住各自一处（共 2 处）。
        assertEquals(
            "两页都要调用共享钳制（本地 + 远端各一处）",
            2,
            Regex(Regex.escape("ViewerZoomPolicy.clampOffset")).findAll(viewer).count()
        )
        assertEquals(
            "两页都要调用共享归位（本地 + 远端各一处）",
            2,
            Regex(Regex.escape("scope.animateToOriginal(")).findAll(viewer).count()
        )
        assertFalse("不许再留本地页的钳制实现", viewer.contains("fun clampOffset(offset: Offset, scale: Float, size: Size): Offset {"))
        assertFalse("不许再留远端页的钳制实现", viewer.contains("fun clampRemote(offset: Offset, scale: Float, size: Size): Offset {"))
    }
}
