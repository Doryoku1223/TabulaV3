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
}
