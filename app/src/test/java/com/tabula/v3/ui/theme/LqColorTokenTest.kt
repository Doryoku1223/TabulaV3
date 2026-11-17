package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * r305：把「页面级配色 token」的取值钉死在测试里。
 *
 * 为什么值得为此写单测：2026-11-08 审计发现同一角色在各页散着三档黑（纯黑 / `CatBlack` #1A1A1A /
 * `#1C1C1E`）与两档浅背景（`#F2F2F7` / `WarmWhite` #FAF9F7）。用户 22:0x 拍板**「以多数页为准」**
 * 之后，本轮把 143 处三元式换成了 token。取值一旦被人手滑改动，满屏都会跟着变，
 * 而这种漂移只有肉眼翻遍全 App 才发现 —— 所以用断言把它锁住，改这里就必须同时改测试，
 * 等于强制过一遍「你是故意的吗」。
 *
 * 注意：`Color` 在 JVM 单测里可用（inline value class，不依赖 Android 运行时）。
 */
class LqColorTokenTest {

    // ===== 拍板归一的两档：这两条是「少数派改成多数派」的落点 =====

    @Test
    fun `页面底色_浅色是 F2F2F7_深色是纯黑`() {
        assertEquals(Color(0xFFF2F2F7), LqColor.background(dark = false))
        assertEquals(Color.Black, LqColor.background(dark = true))
    }

    @Test
    fun `页面底色不再用 WarmWhite_FAF9F7`() {
        assertNotEquals(Color(0xFFFAF9F7), LqColor.background(dark = false))
    }

    @Test
    fun `主文字_浅色纯黑_深色纯白`() {
        assertEquals(Color.Black, LqColor.primaryText(dark = false))
        assertEquals(Color.White, LqColor.primaryText(dark = true))
    }

    @Test
    fun `主文字不再用 CatBlack_1A1A1A 或 1C1C1E`() {
        assertNotEquals(Color(0xFF1A1A1A), LqColor.primaryText(dark = false))
        assertNotEquals(Color(0xFF1C1C1E), LqColor.primaryText(dark = false))
    }

    // ===== 逐位沿用替换前取值的角色：改动即代表一次有意的观感调整 =====

    @Test
    fun `卡片_浅色纯白_深色 1C1C1E`() {
        assertEquals(Color.White, LqColor.card(dark = false))
        assertEquals(Color(0xFF1C1C1E), LqColor.card(dark = true))
    }

    @Test
    fun `抬升卡片_深色比卡片亮一档_2C2C2E`() {
        assertEquals(Color.White, LqColor.cardElevated(dark = false))
        assertEquals(Color(0xFF2C2C2E), LqColor.cardElevated(dark = true))
    }

    @Test
    fun `卡内填充与深色抬升卡片同值_浅色回落 F2F2F7`() {
        assertEquals(Color(0xFFF2F2F7), LqColor.fillOnCard(dark = false))
        assertEquals(Color(0xFF2C2C2E), LqColor.fillOnCard(dark = true))
    }

    @Test
    fun `强填充_浅色比卡内填充再深一档 E5E5EA`() {
        assertEquals(Color(0xFFE5E5EA), LqColor.fillStrong(dark = false))
        assertEquals(Color(0xFF2C2C2E), LqColor.fillStrong(dark = true))
    }

    /** r596：搜索框描边必须比自己的填充再深一档，且比页面底色深 —— 否则「框」看不见。 */
    @Test
    fun `搜索框描边_比填充与页面底都深一档`() {
        assertEquals(Color(0xFFD1D1D6), LqColor.fieldBorder(dark = false))
        assertEquals(Color(0xFF3A3A3C), LqColor.fieldBorder(dark = true))
        // 浅色：描边必须比填充（E5E5EA）深，否则描边等于没画
        assertNotEquals(LqColor.fillStrong(dark = false), LqColor.fieldBorder(dark = false))
        // 深色：描边必须比填充（2C2C2E）亮，否则画在深底上同样看不见
        assertNotEquals(LqColor.fillStrong(dark = true), LqColor.fieldBorder(dark = true))
    }

    @Test
    fun `分隔线与开关轨道在浅色不同档_深色同属灰阶`() {
        assertEquals(Color(0xFFE5E5EA), LqColor.divider(dark = false))
        assertEquals(Color(0xFF38383A), LqColor.divider(dark = true))
        assertEquals(Color(0xFFE5E5EA), LqColor.controlTrack(dark = false))
        assertEquals(Color(0xFF3A3A3C), LqColor.controlTrack(dark = true))
        assertEquals(Color(0xFFF2F2F7), LqColor.inputFill(dark = false))
        assertEquals(Color(0xFF3A3A3C), LqColor.inputFill(dark = true))
    }

    // ===== 成对的前景／背景：两档必须互相反色，否则会出现白底白字 =====

    @Test
    fun `反色按钮底与前景始终互为对比色`() {
        assertEquals(Color.White, LqColor.elevatedControl(dark = false))
        assertEquals(Color(0xFF1A1A1A), LqColor.onElevatedControl(dark = false))
        assertEquals(Color(0xFF2D2D2D), LqColor.elevatedControl(dark = true))
        assertEquals(Color.White, LqColor.onElevatedControl(dark = true))
    }

    @Test
    fun `金黄主按钮深色用金底黑字_浅色用黑底白字`() {
        assertEquals(Color(0xFF1A1A1A), LqColor.actionSurface(dark = false))
        assertEquals(Color.White, LqColor.onActionSurface(dark = false))
        assertEquals(Color(0xFFFFD54F), LqColor.actionSurface(dark = true))
        assertEquals(Color(0xFF1A1A1A), LqColor.onActionSurface(dark = true))
    }

    @Test
    fun `反色浮层_浅色主题下是深底`() {
        assertEquals(Color(0xFF1C1C1E), LqColor.inverseSurface(dark = false))
        assertEquals(Color(0xFF2C2C2E), LqColor.inverseSurface(dark = true))
    }
}
