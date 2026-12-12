package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r970：卡片 / 表单上还缺的四个**面与细线**角色。
 *
 * ## 为什么单独一个对象
 *
 * [LqPalette] 的角色是「一整屏的面和字」，每个角色全 App 只有一个值；这四个不是那种角色：
 * 照片占位底永远深、灰蓝描边明暗同值、分隔线与输入框描边则是**另一档**的明暗对
 * （不是 [LqPalette.hairline] / [LqPalette.border] 那两个值）。
 * 硬塞进调色板会在浅色实例里写一份深色值，下一个人必然以为写错了 —— 与 [LqViewerTone] 同一个理由。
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
}
