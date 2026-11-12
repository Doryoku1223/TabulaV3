package com.tabula.v3.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r464：玻璃强度（iOS 27 N5 滑块）映射的锚点单测——r451 留白「滑块极值未验」的代码侧补齐。
 *
 * 锚点来源：
 * - intensity=50（默认档）的浅色 tintAlpha=0.08 是 **r450 真机验收过的通透度**，不许漂；
 * - intensity=0 = ultra clear（0.03）、100 = fully tinted（0.34）是 r451 的分段设计。
 * 改任何映射参数导致这些锚点变化 ⇒ 必须先真机重验再改断言。
 */
class GlassIntensityMappingTest {

    @Test
    fun `默认档 50 浅色落在 r450 验收过的 0_08`() {
        assertEquals(0.08f, glassTintAlpha(glassIntensityNormalized(50), isDarkTheme = false), 1e-4f)
    }

    @Test
    fun `默认档 50 深色加 0_02 补偿`() {
        assertEquals(0.10f, glassTintAlpha(glassIntensityNormalized(50), isDarkTheme = true), 1e-4f)
    }

    @Test
    fun `极值 0 是 ultra clear 0_03`() {
        assertEquals(0.03f, glassTintAlpha(glassIntensityNormalized(0), isDarkTheme = false), 1e-4f)
    }

    @Test
    fun `极值 100 是 fully tinted 0_34`() {
        assertEquals(0.34f, glassTintAlpha(glassIntensityNormalized(100), isDarkTheme = false), 1e-4f)
    }

    @Test
    fun `强度归一越界被 coerce`() {
        assertEquals(0f, glassIntensityNormalized(-5), 1e-6f)
        assertEquals(1f, glassIntensityNormalized(150), 1e-6f)
        assertEquals(0.5f, glassIntensityNormalized(50), 1e-6f)
    }

    @Test
    fun `分段映射在默认档两侧线性无跳变`() {
        // 49 与 51 分别取两侧线性段的端点值，差应小于段长的 1%（无跳变）。
        val left = glassTintAlpha(glassIntensityNormalized(49), isDarkTheme = false)
        val right = glassTintAlpha(glassIntensityNormalized(51), isDarkTheme = false)
        assertTrue(Math.abs(right - left) < 0.01f)
    }

    @Test
    fun `N11 翻明暗只翻转色相不改 alpha`() {
        // 注：sRGB Color 构造时 alpha 会量化到 8bit（0.08f → 20/255），故 alpha 用
        // 「与 base 一致」的相对断言，不锚字面量（r464 首跑踩坑）。
        val base = Color(1f, 1f, 1f, 0.08f)
        val dark = glassAdaptiveTint(base, contentLuma = 0.8f)
        assertEquals(0f, dark.red, 1e-4f)
        assertEquals(base.alpha, dark.alpha, 1e-4f)
        val bright = glassAdaptiveTint(base, contentLuma = 0.2f)
        assertEquals(1f, bright.red, 1e-4f)
        assertEquals(base.alpha, bright.alpha, 1e-4f)
    }

    @Test
    fun `N11 未判定时原样返回`() {
        val base = Color(0.5f, 0.5f, 0.5f, 0.1f)
        assertEquals(base, glassAdaptiveTint(base, contentLuma = null))
    }
}
