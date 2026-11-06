package com.tabula.v3.ui.theme

/**
 * r235：系统字号放大时的紧凑档判定。
 *
 * 只有**固定高度**的容器才会被字号放大撑坏（其余地方文字自然长高、跟着滚动就没事），
 * 所以这一档刻意只挂在这些容器上，不做"全局缩字号"—— 缩字号是把无障碍设置当没看见。
 *
 * 行高口径与 r230 的实测一致：中文字体行距约 1.35em，再乘系统字号倍率。
 */
object FontScalePolicy {

    /** 超过这个倍率就走紧凑档。系统"大字号"通常在 1.15–1.3，1.15 及以下按默认排布。 */
    const val COMPACT_ABOVE = 1.15f

    /** 一行文字实际占位（dp）。`sp` 传 [LqFont] 的数值，`fontScale` 取 `LocalDensity.current.fontScale`。 */
    fun textHeightDp(sp: Float, fontScale: Float): Float = sp * 1.35f * fontScale

    fun isCompact(fontScale: Float): Boolean = fontScale > COMPACT_ABOVE

    /**
     * 日历日格里"张数"那一行要不要省掉「张」字。
     *
     * 数字本身在网格里已经足够（上一行有日期、同行只有它），单位是可有可无的那一个字节宽度；
     * 字号放大时先牺牲它，而不是把数字挪到封面上去压图（那是 r230 刚治好的病）。
     */
    fun dropCountUnit(fontScale: Float): Boolean = isCompact(fontScale)
}
