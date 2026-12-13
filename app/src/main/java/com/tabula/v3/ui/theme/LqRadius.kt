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

    /**
     * 行内徽标（「实验」），以及预览小卡里的小尺寸缩略图
     * （个性化页 40×55 堆叠卡、30×55 / 45×35 自适应示意卡）。
     */
    val Badge: Dp get() = ClassicDesign.Light.shapes.badge

    /** 宫格瓦片封面（相册页、图库、回收站、四清单同一档）。 */
    val Tile: Dp get() = ClassicDesign.Light.shapes.tile

    /** 宫格瓦片里的小图 / 角标（r970）：四清单宫格封面、隔离区「已暂存」角标。 */
    val Thumbnail: Dp get() = ClassicDesign.Light.shapes.thumbnail

    /**
     * 照片上的最小方签（r977）：宫格角标（`PhotoGridItem`）与 NAS 方签（`MediaBrowser`）。
     *
     * 3dp 不能并进 [Thumbnail]（4dp）—— 方签只有 3dp 高，并档会改像素。
     */
    val MicroTag: Dp get() = ClassicDesign.Light.shapes.microTag

    /**
     * 卡片里的小块：32dp 图标底、数值气泡，预览里的照片卡
     * （个性化页 50×67 固定比例卡），以及 44–60dp 的缩略图方块。
     */
    val Inset: Dp get() = ClassicDesign.Light.shapes.inset

    /** 页面里的预览小卡。 */
    val Frame: Dp get() = ClassicDesign.Light.shapes.frame

    /** 设置分组卡外壳；空状态品牌图标（160dp TaTa 图）也取它。 */
    val Group: Dp get() = ClassicDesign.Light.shapes.group

    /** 浮在画面上的胶囊外壳：信息胶囊、分享胶囊。 */
    val Pill: Dp get() = ClassicDesign.Light.shapes.pill

    /** 弹层：对话框、底部抽屉。 */
    val Sheet: Dp get() = ClassicDesign.Light.shapes.sheet

    /** 大对话框外壳（r972）：首次引导弹窗、通用确认框都走这档 28dp。 */
    val Dialog: Dp get() = ClassicDesign.Light.shapes.dialog

    /** 卡片 / 分组行 / 弹窗内预览块 / 图集封面方块（r967）。 */
    val Card: Dp get() = ClassicDesign.Light.shapes.card

    /** 内嵌小块：弹窗里的玻璃标签预览、输入框、往年今天横幅（r967）。 */
    val InnerBox: Dp get() = ClassicDesign.Light.shapes.innerBox

    /** 小胶囊 / 描边小按钮：整理范围页的「重置」「扫描」（r967）。 */
    val MicroChip: Dp get() = ClassicDesign.Light.shapes.microChip

    /**
     * 细条：拖拽手柄、进度条轨道（r967）。
     *
     * r968 曾加过一档 `dot = 3dp` 给查看器抽屉把手 / 视频进度条，但那两处条高都是 4dp ——
     * 圆角会被钳到半高 2dp，画出来与这一档逐像素相同，所以撤掉，别再加第二档。
     */
    val Bar: Dp get() = ClassicDesign.Light.shapes.bar

    fun shape(radius: Dp) = androidx.compose.foundation.shape.RoundedCornerShape(radius)
}
