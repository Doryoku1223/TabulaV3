package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * r271 / #81：引导 / 须知 / 个性化三页的「整页主题化」护栏。
 *
 * 这三页此前把背景写死纯白、主文字写死黑、次要文字写死 8E8E93，
 * 深色系统主题下会变成一块刺眼的白板；而且只改文字不改背景会更糟（白底白字）。
 * 所以这条测试钉住的是 **四个角色在深浅两套里一起换**，不是只换文字色。
 *
 * 次要文字复用 r262 的全 App 唯一一档（浅 666666 / 深 B0B0B0）：
 * 原来那档 8E8E93 在浅色背景上只有 2.92:1，低于小字 AA 4.5:1。
 *
 * r346 / A9 q2：底色与卡片**并入全 App 口径**（用户 2026-11-10 拍板），
 * 三页不再自带 `1A1A1A` / `2D2D2D` / `FFFFFF` / `F2F2F7` 一套，改为转发 `background` / `card`。
 * 所以本测试现在钉的是「三页与全 App 同源」——直接拿 token 对比，而不是写死字面量。
 */
class LqColorOnboardingTest {

    @Test
    fun `浅色并入全 App 口径_灰底白卡片黑字`() {
        assertEquals(LqColor.background(dark = false), LqColor.onboardingBackground(dark = false))
        assertEquals(LqColor.card(dark = false), LqColor.onboardingSheet(dark = false))
        // r951（Native）：暖白画布 + 玻璃面 + ink 主文字
        assertEquals(Color(0xFFF6F6F4), LqColor.onboardingBackground(dark = false))
        assertEquals(Color(0xFFFBFBFA), LqColor.onboardingSheet(dark = false))
        assertEquals(Color(0xFF111113), LqColor.onboardingTextPrimary(dark = false))
        assertEquals(LqColor.SecondaryTextLight, LqColor.onboardingTextSecondary(dark = false))
    }

    @Test
    fun `深色整页一起换_底色 0B0B0D 卡片 1E1E22_不再是自成一套的 1A1A1A 2D2D2D`() {
        assertEquals(LqColor.background(dark = true), LqColor.onboardingBackground(dark = true))
        assertEquals(LqColor.card(dark = true), LqColor.onboardingSheet(dark = true))
        assertEquals(Color(0xFF0B0B0D), LqColor.onboardingBackground(dark = true))
        assertEquals(Color(0xFF1E1E22), LqColor.onboardingSheet(dark = true))
        assertNotEquals(Color(0xFF1A1A1A), LqColor.onboardingBackground(dark = true))
        assertNotEquals(Color(0xFF2D2D2D), LqColor.onboardingSheet(dark = true))
        assertEquals(Color(0xFFF5F5F7), LqColor.onboardingTextPrimary(dark = true))
        assertEquals(LqColor.SecondaryTextDark, LqColor.onboardingTextSecondary(dark = true))

        // 这条最针对 #81：只改文字不改背景会白底白字，必须四个角色深浅都不同。
        val roles = listOf<Pair<String, (Boolean) -> Color>>(
            "background" to LqColor::onboardingBackground,
            "sheet" to LqColor::onboardingSheet,
            "primary" to LqColor::onboardingTextPrimary,
            "secondary" to LqColor::onboardingTextSecondary
        )
        roles.forEach { (name, role) ->
            assertNotEquals("深色下 $name 不能沿用浅色值", role(false), role(true))
        }
    }

    @Test
    fun `两套主题下文字对各自背景都过小字 AA`() {
        for (dark in listOf(false, true)) {
            val bg = LqColor.onboardingBackground(dark)
            val sheet = LqColor.onboardingSheet(dark)
            val primary = LqColor.onboardingTextPrimary(dark)
            val secondary = LqColor.onboardingTextSecondary(dark)
            assertTrue(
                "dark=$dark 主文字对整屏底 ${contrast(primary, bg)}",
                contrast(primary, bg) >= 4.5
            )
            assertTrue(
                "dark=$dark 主文字对卡片底 ${contrast(primary, sheet)}",
                contrast(primary, sheet) >= 4.5
            )
            assertTrue(
                "dark=$dark 次要文字对整屏底 ${contrast(secondary, bg)}",
                contrast(secondary, bg) >= 4.5
            )
            assertTrue(
                "dark=$dark 次要文字对卡片底 ${contrast(secondary, sheet)}",
                contrast(secondary, sheet) >= 4.5
            )
        }
    }

    @Test
    fun `次要文字不再用不达 AA 的那档 8E8E93`() {
        val stale = Color(0xFF8E8E93)
        assertNotEquals(stale, LqColor.onboardingTextSecondary(dark = false))
        assertNotEquals(stale, LqColor.onboardingTextSecondary(dark = true))
    }

    /** WCAG 2.1 相对亮度与对比度，与 LqDesignTokensTest 同一套算法。 */
    private fun contrast(fg: Color, bg: Color): Double {
        fun ch(v: Float) = v.toDouble().let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        fun luminance(c: Color) = 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        val a = luminance(fg)
        val b = luminance(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }
}
