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

    // ---- r307：用户改口「精确贴图标」+ 追加「顶部图标左右一致、小字也一致」，
    //      并进一步拍板「连可见笔画也要严丝合缝」→ 路线 A（抵消内缩，不动箭头形状）。

    @Test
    fun topBarEndToggleIs11_3dp() {
        assertEquals(11.3f, PageInsets.TOP_BAR_END_TOGGLE.value, 0.001f)
    }

    /** Material `ArrowBack` 的 path 在 24dp viewport 里从 x=4 画到 x=20，内缩 4dp。 */
    @Test
    fun arrowBackGlyphInsetIs4dp() {
        assertEquals(4.dp, PageInsets.ARROW_BACK_GLYPH_INSET)
    }

    /** offset 必须**正好**抵消 path 内缩，多一点少一点都会让笔画离开 20dp 基准线。 */
    @Test
    fun arrowBackOffsetCancelsMaterialGlyphInset() {
        assertEquals(
            0.dp,
            PageInsets.ARROW_BACK_GLYPH_INSET + PageInsets.ARROW_BACK_OFFSET
        )
    }

    /** 抵消后，左箭头**可见笔画**左缘 = 8 + (48−24)/2 + 4 − 4 = 20dp = 小字左缘。 */
    @Test
    fun arrowVisibleGlyphLeftEdgeEqualsContentEdge() {
        val buttonBox = 48.dp
        val iconBox = 24.dp
        val visibleGlyphLeft = PageInsets.TOP_BAR_HORIZONTAL +
            (buttonBox - iconBox) / 2f +
            PageInsets.ARROW_BACK_GLYPH_INSET +
            PageInsets.ARROW_BACK_OFFSET
        assertEquals(
            PageInsets.CONTENT_HORIZONTAL.value,
            visibleGlyphLeft.value,
            0.01f
        )
    }

    /**
     * 右侧切换图标：`34dp` 点击盒里 `20dp` 图标盒，`ModeIcon` 只画 83% 内盒（16.6dp）。
     * 可见笔画距右 = end padding + (34 − 20×0.83)/2 = 11.3 + 8.7 = 20dp = 小字右缘。
     */
    @Test
    fun toggleVisibleGlyphRightEdgeEqualsContentEdge() {
        val clickBox = 34.dp
        val iconBox = 20.dp
        val visibleRatio = 0.83f
        val visibleGlyphInset = (clickBox - iconBox * visibleRatio) / 2f
        assertEquals(
            PageInsets.CONTENT_HORIZONTAL.value,
            (PageInsets.TOP_BAR_END_TOGGLE + visibleGlyphInset).value,
            0.01f
        )
    }
}
