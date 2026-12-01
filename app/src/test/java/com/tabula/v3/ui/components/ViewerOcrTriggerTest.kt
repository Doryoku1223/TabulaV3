package com.tabula.v3.ui.components

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r947（用户报两条）：「点开大图后点一下图片，有概率弹出『图里的文字』」
 * 与「长按弹出文字卡片后，第一次下滑划不动、第二次才行」。
 *
 * 两条是同一个根因：OCR 浮层原来是在**按下 80ms** 就弹的（写在 `LaunchedEffect(isPressing…)` 里）。
 *  - 80ms 远低于系统长按阈值 ⇒ 任何稍慢的轻点都会误触；
 *  - 浮层在**手势进行中**进树 ⇒ 这次手势的 hit path 里没有它，它自己的 `pointerInput` 与
 *    内容区 `verticalScroll` 都收不到 down ⇒ 第一次滑动整段作废。
 *
 * 修法：长按只「武装」标志，`onPress` 在 `tryAwaitRelease()` 之后才真正 `invoke()`。
 * 这里钉死三件事，防止以后把 invoke 又挪回按压计时器。
 */
class ViewerOcrTriggerTest {

    private val src = SourceScan.sourceOf("com/tabula/v3/ui/components/SwipeableImagePage.kt")

    @Test
    fun `按压计时器里不许再触发 OCR`() {
        val start = "LaunchedEffect(isPressing, isHdr, motionInfo) {"
        assertTrue("按压计时器不见了？先确认是不是换了写法再改这条断言", src.contains(start))
        val end = "// r354（B13"
        assertTrue("结束锚点不见了，截取会退化成整份文件（假红/假绿）", src.contains(end))
        val body = src.substringAfter(start).substringBefore(end)
        assertTrue("锚点漂了，截取区间里应当有 delay(pressDelayMs)", body.contains("delay(pressDelayMs)"))
        assertFalse(
            "按压 80ms 就弹浮层 ⇒ 轻点误触，且浮层在手势中进树导致第一次划不动",
            body.contains("onRequestOcr")
        )
    }

    @Test
    fun `onPress 先抬手再开浮层`() {
        assertTrue(src.contains("onPress = {"))
        val body = src.substringAfter("onPress = {").substringBefore("onDoubleTap = {")
        val release = body.indexOf("tryAwaitRelease()")
        val open = body.indexOf("currentOnRequestOcr")
        assertTrue("onPress 里必须有 tryAwaitRelease()", release >= 0)
        assertTrue("浮层必须在抬手之后才开（open=$open, release=$release）", open > release)
    }

    @Test
    fun `长按只武装，不直接 invoke`() {
        val body = src.substringAfter("onLongPress = {").substringBefore("onPress = {")
        assertTrue("长按里应当置 ocrArmedByLongPress", body.contains("ocrArmedByLongPress"))
        assertFalse("长按期间直接弹浮层会把手势吃掉", body.contains(".invoke()"))
    }

    @Test
    fun `浮层打开时照片区的上下拖动转发给文字滚动`() {
        val overlay = SourceScan.sourceOf("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        // 卡片只占屏幕下部，手指多半还停在照片上；那一次滑动必须有人管，否则就是「划不动」。
        assertTrue("滚动状态要提到查看器层（按页重置）", overlay.contains("ScrollState(0)"))
        assertTrue("照片区要有转发层", overlay.contains("detectVerticalDragGestures"))
        assertTrue("浮层必须用同一份滚动状态", overlay.contains("scrollState = ocrScroll"))
    }
}
