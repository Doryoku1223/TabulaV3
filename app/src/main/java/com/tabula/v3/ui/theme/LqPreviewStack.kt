package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r965（P1-16 设置族字面量收口）：个性化页「流转模式」预览里，压在最前面的白卡后面的两张插画卡。
 *
 * 它们不是角色色（不跟随明暗、不承载文字），只是示意图里表示「一层层叠起来的卡」的两档灰，
 * 所以深浅同值。放进 theme 包是为了让页面里不再出现 `Color(0xFF…)`。
 */
object LqPreviewStack {
    /** 最末一层（最深）。 */
    val Back1 = Color(0xFFD0D0D0)

    /** 中间一层。 */
    val Back2 = Color(0xFFE0E0E0)
}
