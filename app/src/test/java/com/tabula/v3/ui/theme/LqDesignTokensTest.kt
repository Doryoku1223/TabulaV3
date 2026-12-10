package com.tabula.v3.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assert.assertTrue
import kotlin.math.pow

/**
 * r260：把散落的视觉常量收进 token，这条测试钉住"token 等于历史实测值"。
 *
 * 值不是随手写的：蓝是真机浅色下抠出来的 rgb(0,122,255)，圆角是各角色一直在用的那一档。
 * 谁要改档位，得先让这条测试红，再连同各页一起过一遍深浅两主题。
 */
class LqDesignTokensTest {

    @Test
    fun `强调色是唯一琥珀 B4791F_系统蓝退场`() {
        // r951（Native）：全 App 一个色相，选中态一律琥珀；系统蓝 #007AFF 不再出现。
        assertEquals(Color(0xFFB4791F), LqColor.AccentBlue)
    }

    @Test
    fun `圆角档位按角色固定`() {
        // r951（Native）：上游硬规则「8 与 24 之间不许出现任何圆角」——
        // chip/pill 收成胶囊，图片类瓦片落到 8，面板 26，弹层 28。
        assertEquals(NativeDesign.RadiusFull, LqRadius.Chip)
        assertEquals(NativeDesign.RadiusFull, LqRadius.Pill)
        assertEquals(NativeDesign.RadiusRibbon, LqRadius.Tile)
        assertEquals(NativeDesign.RadiusPanel, LqRadius.Panel)
        assertEquals(NativeDesign.RadiusHero, LqRadius.Sheet)
    }

    /**
     * 次要文字的唯一一档"过得到 AA 的"取值：浅色 666666 / 深色 B0B0B0，
     * 与主题层 LightColorScheme.onSurfaceVariant(666666) / DarkColorScheme.onSurfaceVariant(B0B0B0) 同值。
     *
     * 钉住它的原因是 App 里另有四套次要灰，其中主力那套 8E8E93 在浅色背景上只有 2.92:1，
     * 低于小字 AA 门槛 4.5:1 —— 谁要把 token 改成 8E8E93，这条测试要先红。
     */
    @Test
    fun `次要文字 token 等于主题层的两个值`() {
        assertEquals(Color(0xFF6E6E73), LqColor.SecondaryTextLight)
        assertEquals(Color(0xFF98989F), LqColor.SecondaryTextDark)
        assertEquals(LqColor.SecondaryTextLight, LqColor.secondaryText(dark = false))
        assertEquals(LqColor.SecondaryTextDark, LqColor.secondaryText(dark = true))
    }

    @Test
    fun `次要文字在两种主题下都不低于小字 AA 门槛`() {
        fun toColor(rgb: Int) = Color(
            red = ((rgb shr 16) and 0xFF) / 255f,
            green = ((rgb shr 8) and 0xFF) / 255f,
            blue = (rgb and 0xFF) / 255f
        )
        fun luminance(c: Color): Double {
            fun ch(v: Float) = (v.toDouble()).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        fun contrast(fg: Color, bgRgb: Int): Double {
            val a = luminance(fg)
            val b = luminance(toColor(bgRgb))
            return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        }

        assertTrue(
            "浅色 6E6E73 对暖白画布 F6F6F4 应 ≥ 4.5，实际 ${contrast(LqColor.SecondaryTextLight, 0xF6F6F4)}",
            contrast(LqColor.SecondaryTextLight, 0xF6F6F4) >= 4.5
        )
        assertTrue(
            "深色 98989F 对 0B0B0D 应 ≥ 4.5，实际 ${contrast(LqColor.SecondaryTextDark, 0x0B0B0D)}",
            contrast(LqColor.SecondaryTextDark, 0x0B0B0D) >= 4.5
        )
    }
}
