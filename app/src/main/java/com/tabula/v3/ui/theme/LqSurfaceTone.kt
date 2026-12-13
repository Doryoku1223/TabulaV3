package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r970：卡片 / 表单上缺的四条**面与细线**。两类，别混在一起想：
 *
 * 1. **与明暗无关的固定色**：[PhotoBackdrop] 永远近黑（照片占位底），[Stroke] 明暗同值。
 *    它们进不了 [LqPalette] —— 调色板每个角色都有浅 / 深两份，硬塞就得在浅色实例里
 *    写一份深色值，下一个人必然当成笔误。与 [LqViewerTone] 同一个理由。
 * 2. **一对明暗值**：[hairlineStrong] / [inputBorder] 形态上确实是调色板角色，
 *    但它们是 [LqPalette.hairline] / [LqPalette.border] 的**另一档旁支**，目前只有 NAS 设置族在用。
 *    并进 [LqPalette] 会让以后每套 spec 都多出两个「同族第二档」要填，换不来任何页面好处 ——
 *    **等第二个页面族也要这一对时再并**，那才是有两个消费者的真角色。
 *    [rangeFill] 同一个判据：目前只有月份下钻的日格在用（r974）。
 *
 * ## 取值来源
 *
 * 四个值都是从 NAS 族页面上**逐位搬来**的原字面量，所以换成令牌后逐像素不变。
 * [hairlineStrong] 的深色档与深色卡片抬升面同值，因此直接取 [ClassicDesign] 的深色实例。
 */
object LqSurfaceTone {

    /** 照片占位底：缩略图还没加载出来时垫在下面那一块近黑（牌堆卡、图集卡）。 */
    val PhotoBackdrop = Color(0xFF1A1A1A)

    /**
     * 照片占位底（浅色，r976）：`#E8E8E8`，浅色牌堆卡的空白占位块。
     *
     * 与 [PhotoBackdrop] 是同一角色的另一档，但**不做明暗函数**：两档的消费者不同
     * （近黑只给深色画面垫底，这档只给浅色占位块），而且占位块的颜色不随主题变 ——
     * 深色占位块也是近黑，浅色占位块也是这一档。
     */
    val PlaceholderLight = Color(0xFFE8E8E8)

    /**
     * 假照片的占位渐变两端（r976）：手势演示页那枚 70×90 卡片。
     *
     * 深色 `#4D4D4D → #3D3D3D`、浅色 `#F0F0F0 → #E0E0E0`。这四个值与 [PlaceholderLight]
     * 不是一档（渐变要两端渐变，占位块要一块实色），所以各自留在函数里。
     */
    fun placeholderGradient(dark: Boolean): List<Color> =
        if (dark) listOf(Color(0xFF4D4D4D), Color(0xFF3D3D3D))
        else listOf(Color(0xFFF0F0F0), Color(0xFFE0E0E0))

    /**
     * 灰蓝细描边：浅色卡片上「未选中圆圈」「次级按钮边框」那一档。
     * 明暗同值，页面自己叠透明度（0.55 / 0.75）。
     */
    val Stroke = Color(0xFF7C8698)

    /**
     * 开关「关闭态」轨道的灰（r975）：`#E9E9EB`，iOS 关闭态同款，明暗同值。
     *
     * 玻璃开关的非玻璃分支与玻璃浅色分支都取它（深色玻璃分支走白 14% 半透明，不是这一档）。
     * 为什么不并进 [LqColor.controlTrack]（深 #3A3A3C / 浅 #E5E5EA）：那一档是全 App 通用轨道，
     * 这一档是 iOS 开关灰，两者差一档明度、各有各的对比度实测，合并会改像素。
     */
    val SwitchTrackOff = Color(0xFFE9E9EB)

    /**
     * 亮色底（金黄 / 蓝强调色）上的深字（r976）：`#111111`。
     *
     * 比纯黑软一档：主按钮的 15sp SemiBold 压在饱和色上，纯黑边缘发硬。
     * 与 [LqColor.OnPrimaryAction]（#1A1A1A）不是一档，合并会改像素。
     */
    val OnBrightFill = Color(0xFF111111)

