package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r953：图标 / 强调色的**唯一色板**（iOS 系统色系）。
 *
 * ## 为什么单独一个对象，而不是并进 LqPalette
 *
 * [LqPalette] 回答的是「这一屏的**面**和**字**是什么颜色」（canvas / surface / ink…），
 * 每个角色全 App 只有一个值。而这套是**分类色**：设置页每行图标各有一种色相
 * （网络=橙、存储=绿、隐私=靛蓝…），合并成一个值会让 12 类图标全变同色。
 *
 * 所以它们是「并列的多值」而不是「角色」，单独成表 —— 但**仍然集中一处**：
 * 改色相、调饱和度、或者将来做「单色模式」，只动这个文件。
 *
 * ## 现在只做了归档，没改任何取值
 *
 * 12 个值都是从 `SettingsRowEnv` 等处原样搬来的，逐值相同 ⇒ 零观感变化。
 * 页面上原来写 `iconTint = Color(0xFF5E5CE6) // Indigo`，现在写
 * `iconTint = LqIconTint.Indigo`，注释里那个色名变成了代码。
 */
object LqIconTint {
    /** iOS 系统靛蓝（网络、隐私、小组件引导）。 */
    val Indigo = Color(0xFF5E5CE6)

    /** iOS 系统靛蓝紫（与 [Indigo] 不同值，是另一档，保留原值）。 */
    val IndigoPurple = Color(0xFF667EEA)

    /** iOS 系统橙（通知、通用）。 */
    val Orange = Color(0xFFFF9F0A)

    /** iOS 系统橙黄（比 [Orange] 更红一档）。 */
    val Amber = Color(0xFFFF9500)

    /** iOS 系统绿（存储、备份）。 */
    val Green = Color(0xFF30D158)

    /** iOS 浅色档绿（与 [Green] 不同值，历史遗留两档，保留原值）。 */
    val GreenAlt = Color(0xFF34C759)

    /** iOS 系统天蓝（外观、显示）。 */
    val Sky = Color(0xFF64D2FF)

    /** iOS 系统紫（高级功能）。 */
    val Purple = Color(0xFFBF5AF2)

    /**
     * iOS 紫的浅一档（r977）：教程页演示图集卡片的第四个色块。
     *
     * 与 [Purple]（#BF5AF2）不是一档，合并会把演示卡片上那一块紫调深 —— 它是并列的第二个紫，
     * 不是同一个角色的另一份。
     */
    val PurpleAlt = Color(0xFFAF52DE)

    /** 珊瑚橙（品牌强调，非 iOS 标准色）。 */
    val Coral = Color(0xFFFF6B35)

    /** iOS 深色档红（危险动作）。 */
    val Red = Color(0xFFFF453A)

    /** iOS 浅色档红（危险动作）。 */
    val RedAlt = Color(0xFFFF3B30)

    /** iOS 洋红（极少用，保留原值）。 */
    val Pink = Color(0xFFFF2D55)

    /** 图集没有自定义颜色时的兜底封面色（靛蓝一档，非 iOS 标准色）。 */
    val AlbumFallback = Color(0xFF7986CB)

    /**
     * 视频行图标的天蓝（r975）：统计页「视频」那一行专用。
     *
     * 与 [Sky]（#64D2FF）不是一档：这一档更深、在白底上与绿 / 橙图标同一明度带，
     * 真机上一眼看得出「这是视频」。逐位搬自 `StatisticsScreen` 原字面量。
     */
    val VideoBlue = Color(0xFF32ADE6)

    /**
     * iOS 实况照片激活态的黄（r976）：查看器「⊙ LIVE」胶囊播放中那一档。
     *
     * 与 [Amber]（#FF9500）/ [Orange]（#FF9F0A）都不是一档：这一档更亮更黄，
     * 压在 62% 近黑胶囊上才看得出「正在播」。逐位搬自 `LivePhotoBadge` 原字面量。
     */
    val LiveYellow = Color(0xFFFFD60A)
}

/** 值为 0xRRGGBB → 色板成员的映射（供源码迁移脚本与测试核对用）。 */
internal val LqIconTint.byHex: Map<Long, String>
    get() = mapOf(
        0xFF5E5CE6 to "Indigo",
        0xFF667EEA to "IndigoPurple",
        0xFFFF9F0A to "Orange",
        0xFFFF9500 to "Amber",
        0xFF30D158 to "Green",
        0xFF34C759 to "GreenAlt",
        0xFF64D2FF to "Sky",
        0xFFBF5AF2 to "Purple",
        0xFFFF6B35 to "Coral",
        0xFFFF453A to "Red",
        0xFFFF3B30 to "RedAlt",
        0xFFFF2D55 to "Pink",
        0xFF7986CB to "AlbumFallback",
        0xFF32ADE6 to "VideoBlue",
        0xFFFFD60A to "LiveYellow",
        0xFFAF52DE to "PurpleAlt"
    )
