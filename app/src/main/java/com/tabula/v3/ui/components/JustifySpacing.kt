package com.tabula.v3.ui.components

/**
 * r308（用户 2026-11-09 拍板「方案 A：逐行两端对齐」）的纯计算部分。
 *
 * **为什么需要它**：Compose 的 `TextAlign.Justify` 只按「词间空白」拉伸，
 * 中文没有空格 ⇒ 完全不生效。实测三页说明小字第一行墨迹右缘
 * 995 / 993 / 520px，而右上图标与布局框都在 1027px —— 用户一眼看出的
 * 「右边没和上面的图标对齐」就是这一截。
 *
 * 做法：按自然断行拿到每行文本和自然宽度，把「目标满宽 − 自然宽度」的余量
 * 均摊到该行的字间距（`letterSpacing`）上，于是非末行左右都贴住基准线。
 *
 * **末行不拉伸**（用户拍板接受「短文案页 / 末行右边仍空一截」为标准排版）：
 * 单行文本就是末行，所以「手机独有」这类只有一句短提示的页面保持原样，
 * 不会被拉成一排稀稀拉拉的字。
 */
object JustifySpacing {

    /**
     * 一行自然断行的结果。`naturalWidthPx` 是**该行文字单独测量**（不换行）得到的宽度，
     * 不是 `TextLayoutResult.getLineRight - getLineLeft`（后者在 fillMaxWidth 下等于容器宽度）。
     */
    data class Line(val text: String, val naturalWidthPx: Float)

    /**
     * 为每一行算出 letterSpacing（**单位 sp**），长度恒等于 [lines] 的长度。
     * 最后一行恒为 0；超宽 / 单字 / 非法密度一律 0，绝不产生负字距或除零。
     */
    fun plan(lines: List<Line>, targetWidthPx: Float, pxPerSp: Float): List<Float> {
        if (lines.isEmpty()) return emptyList()
        val lastIndex = lines.lastIndex
        return lines.mapIndexed { index, line ->
            if (index == lastIndex) 0f else spacingFor(line, targetWidthPx, pxPerSp)
        }
    }

    /** 余量 = 目标宽 − 自然宽；每个字符后加一份 spacing，共 [Line.text.length] 份。 */
    fun spacingFor(line: Line, targetWidthPx: Float, pxPerSp: Float): Float {
        val count = line.text.length
        if (count < 2 || pxPerSp <= 0f) return 0f
        val extra = targetWidthPx - line.naturalWidthPx
        if (extra <= 0f) return 0f
        return extra / (count * pxPerSp)
    }
}
