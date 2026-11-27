package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r747 两条用户实锤的守卫：
 *
 * 1. **手机独有大图「小一圈」**：`toRecycleImageFile()` 只能给出 `width=height=0`，
 *    查看器以前直接退 1:1 —— 竖图被塞进正方形，上下留黑边。
 *    现在按解码出的真实比例补（与远端页 `onAspectResolved` 同一手法）。
 * 2. **NAS 独有上滑后没有撤销胶囊**：回执挂在 `CollectionScreen` 的底部槽，
 *    而大图是页面里后发射的覆盖层，z 序把回执盖住了。现在回执单独浮在大图之上。
 */
class ViewerReceiptAndAspectTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun pages(): String = source("com/liangqing/photos/ui/CollectionPages.kt")

    /** 只截 NAS 独有一个页面函数。 */
    private fun nasOnlyPage(): String {
        val all = pages()
        val start = all.indexOf("fun NasOnlyCollectionScreen(")
        val end = all.indexOf("fun PhoneOnlyCollectionScreen(")
        assertTrue("找不到 NAS 独有页边界", start >= 0 && end > start)
        return all.substring(start, end)
    }

    /** 只截「大小不同」一个页面函数。 */
    private fun sizeMismatchPage(): String {
        val all = pages()
        val start = all.indexOf("fun SizeMismatchCollectionScreen(")
        val end = all.indexOf("/** 活动作用域", start)
        assertTrue("找不到大小不同页边界", start >= 0 && end > start)
        return all.substring(start, end)
    }

    @Test
    fun `viewer resolves local aspect ratio from the decoded image when size is unknown`() {
        val viewer = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        // task: viewer-split —— 本地页整段（含 onAspectResolved 形参与 resolvedRatio 兜底）
        // 随刀二搬进 SwipeableImagePage.kt；上层「回报回调」的接线仍留在主体。
        val page = source("com/tabula/v3/ui/components/SwipeableImagePage.kt")
        assertTrue(
            "组件层要按解码出的比例修正容器尺寸（宽高未知的本机行）",
            viewer.contains("resolvedLocalRatio") && viewer.contains("localRatios")
        )
        assertTrue(
            "本地页要把真实比例回报给上层",
            viewer.contains("onAspectResolved = { ratio ->") &&
                page.contains("internal fun SwipeableImagePage(") &&
                page.contains("onAspectResolved: (Float) -> Unit = {}")
        )
        assertTrue(
            "页面内部也要用解码结果，不能再无条件退 1f",
            page.contains("resolvedRatio ?: 1f")
        )
    }

    @Test
    fun `nas-only receipt floats above the viewer and offers undo`() {
        val page = nasOnlyPage()
        val viewerAt = page.indexOf("SwipeableViewerOverlay(")
        val receiptAt = page.indexOf("UndoSnackbarBottom(")
        assertTrue("NAS 独有页必须有回执浮层", receiptAt > 0)
        assertTrue(
            "回执必须画在大图之后（z 序在上）—— 否则上滑后什么都看不见",
            viewerAt in 0 until receiptAt
        )
        assertFalse(
            "回执不能再挂回 CollectionScreen 的底部槽（会被大图盖住）",
            page.contains("bottomOverlay = {")
        )
        assertTrue(
            "隔离回执要带撤销按钮（与手机牌堆一致）",
            page.contains("undoText = if (receiptUndoable) context.getString(R.string.common_undo) else \"\"") &&
                page.contains("vm.undoNasQuarantine()")
        )
        assertTrue(
            "撤销成功后要把条目放回列表",
            page.contains("viewerRemovedKeys = viewerRemovedKeys - receiptKeys")
        )
    }

    @Test
    fun `size-mismatch page got the same receipt fix`() {
        val page = sizeMismatchPage()
        val viewerAt = page.indexOf("SwipeableViewerOverlay(")
        val receiptAt = page.indexOf("UndoSnackbarBottom(")
        assertTrue("大小不同页也要有回执浮层", receiptAt > 0)
        assertTrue("同样必须在大图之后", viewerAt in 0 until receiptAt)
        assertFalse("同样不能挂回底部槽", page.contains("bottomOverlay = {"))
        assertTrue(
            "同样带撤销",
            page.contains("undoText = if (smReceiptUndoable) context.getString(R.string.common_undo) else \"\"")
        )
    }
}
