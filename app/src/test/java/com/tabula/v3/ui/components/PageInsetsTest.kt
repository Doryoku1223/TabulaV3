package com.tabula.v3.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r306（用户 2026-11-09 拍板）：顶栏下方内容的横向内边距一律跟返回箭头字形对齐。
 *
 * 这些断言不是为了「测试一个常量」——是为了把拍板钉死：
 * 有人再想把说明文字改回 16dp（或 18、21，「差不多就行」），必须先改这里，
 * 等于强制过一遍「你是故意的吗」。与 `LqColorTokenTest` 同一个思路。
 */
class PageInsetsTest {

    @Test
    fun contentHorizontalIs20dp() {
        assertEquals(20.dp, PageInsets.CONTENT_HORIZONTAL)
    }

    @Test
    fun topBarHorizontalIs8dp() {
        assertEquals(8.dp, PageInsets.TOP_BAR_HORIZONTAL)
    }

    /**
     * 20dp 不是拍脑袋来的：顶栏 8dp + 48dp 返回按钮里 24dp 图标居中的内缩 12dp。
     * 这个等式一旦不成立，说明顶栏几何变了，说明文字的 20dp 就得跟着重算。
     */
    @Test
    fun contentHorizontalEqualsArrowGlyphLeftEdge() {
        val buttonBox = 48.dp
        val iconSize = 24.dp
        val glyphInset = (buttonBox - iconSize) / 2f
        assertEquals(
            PageInsets.TOP_BAR_HORIZONTAL + glyphInset,
            PageInsets.CONTENT_HORIZONTAL
        )
    }

    /** 说明文字不能比箭头更靠左（那就是之前 16dp 的毛病）。 */
    @Test
    fun contentIsNotLooserThanOldValue() {
        val oldValue = 16.dp
        assertEquals(true, PageInsets.CONTENT_HORIZONTAL > oldValue)
    }
}
