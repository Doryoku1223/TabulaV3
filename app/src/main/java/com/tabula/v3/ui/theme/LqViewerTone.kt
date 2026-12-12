package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r968：**查看器族的固定深色色板**。
 *
 * ## 为什么不能放进 `LqPalette`
 *
 * [LqPalette] 是「一套明暗里的角色」——浅色实例和深色实例各一份，页面按当前明暗取值。
 * 查看器的信息抽屉 / OCR 浮层 / 手势提示条**永远是深色**（照片是暗底，浅色面板会把画面糊掉，
 * 也是 iOS 的既有观感）。把它们的值塞进调色板，就等于在浅色实例里也写一份深色值 ——
 * 下一个看到 `palette.sheet = #1C1C1E` 的浅色实例的人一定会以为写错了。
 *
 * 所以单独一个对象，**不分明暗**，谁要用谁直接取。
 *
 * ## 这一轮只做了归档
 *
 * 9 个值都是从 `MediaInfoSheet` / `ViewerViewChrome` / `ViewerSwipeHints` / `RemoteViewerPage`
 * 原样搬来的，逐位相同（`Pill` 连 `alpha = 0.62f` 一起搬），所以**零观感变化**。
 * 页面上原来写 `Color(0xFF1C1C1E)`，现在写 `LqViewerTone.Sheet`。
 */
object LqViewerTone {

    /** 信息抽屉 / OCR 浮层的底。深色查看器里最亮的一档面。#1C1C1E。 */
    val Sheet = Color(0xFF1C1C1E)

    /** 浮在照片上的胶囊底：近黑 62%（带透明度，底下的照片还看得见）。 */
    val Pill = Color(0xFF141416).copy(alpha = 0.62f)

    /** 唯一强调色：金黄色（信息面板的图标 / 小节标题 / 复制键，视频进度条已播段）。 */
    val Accent = Color(0xFFFFD54F)

    /** 文字按钮的蓝（「收起」这类）：iOS 深色档，比 [LqColor.AccentBlue] 亮一档。 */
    val Link = Color(0xFF0A84FF)

    /** 出错 / 危险的浅红（加载失败、播放错误）。比浅色档红亮，深底上才看得清。 */
    val Danger = Color(0xFFFF6B6B)

    /** 行内「正常 / 已完成」的绿字。 */
    val ValueAccent = Color(0xFF9FE0B0)

    /** 行内正文：比纯白略灰，长段数字看着不刺眼。 */
    val Value = Color(0xFFF2F2F5)

    /** 次要灰（NAS 下滑提示条的底）。 */
    val Muted = Color(0xFF8E8E93)

    /** 视频控制栏渐层（上）。 */
    val ControlsGradientStart = Color(0xFF101113)

    /** 视频控制栏渐层（下）。 */
    val ControlsGradientEnd = Color(0xFF0B0C0E)
}