    /**
     * 顶栏 15dp 图标徽标的底（r976）：深色 `#3A3C42`、浅色纯白。
     *
     * 深色档比 [LqColor.cardElevated]（#2C2C2E）亮一档：15dp 的小圆要在深色顶栏上
     * 一眼看到边界，用卡片面会糊进背景。
     */
    fun badgeBackdrop(dark: Boolean): Color =
        if (dark) Color(0xFF3A3C42) else Color.White

    /**
     * 底部分页指示器「未选中」点（r976）：深色 `#666666`、浅色 `#BDBDBD`。
     *
     * 为什么不并进 [LqColor.secondaryText]（深 #B0B0B0 / 浅 #666666）：
     * 指示点要**退到背景里**，与次要文字要**读得清**是两个方向 —— 并档等于把
     * 浅色的点从 #BDBDBD 压到 #666666（几乎变成选中态），深色的点则反过来提亮。
     */
    fun indicatorDotInactive(dark: Boolean): Color =
        if (dark) Color(0xFF666666) else Color(0xFFBDBDBD)

    /**
     * 分段控件浅色档的未选中项字色（r976）：`#6C6C70`。
     *
     * 比 [LqColor.secondaryText]（浅 #666666）亮一档：玻璃底上 #666666 与选中项
     * 白字的差别被磨掉，这一档是本轮真机语言里「可读但明显未选中」的位置。
     */
    val MutedLabel = Color(0xFF6C6C70)

    /** 设置分组里比 [LqColor.divider] 更淡一档的分隔线：深色 #2C2C2E、浅色 #EFEFF1。 */
    fun hairlineStrong(dark: Boolean): Color =
        if (dark) ClassicDesign.Dark.palette.surfaceRaised else Color(0xFFEFEFF1)

    /**
     * 输入框未聚焦时的描边：深色 40% 白、浅色 #C7C7CD。
     *
     * 与 [LqColor.fieldBorder]（#3A3A3C / #D1D1D6）不是同一档：那一档给搜索框，
     * 这一档给设置页里的 OutlinedTextField，两者在真机上各自的对比度都已调过，不要合并。
     */
    fun inputBorder(dark: Boolean): Color =
        if (dark) Color(0x66FFFFFF) else Color(0xFFC7C7CD)

    /**
     * 已选日期段的日格底色（r974）：深色 #123A5E、浅色 #E6F1FB。
     *
     * 为什么不并进 [LqPalette.selectionVeil]：那一档是**半透明的强调色**（
     * `#33007AFF` + accent），盖在任意面上都跟着面走；这一档是**不透明的实色**，
     * 选中格必须压过有照片的格子（浅色下未选中格是热力蓝 ≥ #E5F2FF，只换透明度是反的）。
     * 两者语义不同，合并会把日格改回「越选越淡」。
     *
     * 只有月份下钻一个消费者；`0x66FFFFFF` 那类旁支的规矩一样 —— 等第二个页面族
     * 也要同一对时再并进调色板。
     */
    fun rangeFill(dark: Boolean): Color =
        if (dark) Color(0xFF123A5E) else Color(0xFFE6F1FB)

    /**
     * 重复清单信息条的暖灰主字（r976）：深色 #F2F2F7、浅色 #2C2C2A。
     *
     * 这一页的灰是**刻意调的暖灰**（带一点黄），不是 [LqColor.primaryText] 的中性黑 / 白。
     * 刻意不并进调色板：暖灰只属于这一页，并进去等于让每套 spec 都多两个「同族第二档」。
     * 深色档与 [LqColor.background] 的浅色档同值纯属巧合，别拿来互换。
     */
    fun warmInk(dark: Boolean): Color =
        if (dark) Color(0xFFF2F2F7) else Color(0xFF2C2C2A)

    /** 重复清单信息条的暖灰次字（r976）：深色 #B4B2A9、浅色 #888780。 */
    fun warmInkSecondary(dark: Boolean): Color =
        if (dark) Color(0xFFB4B2A9) else Color(0xFF888780)
}
