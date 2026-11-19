package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * r308：中文说明小字的**真·两端对齐**。
 *
 * `TextAlign.Justify` 对 CJK 无效（Compose 只拉伸词间空白），所以这里先用
 * `TextMeasurer` 按可用宽度自然断行，再把非末行的余量均摊到 `letterSpacing`，
 * 让每一行的左缘和右缘都落在 `PageInsets.CONTENT_HORIZONTAL` 这条 20dp 基准线上
 * —— 也就是与右上宫格/列表切换图标同线。
 *
 * 四份 NAS 清单 + 隔离区共用 `CollectionScreen` 的这一处 subtitle，
 * 换成本组件一处改动五页同时生效；7 处 `notice` 是单行状态提示，不是段落说明，
 * 按用户拍板「末行不拉伸」保持原样，不需要替换。
 *
 * 不引入 `AndroidView` / 原生 `TextView`：字体、行高、主题色、无障碍仍走 Compose，
 * 深浅主题与 Material3 `bodySmall` 完全同源。
 */
@OptIn(ExperimentalTextApi::class)
@Composable
fun JustifiedNoteText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    // Material3 `bodySmall` 自带 letterSpacing（约 0.4sp）；保留为基底，收口时在其上叠加。
    val base = style.letterSpacing
    val baseSp = if (base.isSpecified && base.type == TextUnitType.Sp) base.value else 0f

    // r648：外层**不能**无条件 fillMaxWidth。放进 Row 时（本页「对齐抽查 / 抽查 N 组」
    // 「差异 N 项 / 匹配率」这类左右分列的行）它会吃满剩余宽度，把后面的短文本压成
    // 一字一行、还被挤出卡片（模拟器实测 bounds 宽 126、高 301）。
    // 去掉 fillMaxWidth 不影响两端对齐：BoxWithConstraints 的 maxWidth 仍是父级给的可用宽度，
    // 多行分支自己会用 fillMaxWidth 铺满；单行分支（末行不拉伸 ⇒ 两端对齐本就是空操作）
    // 回到 wrapContent，兄弟节点才有位置。
    BoxWithConstraints(modifier) {
        val targetWidthPx = with(density) { maxWidth.toPx() }
        // r520：pxPerSp 从未读取（r308 收口后断行走 letterSpacing 实测而非字号换算）。

        // 断行 + 拉伸量只依赖这几个输入，用 remember 缓存，滚动时不反复测。
        // r308 收口：不再信任「字符数均分」公式（字形 bearing / 字距舍入会让尾缘差 4/16px），
        // 而是用 TextMeasurer 对「加了 letterSpacing 的整行」实测，二分搜索 letterSpacing（sp），
        // 直到渲染宽度与 targetWidthPx 一致（≤0.5px）。末行按用户拍板不拉伸；超宽/单字行 spacing 0。
        val plan = remember(text, style, targetWidthPx) {
            if (targetWidthPx <= 0f) {
                return@remember JustifiedNotePlan(
                    lines = listOf(JustifySpacing.Line(text, 0f)),
                    spacings = listOf(baseSp)
                )
            }
            val measured = measurer.measure(
                text = AnnotatedString(text),
                style = style,
                constraints = Constraints(maxWidth = targetWidthPx.roundToInt())
            )
            val lineTexts = (0 until measured.lineCount).map { index ->
                text.substring(measured.getLineStart(index), measured.getLineEnd(index))
            }
            val lastIndex = lineTexts.lastIndex
            val spacings = lineTexts.mapIndexed { index, lineText ->
                if (index == lastIndex || lineText.length < 2) baseSp else {
                    val naturalWidthPx = measurer.measure(
                        text = AnnotatedString(lineText),
                        style = style,
                        softWrap = false,
                        maxLines = 1
                    ).size.width.toFloat()
                    if (naturalWidthPx >= targetWidthPx) baseSp
                    else findSpacingSp(lineText, targetWidthPx, style, baseSp, measurer)
                }
            }
            JustifiedNotePlan(
                lines = lineTexts.map { JustifySpacing.Line(it, 0f) },
                spacings = spacings
            )
        }

        // 单行 = 末行，本来就不拉伸（用户拍板「末行不拉伸」）。这时按普通 Text 排，
        // 宽度随文字走 —— 否则 Row 里的兄弟节点会被一个「看不见的满宽盒子」挤掉。
        if (plan.lines.size == 1) {
            Text(
                text = text,
                color = color,
                style = style,
                textAlign = TextAlign.Start
            )
            return@BoxWithConstraints
        }

        // 渲染时 baseSp 已在 plan 的 spacing 里叠加（findSpacingSp 以 baseSp 为底），
        // 这里直接用 plan.spacings，不再二次叠加，避免双计。
        Column {
            plan.lines.forEachIndexed { index, line ->
                Text(
                    text = line.text,
                    color = color,
                    style = style.copy(letterSpacing = plan.spacings[index].sp),
                    textAlign = TextAlign.Start,
                    // 每行已经是断好的一行，禁止二次换行（否则 letterSpacing 会改断行结果）。
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * r308 收口：二分搜索 letterSpacing（在 baseSp 基底上叠加），使该行渲染宽度与 target 一致。
 * 返回的是总 letterSpacing（baseSp + 增量），可直接用于 style.copy(letterSpacing = ...sp)。
 */
private fun findSpacingSp(
    lineText: String,
    target: Float,
    style: TextStyle,
    baseSp: Float,
    measurer: TextMeasurer
): Float {
    var lo = 0f
    var hi = 20f
    // 先确认上界是否可达；若 20sp 仍填不满，直接返回 20sp（与旧行为「尽量拉」一致）。
    val atHi = measurer.measure(
        text = AnnotatedString(lineText),
        style = style.copy(letterSpacing = (baseSp + hi).sp),
        softWrap = false,
        maxLines = 1
    ).size.width.toFloat()
    if (atHi < target) return baseSp + hi
    repeat(24) {
        val mid = (lo + hi) / 2f
        val w = measurer.measure(
            text = AnnotatedString(lineText),
            style = style.copy(letterSpacing = (baseSp + mid).sp),
            softWrap = false,
            maxLines = 1
        ).size.width.toFloat()
        if (w < target) lo = mid else hi = mid
    }
    return baseSp + (lo + hi) / 2f
}

private data class JustifiedNotePlan(
    val lines: List<JustifySpacing.Line>,
    val spacings: List<Float>
)
