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
}
