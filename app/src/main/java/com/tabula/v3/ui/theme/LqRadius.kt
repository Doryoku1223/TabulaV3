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

    // r953：取值转发 [ClassicDesign] 的 spec（单一事实源）。新代码请用 `LqTheme.shape.xxx`。

    /** 行内标签：整理范围的 ScopeChip、重复清单底部的动作胶囊。 */
    val Chip: Dp get() = ClassicDesign.Light.shapes.chip

    /** 宫格瓦片封面（相册页、图库、回收站、四清单同一档）。 */
    val Tile: Dp get() = ClassicDesign.Light.shapes.tile

    /** 浮在画面上的胶囊外壳：信息胶囊、分享胶囊。 */
    val Pill: Dp get() = ClassicDesign.Light.shapes.pill

    /** 弹层：对话框、底部抽屉、设置里的卡片。 */
    val Sheet: Dp get() = ClassicDesign.Light.shapes.sheet

    fun shape(radius: Dp) = androidx.compose.foundation.shape.RoundedCornerShape(radius)
}
