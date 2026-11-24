package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r800：720dp 上「使用前须知」把用户卡死 —— 内容一屏装得下时 `maxValue == 0`，
 * 原判据 `maxScroll > 0` 永远为假，「我已知晓」按钮永不出现。
 * 这里钉住「无需滚动也算读完」这一支，以及首帧未测量不许放行（否则页面会闪一下可点）。
 */
class DisclaimerFitsOnOneScreenTest {

    @Test
    fun `content shorter than viewport counts as read`() {
        assertTrue(noticeFitsOnOneScreen(contentPx = 1800, viewportPx = 2000))
        assertTrue(noticeFitsOnOneScreen(contentPx = 2000, viewportPx = 2000))
    }

    @Test
    fun `content taller than viewport still needs scrolling`() {
        assertFalse(noticeFitsOnOneScreen(contentPx = 3200, viewportPx = 2000))
    }

    @Test
    fun `unmeasured frame does not auto accept`() {
        assertFalse("首帧（未测量）不许放行", noticeFitsOnOneScreen(contentPx = 0, viewportPx = 0))
        assertFalse(noticeFitsOnOneScreen(contentPx = 1800, viewportPx = 0))
        assertFalse(noticeFitsOnOneScreen(contentPx = 0, viewportPx = 2000))
    }

    /** 界面三处判定必须都走 `canAccept`，别只改了一处又留下「永久禁用」的分支。 */
    @Test
    fun `screen routes every gate through canAccept`() {
        val f = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?.let { File(it, "com/tabula/v3/ui/screens/DisclaimerScreen.kt") }
        assertTrue("找不到 DisclaimerScreen.kt", f != null && f.isFile)
        val src = f!!.readText()

        assertTrue("没有接「一屏装得下」的判据", src.contains("noticeFitsOnOneScreen(contentHeightPx, viewportHeightPx)"))
        assertTrue("没有把两条判据合并成 canAccept", src.contains("val canAccept = hasScrolledToBottom || contentFits"))
        assertEquals("还有直接读 hasScrolledToBottom 的界面分支", 0, Regex("!hasScrolledToBottom").findAll(src).count())
        assertEquals("按钮显隐还直接绑 hasScrolledToBottom", 0, Regex("visible = hasScrolledToBottom").findAll(src).count())
        // 两处 onSizeChanged：视口 + 内容（顺序错了量到的是同一个值，判据恒真/恒假）
        assertEquals("视口/内容高度没各量一次", 2, Regex("onSizeChanged \\{").findAll(src).count())
    }
}
