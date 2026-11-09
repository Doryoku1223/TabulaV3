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

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val targetWidthPx = with(density) { maxWidth.toPx() }
        val pxPerSp = density.density * density.fontScale

        // 断行 + 拉伸量只依赖这几个输入，用 remember 缓存，滚动时不反复测。
        val plan = remember(text, style, targetWidthPx, pxPerSp) {
            val measured = measurer.measure(
                text = AnnotatedString(text),
                style = style,
                constraints = Constraints(maxWidth = targetWidthPx.roundToInt())
            )
            val lines = (0 until measured.lineCount).map { index ->
                val lineText = text.substring(
                    measured.getLineStart(index),
                    measured.getLineEnd(index)
                )
                // ⚠️ 不能用 measured.getLineRight(i) - getLineLeft(i)：那是**行的边界**，
                // 在 fillMaxWidth 下就等于可用宽度，算出来的余量恒为 0（r309 第一版踩过，
                // 设备实测第一行仍停在 994px、拉伸完全没生效）。
                // 必须把这一行单独测一次（不换行）拿到文字真正的自然宽度。
                val naturalWidthPx = measurer.measure(
                    text = AnnotatedString(lineText),
                    style = style,
                    softWrap = false,
                    maxLines = 1
                ).size.width.toFloat()
                JustifySpacing.Line(lineText, naturalWidthPx)
            }
            JustifiedNotePlan(
                lines = lines,
                spacings = JustifySpacing.plan(lines, targetWidthPx, pxPerSp)
            )
        }

        // ⚠️ Material3 `bodySmall` 自带 letterSpacing（约 0.4sp）。`JustifySpacing.plan`
        // 算出来的是**增量**，必须叠加到原值上，不能用 copy 覆盖 —— r309 第一版覆盖后
        // 0.127sp < 0.4sp，文字反而比原来更窄（实测第一行仍停在 993px）。
        val base = style.letterSpacing
        val baseSp = if (base.isSpecified && base.type == TextUnitType.Sp) base.value else 0f

        Column {
            plan.lines.forEachIndexed { index, line ->
                Text(
                    text = line.text,
                    color = color,
                    style = style.copy(letterSpacing = (baseSp + plan.spacings[index]).sp),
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

private data class JustifiedNotePlan(
    val lines: List<JustifySpacing.Line>,
    val spacings: List<Float>
)
