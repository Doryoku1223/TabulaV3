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

    // ---- r379（用户 2026-11-11 三拍板）：
    //      Q1「两页都归一到 20dp 基准」⇒ 图库页 + 卡片页顶栏可见墨迹 20/20；
    //      Q2「选择模式不跟着右移」⇒ 正常模式的 end 补偿不许渗进选择模式；
    //      Q3「选择模式本轮一并修到 20dp」⇒ 图库选择模式两端也归一。
    //      ③C1：NAS 段头刷新钮右移，与「N 个图集」右缘同线。

    /** 44dp chip 里 24dp 图标 ⇒ 图标盒距 chip 边缘 10dp。这是 ActionIconButton 的事实。 */
    private val chipHalfMargin = (44.dp - 24.dp) / 2f

    @Test
    fun settingsGlyphInsetIs2_38dp() {
        assertEquals(2.38f, PageInsets.SETTINGS_GLYPH_INSET.value, 0.001f)
    }

    /**
     * 图库页 / 卡片页正常模式：end padding + chip 半留白 + 齿轮 path 内缩 = 20dp。
     * 实测基线 end=20dp 时墨迹距右 32.38dp ⇒ 要左移 padding 12.38dp 才落到 20dp。
     */
    @Test
    fun actionEndPaddingLandsSettingsGlyphOnContentEdge() {
        assertEquals(
            PageInsets.CONTENT_HORIZONTAL.value,
            (PageInsets.TOP_BAR_END_ACTION + chipHalfMargin +
                PageInsets.SETTINGS_GLYPH_INSET).value,
            0.01f
        )
    }

    /** 正常模式的 end 补偿必须比选择模式更松（Q2：选择模式不跟着右移，它自己另有取值）。 */
    @Test
    fun actionEndIsLooserThanSelectionEnd() {
        assertEquals(true, PageInsets.TOP_BAR_END_ACTION > PageInsets.TOP_BAR_END_SELECTION)
    }

    @Test
    fun galleryTitleOffsetCancelsBearing() {
        assertEquals(0.dp, PageInsets.GALLERY_TITLE_GLYPH_INSET + PageInsets.GALLERY_TITLE_OFFSET)
    }

    @Test
    fun galleryTitleVisibleInkLeftEqualsContentEdge() {
        assertEquals(
            PageInsets.CONTENT_HORIZONTAL.value,
            (PageInsets.CONTENT_HORIZONTAL + PageInsets.GALLERY_TITLE_GLYPH_INSET +
                PageInsets.GALLERY_TITLE_OFFSET).value,
            0.01f
        )
    }

    /** 日期模式文案恒为 "yyyy MMM"，首位永远是「2」⇒ bearing 是定值，可以精确抵消。 */
    @Test
    fun deckDateOffsetCancelsBearing() {
        assertEquals(0.dp, PageInsets.DECK_DATE_GLYPH_INSET + PageInsets.DECK_DATE_OFFSET)
    }

    /**
     * 索引模式首位数字 bearing 实测 1.333dp（3/4/7，墨迹左 56px）…3.619dp（1，62px）——
     * 等宽数字里「1」最窄，居中后左留白最大。单个固定 offset 不可能让每个索引都正好 20dp，
     * 取中值使最大误差最小：(56+62)/2 − 52.5 = 6.5px = 2.476dp。
     */
    @Test
    fun deckIndexOffsetIsMidRangeOfMeasuredDigitBearings() {
        val min = 1.333f
        val max = 3.619f
        assertEquals((min + max) / 2f, -PageInsets.DECK_INDEX_OFFSET.value, 0.001f)
    }

    /** 残差上限 1.15dp（≈3px @420dpi）。这条是「已知残差」的看门狗，别把它放宽到 2dp 以上。 */
    @Test
    fun deckIndexResidualStaysWithin1_15dp() {
        val offset = -PageInsets.DECK_INDEX_OFFSET.value
        val worst = maxOf(Math.abs(offset - 1.333f), Math.abs(3.619f - offset))
        assertEquals(true, worst <= 1.15f)
    }

    /** 残差再大也不许退回 r306 之前「小字比基准线更靠左」的老毛病（当时是 16dp）。 */
    @Test
    fun deckIndexWorstCaseStillRightOfOld16dpDefect() {
        val offset = -PageInsets.DECK_INDEX_OFFSET.value
        val leftmost = PageInsets.CONTENT_HORIZONTAL.value - (offset - 1.333f)
        assertEquals(true, leftmost > 16f)
    }

    /**
     * 图库选择模式左端：start 回到 8dp + 48dp 按钮里 24dp Close（path 内缩 5dp）− 5dp offset
     * ⇒ 可见笔画左缘 8 + 12 + 5 − 5 = 20dp，与四清单选择模式（r376）同一条线。
     */
    @Test
    fun gallerySelectionCloseVisibleInkLeftEqualsContentEdge() {
        val visibleGlyphLeft = PageInsets.TOP_BAR_HORIZONTAL +
            (48.dp - 24.dp) / 2f +
            PageInsets.CLOSE_GLYPH_INSET +
            PageInsets.CLOSE_OFFSET
        assertEquals(PageInsets.CONTENT_HORIZONTAL.value, visibleGlyphLeft.value, 0.01f)
    }

    /**
     * 图库选择模式右端：末尾「操作」TextButton 横向内缩 14dp
     * （M3 contentPadding 12dp + minWidth 58dp 居中补的 2dp）+「作」右 bearing 1.05dp。
     */
    @Test
    fun selectionEndPaddingLandsTrailingTextOnContentEdge() {
        assertEquals(
            PageInsets.CONTENT_HORIZONTAL.value,
            (PageInsets.TOP_BAR_END_SELECTION + PageInsets.SELECTION_TEXT_BUTTON_INSET +
                PageInsets.SELECTION_TRAILING_GLYPH_INSET).value,
            0.01f
        )
    }

    /**
     * ③C1：段头 Row 两端 16dp。刷新钮 32dp 点击盒里 18dp 图标 ⇒ 半留白 7dp，
     * 加齿轮 path 内缩 2.9dp = 9.9dp；副标题「集」右 bearing 只有 1.14dp。
     * 右移 8.76dp 后两条右缘重合。
     */
    @Test
    fun nasRefreshOffsetAlignsRefreshInkWithSubtitleInk() {
        val refreshInset = (32.dp - 18.dp) / 2f + PageInsets.NAS_REFRESH_GLYPH_INSET
        assertEquals(
            PageInsets.SECTION_SUBTITLE_GLYPH_INSET.value,
            (refreshInset - PageInsets.NAS_REFRESH_OFFSET).value,
            0.01f
        )
    }

    /** 右移之后 32dp 点击盒仍在屏内（16 − 8.76 = 7.24dp 离屏缘），不许把点击区推出屏幕。 */
    @Test
    fun nasRefreshTouchBoxStaysOnScreen() {
        val sectionPadding = 16.dp
        assertEquals(true, (sectionPadding - PageInsets.NAS_REFRESH_OFFSET).value > 0f)
    }
}
