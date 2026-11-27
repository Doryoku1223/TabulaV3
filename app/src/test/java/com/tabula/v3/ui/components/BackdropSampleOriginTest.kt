package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r484 护栏：玻璃的**采样原点**必须用「相对录制节点」的偏移。
 *
 * 背景（真机 + 日志实证）：前台页的入场动画是
 * `Modifier.graphicsLayer { translationX = progress * screenWidthPx }` —— 这是**绘制期**
 * 变换，`positionInRoot()` 会把 1200px 的滑动算进去；动画结束后只剩绘制属性变化、
 * 不再触发布局，`onGloballyPositioned` 也就不会再回调 ⇒ 录到的原点永久停在
 * `x=1667`（屏幕宽只有 1200），玻璃按错位一整页宽的偏移去采样，采到空白。
 * 表现：胶囊内部「没有模糊、背后照片原样透出」，只剩描边 + 8% 白（r483 真机量到
 * 胶囊内外锐度 2.86 vs 3.42，等于没有模糊）。
 *
 * 这条测试防三件事：
 * ① 有人把 `localPositionOf` 的相对偏移改回 `positionInRoot` 的绝对差值；
 * ② 调用点忘了把 `LayoutCoordinates` 传给玻璃（新页面最容易漏）；
 * ③ 有人把「绘制期 translate」改回「组合期 size + offset」——那样位置变化后
 *    不重组合就会失准（同一个 bug 的另一种形态）。
 */
class BackdropSampleOriginTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `glass surface derives offset relative to recorder`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
        assertTrue(
            "必须用 localPositionOf 求「玻璃相对录制节点」的偏移：公共祖先的平移" +
                "（含入场动画的 graphicsLayer.translationX）会自动抵消",
            s.contains("localPositionOf")
        )
        assertTrue(
            "偏移必须在绘制期算（sampleOffsetPx 在 drawWithContent 里调用），" +
                "否则位置变了但没重组合时会沿用旧值",
            Regex("drawWithContent\\s*\\{[\\s\\S]{0,200}sampleOffsetPx\\(\\)").containsMatchIn(s)
        )
        // task: guardrail —— 两遍绘制（正常层 + r884 折射环带）各有一处 translate。
        // 文件级 contains 只要一处还在就绿：折射环带那遍退回「直接 drawLayer 不偏移」也发现不了。
        // 改成钉住两处都在（缺任一遍都会红）。
        assertEquals(
            "两遍绘制（正常层 + 折射环带）都必须用 translate 平移 layer",
            2,
            Regex(Regex.escape("translate(-rel.x, -rel.y)")).findAll(s).count()
        )
        assertFalse(
            "旧写法 `.offset(x = -dx, y = -dy)` 已废弃：它把偏移固化在组合期，且依赖 size 被约束夹住",
            s.contains(".offset(x = -dx, y = -dy)")
        )
        assertTrue(
            "拿不到坐标时必须有回退（首页牌堆等无动画场景仍走 root 差值），不能直接崩/不画",
            Regex("\\?: \\(origin - layerOrigin\\)").containsMatchIn(s)
        )
    }

    @Test
    fun `recorder exposes layout coordinates`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/BackdropRecorder.kt")
        assertTrue(
            "recordBackdrop 必须提供 onCoordinates 回调（把录制节点的 LayoutCoordinates 交给玻璃）",
            s.contains("onCoordinates")
        )
        assertTrue(
            "onCoordinates 要挂在 onGloballyPositioned 上",
            Regex("onCoordinates\\s*!=\\s*null[\\s\\S]{0,120}onGloballyPositioned")
                .containsMatchIn(s)
        )
    }

    @Test
    fun `dock forwards coordinates to glass`() {
        val s = source("com/tabula/v3/ui/components/FilterDockSheet.kt")
        assertTrue(
            "FilterDock 必须有 backdropCoordinates 参数",
            s.contains("backdropCoordinates")
        )
        assertTrue(
            "FilterDock 必须把它传给 BackdropGlassSurface 的 layerCoordinates",
            s.contains("layerCoordinates = backdropCoordinates")
        )
    }

    @Test
    fun `foreground pages pass coordinates`() {
        val album = source("com/tabula/v3/ui/screens/AlbumViewScreen.kt")
        assertTrue(
            "相册页（宫格/列表两处）必须把录制坐标传给 FilterDock",
            // r605：录制坐标收进 AlbumLocalState 后写作 local.gridCoords；两种写法都认，判据不变。
            Regex("backdropCoordinates = (local\\.)?(listCoords|gridCoords)").findAll(album).count() >= 2
        )
        assertTrue(
            "相册页 recordBackdrop 必须回传 onCoordinates",
            album.contains("onCoordinates = { local.listCoords = it }") &&
                album.contains("onCoordinates = { local.gridCoords = it }")
        )
        val collection = source("com/liangqing/photos/ui/CollectionScreen.kt")
        // r610：contentCoords 收进 CollectionLocalState 后写作 local.contentCoords；两种写法都认，判据不变。
        assertTrue(
            "NAS 四清单/隔离区（共用 CollectionScreen）也必须传录制坐标",
            collection.contains("backdropCoordinates = contentCoords") ||
                collection.contains("backdropCoordinates = local.contentCoords")
        )
        assertTrue(
            "CollectionScreen 的 recordBackdrop 必须回传 onCoordinates",
            collection.contains("onCoordinates = { contentCoords = it }") ||
                collection.contains("onCoordinates = { local.contentCoords = it }")
        )
    }
}
