package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 查看器处置手势的纯判定。
 *
 * r745：原来那组「本机页只认本机回调 / 远端页只认远端回调」的用例已删 ——
 * 查看器合并成一条列表 + 一套回调后，这个分叉不存在了（守卫见 ViewerPipelineUnificationTest）。
 */
class ViewerSwipePolicyTest {

    @Test fun `拖动跟手带阻尼且方向一致`() {
        assertEquals(35f, ViewerSwipePolicy.dragOffset(100f), 0.001f)
        assertEquals(-35f, ViewerSwipePolicy.dragOffset(-100f), 0.001f)
        assertEquals(0f, ViewerSwipePolicy.dragOffset(0f), 0.001f)
    }

    @Test fun `拖动缩放最多缩8且不会小于092`() {
        assertEquals(1f, ViewerSwipePolicy.dragScale(0f), 0.001f)
        assertEquals(0.92f, ViewerSwipePolicy.dragScale(180f), 0.001f)
        assertEquals(0.92f, ViewerSwipePolicy.dragScale(900f), 0.001f)
    }

    @Test fun `删除向上飞得远_归类向下让位一点`() {
        val h = 2000f
        val del = ViewerSwipePolicy.flingOffset(h, true)
        val cls = ViewerSwipePolicy.flingOffset(h, false)
        assertTrue("删除应向上", del < 0f)
        assertTrue("归类应向下", cls > 0f)
        assertTrue("归类幅度应小于删除", kotlin.math.abs(cls) < kotlin.math.abs(del))
        assertEquals(-1500f, del, 0.001f)
        assertEquals(900f, cls, 0.001f)
    }

    @Test fun `没过阈值不处置_过了才处置`() {
        assertFalse(ViewerSwipePolicy.shouldAct(179f, 0f))
        assertFalse(ViewerSwipePolicy.shouldAct(-179f, 0f))
        assertTrue(ViewerSwipePolicy.shouldAct(181f, 0f))
        assertTrue(ViewerSwipePolicy.shouldAct(-181f, 0f))
    }

    @Test fun `横向主导的拖动不能当成删除或归类`() {
        assertFalse(ViewerSwipePolicy.shouldAct(200f, 300f))
        assertFalse(ViewerSwipePolicy.shouldAct(-200f, 180f))
        assertTrue(ViewerSwipePolicy.shouldAct(200f, 100f))
    }

    // r304：远端页在查看器里处置完最后一项时，列表会变空 ——
    // 旧写法 initialIndex.coerceIn(0, total - 1) 在 total = 0 时是 coerceIn(0, -1)，
    // 空区间直接抛 IllegalArgumentException（崩溃）。这条钉住「空列表给 0，不崩」。
    // r757（用户报障「胶囊把页码条遮挡了一小部分」）：页码条占位 = statusBarsPadding
    // + 上下 12dp + 正文一行（≈20dp）≈ 44dp。胶囊的 top 留白必须大于它才不打架。
    @Test fun `上滑提示胶囊要留在页码条下方`() {
        assertTrue(
            "页码条约占 44dp，胶囊 top 留白 ${ViewerSwipePolicy.HINT_TOP_PADDING_DP}dp 又压回去了",
            ViewerSwipePolicy.HINT_TOP_PADDING_DP >= 52
        )
    }

    // r940（用户报障「在图里的文字浮层上滑动，照片被删了」）：OCR 浮层与详情抽屉一样，
    // 只是画在照片上的普通 Column，不消费拖动 ⇒ 祖先 Initial pass 的处置手势照收每个 move。
    // 处置闸门必须整体关掉，而不是只靠浮层自己消费（Initial 先于子节点 Main pass）。
    @Test fun `浮层盖在照片上时垂直处置手势必须整体让路`() {
        fun enabled(
            sheetOpen: Boolean = false,
            ready: Boolean = true,
            zoom: Float = 1f,
            disposing: Boolean = false,
            hasAction: Boolean = true
        ) = ViewerSwipePolicy.verticalGestureEnabled(
            readyForDismiss = ready,
            currentZoom = zoom,
            isDisposing = disposing,
            overlaySheetOpen = sheetOpen,
            hasDisposalAction = hasAction
        )

        assertTrue("没有浮层、未缩放、入场完成、有动作 ⇒ 手势照常", enabled())
        assertFalse("「图里的文字」浮层展开时上滑不能删照片", enabled(sheetOpen = true))
        // 其余前置条件逐条钉住，避免以后有人把它放宽成「只要不是 disposing 就启用」。
        assertFalse("入场动画没结束不接", enabled(ready = false))
        assertFalse("已缩放时垂直拖动是看细节，不是处置", enabled(zoom = 1.5f))
        assertFalse("飞出动画没结束不接第二轮", enabled(disposing = true))
        assertFalse("当前页没有删除/归类动作时不注册", enabled(hasAction = false))
    }

    @Test fun `上滑提示胶囊的顶部留白只能用共享常量`() {
        val viewer = listOf(
            "com/tabula/v3/ui/components/SwipeableViewerOverlay.kt",
            "com/tabula/v3/ui/components/ViewerViewChrome.kt",
        ).joinToString("\n") { File(sourceRoot(), it).readText() }  // r922：提示胶囊搬到 ViewerViewChrome.kt
        assertTrue(
            "提示胶囊必须用 ViewerSwipePolicy.HINT_TOP_PADDING_DP（牌堆/四清单/隔离区/重复页同一处）",
            viewer.contains(".padding(top = ViewerSwipePolicy.HINT_TOP_PADDING_DP.dp)")
        )
        assertFalse("不许再写死 24dp（那是压住页码条的那一版）", viewer.contains(".padding(top = 24.dp)"))
    }

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    @Test fun `空列表的初始页回 0 而不是抛异常`() {
        assertEquals(0, ViewerSwipePolicy.initialPage(0, 0))
        assertEquals(0, ViewerSwipePolicy.initialPage(3, 0))
    }

    @Test fun `初始页越界要夹回合法区间`() {
        assertEquals(0, ViewerSwipePolicy.initialPage(-1, 5))
        assertEquals(4, ViewerSwipePolicy.initialPage(9, 5))
        assertEquals(2, ViewerSwipePolicy.initialPage(2, 5))
    }
}
