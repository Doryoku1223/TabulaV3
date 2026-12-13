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
 * ## 哪几个值是「别处已有的同一个值」
 *
 * [Sheet] 与 [Accent] 跟深色档的卡片面 / 主动作面逐位相同，所以直接取
 * [ClassicDesign] 的深色实例，不再抄一遍十六进制 —— 那边改色这里自动跟上，
 * 不会出现「抽屉还是旧灰、卡片已经换了」这种半截迁移。
 * 其余几个值在别处没有同值同角色的出处，只能在这里定义。
 *
 * ## 页面上怎么写
 *
 * 原来写 `Color(0xFF1C1C1E)`，现在写 `LqViewerTone.Sheet`。
 */
object LqViewerTone {

    /** 信息抽屉 / OCR 浮层的底：深色档的卡片面（#1C1C1E），查看器里最亮的一档面。 */
    val Sheet = ClassicDesign.Dark.palette.surface

    /** 浮在照片上的胶囊底：近黑 62%（带透明度，底下的照片还看得见）。 */
    val Pill = Color(0xFF141416).copy(alpha = 0.62f)

    /**
     * 实况照片播放中的黄（r977）：查看器「⊙ LIVE」胶囊的激活态。
     *
     * 原先是 `LqIconTint.LiveYellow`（r976）。挪到这里是因为它唯一落在那枚胶囊上，
     * 而胶囊底 [Sheet] / [Pill] 都是本对象的成员 —— 一个小构件的两个颜色放一处，调的时候不用跨文件对照。
     * `LqIconTint` 则保持「分类图标色」的单一定位。
     */
    val LiveYellow = Color(0xFFFFD60A)

    /** 唯一强调色：金黄（信息面板的图标 / 小节标题 / 复制键，视频进度条已播段）。同深色档主动作面 #FFD54F。 */
    val Accent = ClassicDesign.Dark.palette.action

    /** 文字按钮的蓝（「收起」这类）：iOS 深色档，比 [LqColor.AccentBlue] 亮一档。 */
    val Link = Color(0xFF0A84FF)

    /**
     * 出错 / 危险的浅红（加载失败、播放错误）。比浅色档红亮，深底上才看得清。
     *
     * 与 `Theme.kt` 里 `ColorScheme` 的 `error`（也是 #FF6B6B）同值，但那是 Material 色槽、
     * 不在本 token 链上，也不保证永远同值 —— 所以这里独立一份，别当成同一个角色去合并。
     */
    val Danger = Color(0xFFFF6B6B)

    /** 行内「正常 / 已完成」的绿字。 */
    val ValueAccent = Color(0xFF9FE0B0)

    /** 行内正文：比纯白略灰，长段数字看着不刺眼。 */
    val Value = Color(0xFFF2F2F5)

    /**
     * 中性灰**面**（NAS 下滑提示条的底，压 0.85 透明度后配白字）。
     *
     * 别拿它当字色：全 App 的文字次要灰走 [LqColor.secondaryText]（浅 #666666 / 深 #B0B0B0），
     * #8E8E93 在两种底色上都不达小字 AA（r262 / r276 已全仓退役）。
     */
    val Neutral = Color(0xFF8E8E93)

    /** 视频控制栏渐层（上）。 */
    val ControlsGradientStart = Color(0xFF101113)

    /** 视频控制栏渐层（下）。 */
    val ControlsGradientEnd = Color(0xFF0B0C0E)
}
