package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * 把「页面级配色 token」的取值钉死在测试里。
 *
 * r305 立这条的初衷：同一角色在各页散着三档黑、两档浅背景，靠肉眼翻遍全 App 才发现漂移 ——
 * 所以用断言锁住，**改 token 就必须同时改测试**，等于强制过一遍「你是故意的吗」。
 *
 * **r951（Native 风格重构）**：取值整体切换到 `NativeDesign`（DESIGN.md §0）。这是一次**有意的**换肤：
 * - 画布从冷灰 `#F2F2F7` 换成暖白 `#F6F6F4`；深色从纯黑换成 `#0B0B0D`
 * - 主文字从纯黑/纯白换成 `#111113 / #F5F5F7`（纯黑压在暖白上会发硬）
 * - 强调色从系统蓝 `#007AFF` 换成唯一琥珀 `#B4791F`（上游「一个色相」硬规则）
 * - 主按钮从「浅色黑底白字」换成「glow 底 + ink 字」（两种外观一致）
 *
 * 断言仍然钉**具体值**，不是「等于 NativeDesign.xxx」——否则 token 被改错时测试会跟着一起错。
 */
class LqColorTokenTest {

    // ===== 画布与文字 =====

    @Test
    fun `页面底色_浅色暖白 F6F6F4_深色 0B0B0D`() {
        assertEquals(Color(0xFFF6F6F4), LqColor.background(dark = false))
        assertEquals(Color(0xFF0B0B0D), LqColor.background(dark = true))
    }

    @Test
    fun `页面底色不再用旧的两档冷灰与纯黑`() {
        assertNotEquals(Color(0xFFF2F2F7), LqColor.background(dark = false))
        assertNotEquals(Color.Black, LqColor.background(dark = true))
    }

    @Test
    fun `主文字_浅色 111113_深色 F5F5F7`() {
        assertEquals(Color(0xFF111113), LqColor.primaryText(dark = false))
        assertEquals(Color(0xFFF5F5F7), LqColor.primaryText(dark = true))
    }

    @Test
    fun `主文字不再用纯黑或纯白`() {
        assertNotEquals(Color.Black, LqColor.primaryText(dark = false))
        assertNotEquals(Color.White, LqColor.primaryText(dark = true))
    }

    @Test
    fun `次要文字_浅色 6E6E73_深色 98989F`() {
        assertEquals(Color(0xFF6E6E73), LqColor.secondaryText(dark = false))
        assertEquals(Color(0xFF98989F), LqColor.secondaryText(dark = true))
        assertEquals(LqColor.secondaryText(dark = false), LqColor.SecondaryTextLight)
        assertEquals(LqColor.secondaryText(dark = true), LqColor.SecondaryTextDark)
    }

    // ===== 面板与填充 =====

    @Test
    fun `卡片_浅色是玻璃压画布的读色 FBFBFA_深色 1E1E22`() {
        assertEquals(Color(0xFFFBFBFA), LqColor.card(dark = false))
        assertEquals(Color(0xFF1E1E22), LqColor.card(dark = true))
    }

    @Test
    fun `抬升卡片与卡片同值_不再多一档深灰`() {
        assertEquals(LqColor.card(dark = false), LqColor.cardElevated(dark = false))
        assertEquals(LqColor.card(dark = true), LqColor.cardElevated(dark = true))
    }

    @Test
    fun `卡内填充走 well_浅色 ECECE9_深色 2A2A2E`() {
        assertEquals(Color(0xFFECECE9), LqColor.fillOnCard(dark = false))
        assertEquals(Color(0xFF2A2A2E), LqColor.fillOnCard(dark = true))
        assertEquals(LqColor.fillOnCard(dark = false), LqColor.controlTrack(dark = false))
        assertEquals(LqColor.fillOnCard(dark = true), LqColor.controlTrack(dark = true))
        assertEquals(LqColor.fillOnCard(dark = false), LqColor.inputFill(dark = false))
        assertEquals(LqColor.fillOnCard(dark = true), LqColor.inputFill(dark = true))
    }

    @Test
    fun `强填充比 well 再深一档`() {
        assertEquals(Color(0xFFE4E4E0), LqColor.fillStrong(dark = false))
        assertEquals(Color(0xFF323236), LqColor.fillStrong(dark = true))
        assertNotEquals(LqColor.fillOnCard(dark = false), LqColor.fillStrong(dark = false))
    }

    @Test
    fun `搜索框描边取 hairline_比填充深`() {
        assertEquals(Color(0xFFDCDCD8), LqColor.fieldBorder(dark = false))
        assertEquals(Color(0xFF303034), LqColor.fieldBorder(dark = true))
        assertNotEquals(LqColor.fillStrong(dark = false), LqColor.fieldBorder(dark = false))
        assertNotEquals(LqColor.fillStrong(dark = true), LqColor.fieldBorder(dark = true))
    }

    @Test
    fun `分隔线取 hairline`() {
        assertEquals(Color(0xFFDCDCD8), LqColor.divider(dark = false))
        assertEquals(Color(0xFF303034), LqColor.divider(dark = true))
    }

    // ===== 强调色与主按钮 =====

    @Test
    fun `强调色是唯一琥珀_不再是系统蓝`() {
        assertEquals(Color(0xFFB4791F), LqColor.AccentBlue)
        assertNotEquals(Color(0xFF007AFF), LqColor.AccentBlue)
    }

    @Test
    fun `主按钮底是 glow_两种外观都一样`() {
        assertEquals(Color(0xFFF2C97A), LqColor.actionSurface(dark = false))
        assertEquals(Color(0xFFF3CB84), LqColor.actionSurface(dark = true))
    }

    @Test
    fun `主按钮上的字是 ink_不在琥珀上写白字`() {
        assertEquals(Color(0xFF111113), LqColor.onActionSurface(dark = false))
        assertEquals(Color(0xFF111113), LqColor.onActionSurface(dark = true))
        assertNotEquals(Color.White, LqColor.onActionSurface(dark = false))
    }

    // ===== 成对的前景／背景 =====

    @Test
    fun `反色按钮底是玻璃面_前景是 ink`() {
        assertEquals(LqColor.card(dark = false), LqColor.elevatedControl(dark = false))
        assertEquals(LqColor.card(dark = true), LqColor.elevatedControl(dark = true))
        assertEquals(LqColor.primaryText(dark = false), LqColor.onElevatedControl(dark = false))
        assertEquals(LqColor.primaryText(dark = true), LqColor.onElevatedControl(dark = true))
    }

    @Test
    fun `反色浮层_浅色主题下是深底`() {
        assertEquals(Color(0xFF111113), LqColor.inverseSurface(dark = false))
        assertEquals(Color(0xFF26262A), LqColor.inverseSurface(dark = true))
    }
}
