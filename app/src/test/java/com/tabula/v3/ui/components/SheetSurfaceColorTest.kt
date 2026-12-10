package com.tabula.v3.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.NativeDesign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r593 护栏：弹层底色在深色下必须是暗底。
 *
 * 报障：夜间模式 → 整理范围 → 时间，折叠的年份行（2025/2024/2023）文字看不清，小字最糟。
 * 根因是 `lqSheetColor` 对深色也返回白底，而弹层文字一律是 `primaryText(dark)`＝白、
 * 小字是 `secondaryText()`＝浅灰 ⇒ 白底白字。
 *
 * 这条会随 token 一起被 5 个调用点复用（月份下钻 / 图集选择 / 图集页弹层 /
 * 设置页三个弹窗 / 通用确认框），所以钉死在 token 层，别去逐页调文字色。
 */
class SheetSurfaceColorTest {

    private fun contrast(fg: Color, bg: Color): Double {
        val a = fg.luminance().toDouble() + 0.05
        val b = bg.luminance().toDouble() + 0.05
        return if (a > b) a / b else b / a
    }

    @Test
    fun darkSheetCompositesToDarkSurface() {
        val sheet = sheetSurfaceColor(isDark = true, glassEnabled = true)
            .compositeOver(LqColor.background(dark = true))
        assertTrue(
            "深色弹层合成后必须是暗底（原 bug 是 White 0.72），实测亮度 ${sheet.luminance()}",
            sheet.luminance() < 0.10f
        )
    }

    @Test
    fun darkSheetKeepsPrimaryAndSmallTextReadable() {
        val sheet = sheetSurfaceColor(true, true).compositeOver(LqColor.background(true))
        val primary = LqColor.primaryText(dark = true)
        val small = LqColor.secondaryText(dark = true)
        assertTrue(
            "深色弹层主文字要过 AA，实测 ${contrast(primary, sheet)}:1",
            contrast(primary, sheet) >= 7.0
        )
        assertTrue(
            "深色弹层小字（年份行第二行用的就是这档）要过 AA 4.5:1，实测 ${contrast(small, sheet)}:1",
            contrast(small, sheet) >= 4.5
        )
    }

    @Test
    fun darkSheetWithGlassOffFallsBackToCardColor() {
        assertEquals(NativeDesign.glassOpaque(true), sheetSurfaceColor(isDark = true, glassEnabled = false))
    }

    @Test
    fun lightSheetStaysLightAndDarkTextReadable() {
        val sheet = sheetSurfaceColor(false, true).compositeOver(LqColor.background(false))
        assertTrue("浅色弹层必须仍是亮底，实测亮度 ${sheet.luminance()}", sheet.luminance() > 0.80f)
        assertTrue(
            "浅色弹层上黑字要过 AA，实测 ${contrast(Color.Black, sheet)}:1",
            contrast(Color.Black, sheet) >= 7.0
        )
    }
}
