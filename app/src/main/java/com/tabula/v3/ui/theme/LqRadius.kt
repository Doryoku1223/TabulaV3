package com.tabula.v3.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * r260：圆角档位，按角色命名而不是按数值。
 *
 * 收这个的原因：重复清单底部胶囊的代码注释写着"与整理范围页 ScopeChip 同一套视觉（圆角 + 浅色底）"，
 * 实际一个 20dp 一个 10dp —— 声称对齐却没有对齐。现在两边都取 [Chip]。
 */
object LqRadius {

    /** 行内标签：胶囊（上游：chip 一律做成 full）。 */
    val Chip = NativeDesign.RadiusFull

    /** 宫格瓦片封面 —— 归入「行内图片」档 8dp（上游硬规则：8 与 24 之间不许出现任何圆角）。 */
    val Tile = NativeDesign.RadiusRibbon

    /** 浮在画面上的胶囊外壳：信息胶囊、分享胶囊。 */
    val Pill = NativeDesign.RadiusFull

    /** 列表面板 / 卡片。 */
    val Panel = NativeDesign.RadiusPanel

    /** hero / 图表面板。 */
    val HeroPanel = NativeDesign.RadiusHero

    /** 弹层：对话框、底部抽屉。 */
    val Sheet = NativeDesign.RadiusHero

    fun shape(radius: Dp) = androidx.compose.foundation.shape.RoundedCornerShape(radius)
}
