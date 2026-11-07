package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r260：视觉 token。放这里是为了让"改一档 = 全 App 一起改"，而不是 76 处各改各的。
 */
object LqColor {

    /**
     * 生效 / 选中态的蓝。真机浅色实测 rgb(0,122,255)。
     *
     * 不要改用 `MaterialTheme.colorScheme.primary` 代替它：那条路在 r255 上翻过一次车，
     * 真机浅色实测 primary 是近黑 rgb(55,55,56)，而未激活态灰是 rgb(102,102,102) ——
     * 只差一档灰度，等于没有状态（回收站顶栏那枚开关就是当时的现场）。
     */
    val AccentBlue = Color(0xFF007AFF)

    /**
     * r266：主动作的金黄。与 `TabulaColors.EyeGold` 同值（#FFD54F），
     * 收进 token 是为了让「主按钮 / 开关」只从这里取色，页面里不再出现金色字面量。
     * 与 [AccentBlue] 按角色分工：金黄＝主动作，蓝＝链接 / 生效态。
     */
    val PrimaryAction = Color(0xFFFFD54F)

    /**
     * r266：金黄底上的文字色。与 `TabulaColors.CatBlack` 同值（#1A1A1A）。
     * 白字压在 #FFD54F 上对比度只有 1.5:1，应用自己的金色按钮一律用黑字。
     */
    val OnPrimaryAction = Color(0xFF1A1A1A)

    /**
     * 次要文字的浅色档。与 `LightColorScheme.onSurfaceVariant` 同值（666666），
     * 对页面背景 F2F2F7 的对比度 5.15:1，过小字 AA（4.5:1）。
     */
    val SecondaryTextLight = Color(0xFF666666)

    /**
     * 次要文字的深色档。与 `DarkColorScheme.onSurfaceVariant` 同值（B0B0B0），
     * 对背景 1C1C1E 的对比度 7.85:1。
     */
    val SecondaryTextDark = Color(0xFFB0B0B0)

    /**
     * 次要文字按主题取值。
     *
     * 为什么不直接用 `MaterialTheme.colorScheme.onSurfaceVariant`：液态玻璃主题一旦启用
     * （`liquidGlassEnabled -> LiquidGlassColorScheme`）会把这一位换成 4A4A4A ——
     * 深色下对黑背景只有 1.92:1。目前实验室开关被强制 false，但这里不赌它一直是 false。
     */
    fun secondaryText(dark: Boolean): Color = if (dark) SecondaryTextDark else SecondaryTextLight

    /**
     * 组合作用域里的便捷取法：自己读当前主题，调用点不需要先拿 `isDarkTheme`。
     *
     * r262 用它把散落的 `LqColor.secondaryText()` 收成同一档 —— 那个值在浅色背景上只有 2.92:1，
     * 低于小字 AA 门槛；这里换成 666666（浅色 5.15:1）/ B0B0B0（深色 7.85:1）。
     */
    @androidx.compose.runtime.Composable
    fun secondaryText(): Color = secondaryText(LocalIsDarkTheme.current)
}
