package com.tabula.v3.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors

/**
 * r650（用户报障「设置里面按钮的样式、UI 没有统一」）：全 App 唯一的按钮构件。
 *
 * 改前设置相关页混着四种写法，实测没有两个一样的：
 * - 关于页「清除记录」= `OutlinedButton` 默认尺寸、默认描边色（浅色液态玻璃下几乎看不见，r641 同一个坑）；
 * - 关于页「复制诊断信息」= `Button` 默认尺寸 + Material 主色（不是 App 的强调色）；
 * - 关于页「检查更新」= `Button` + `fillMaxWidth().height(48.dp)`，圆角走 Material 默认；
 * - 索引页「开始识别」与另一枚 `OutlinedButton` 并排，高度各由内容撑开，两枚不等高。
 *
 * 统一口径（与项目既有圆角/字号规矩一致）：
 * - 高度 **44dp**（Material 最小触摸区 48dp 仍由外层 clickable 覆盖）；
 * - 圆角 **14dp**（按钮档 14/16，见 HANDOFF 圆角口径）；
 * - 字 **15sp SemiBold**（`LqFont.Body`）；
 * - 左右内边距 20dp、图标与文字间距 8dp。
 *
 * @param tone 主按钮（实心强调色）/ 次按钮（描边）/ 文字按钮，语义见 [LqButtonTone]。
 * @param loading 转圈态：占位与禁用，防止重复点。
 */
@Composable
fun LqButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: LqButtonTone = LqButtonTone.Primary,
    accentColor: Color = TabulaColors.EyeGold,
    enabled: Boolean = true,
    loading: Boolean = false,
    fillWidth: Boolean = false,
    /** r668：可选文字色（隔离/删除等语义色）；不传按 tone 的既有规则。 */
    textColorOverride: Color? = null,
    /** r793：可选描边色（仅 Secondary 生效）。NAS 页的次级按钮要「浅色实色灰边」，
     *  与 LqButton 默认的 #7C8698 全不透明略有差别；传了就用外部值，保持那一页像素不变。 */
    borderColorOverride: Color? = null,
    /** r669（用户：「整组都不要变成两行，要统一成一行」）：并排窄按钮不够宽时，
     *  单行硬约束 + 收窄左右内边距，宁可略挤也不折行。 */
    singleLine: Boolean = false,
    horizontalPadding: Dp = 20.dp,
    /**
     * r887（R878 P1-4）：高度可随文案增长，默认仍**固定 44dp**（其余调用点像素一字不变）。
     *
     * 背景：2.0 字体下 15sp 文案实际 30sp，44dp 只装得下一行 —— 需要两行的按钮
     * （如「请先阅读完以上内容」）第二行会被 `.height(44.dp)` 的裁剪整行切掉，
     * 屏幕上看着像「右侧被裁、且没有省略号」。置 true 时改 `heightIn(min = 44.dp)`，
     * 文案最多 2 行 + Ellipsis，按钮高度由内容撑开。
     */
    flexibleHeight: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    /**
     * r946：内容带宽度。传了就把「图标 + 8dp + 文字」整组放进一个**固定宽度**的带里并左对齐；
     * 多枚按钮传同一个值时，图标与文字起点成列（不再随文案长度浮动）。
     * 不传 = 原行为（整组居中），其余调用点像素一字不变。
     *
     * 为什么放在构件层而不是调用点：图标和文字都在本函数内部，外面拿不到它们的位置，
     * 只能从「整组内容多宽」这一层去约束。
     */
    contentBandWidth: Dp? = null
) {
    val isDark = LocalIsDarkTheme.current
    val clickable = enabled && !loading
    val shape = RoundedCornerShape(14.dp)
    val contentColor = textColorOverride ?: when (tone) {
        // 强调色深浅不一（金色 / 蓝色都有人传）：按亮度选黑或白，别把白字压在浅金底上。
        LqButtonTone.Primary -> if (accentColor.luminance() > 0.5f) Color(0xFF111111) else Color.White
        LqButtonTone.Secondary -> if (isDark) LqColor.primaryText(true) else LqColor.primaryText(false)
        LqButtonTone.Text -> accentColor
    }
    // 浅色玻璃卡上「白描边」会隐身（r640/r641 连踩），次按钮用实色灰蓝描边。
    // r652（用户：NAS 重复页批量条「全组都不要」浅色/夜间边框都看不清）：75% 半透明
    // 压在悬浮玻璃条上仍偏淡 —— 浅色提到实色，夜间 30% → 45%。
    val borderColor = borderColorOverride
        ?: if (isDark) Color.White.copy(alpha = 0.45f) else Color(0xFF7C8698)

    val base = modifier
        .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
        // r887：flexibleHeight 时用 heightIn —— 单行文案的最终高度仍是 44dp（min），
        // 只有 2.0 字体下折成两行时才会长高，不再裁掉第二行。
        .then(if (flexibleHeight) Modifier.heightIn(min = 44.dp) else Modifier.height(44.dp))
        .clip(shape)

    val decorated = when (tone) {
        LqButtonTone.Primary -> base.background(
            if (clickable) accentColor else accentColor.copy(alpha = 0.45f)
        )
        LqButtonTone.Secondary -> base
            .background(
                // r683（用户问「清空索引为什么没底色」）：浅色原是白 55% 半透明——叠在
                // 纯白卡片（LqColor.card = #FFFFFF）上完全隐形，只剩描边，即浅色玻璃
                // 「白上白」家族第四次（r614⑧/r640/r641 同族）。改实色次级填充
                // fillOnCard(false) = #F2F2F7（iOS tinted 按钮同语言），白卡上可见；
                // 深色档白 6% 叠深卡可见，不动。
                if (isDark) Color.White.copy(alpha = 0.06f) else LqColor.fillOnCard(false)
            )
            .border(BorderStroke(1.dp, borderColor), shape)
        LqButtonTone.Text -> base
    }

    val interaction = remember { MutableInteractionSource() }

    // r682（用户报障：统计页「重新扫描」刷新图标黑、字白不统一）：leading 图标若不显式
    // tint 会吃 MaterialTheme 默认 LocalContentColor（近黑），与 Text 的 contentColor 脱节。
    // 构件层统一提供——所有 leading 图标自动跟随按钮字色，调用点不用逐个补 tint。
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides contentColor
    ) {
        Box(
            modifier = decorated
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = clickable,
                    onClick = onClick
                )
                .defaultMinSize(minWidth = 64.dp)
                .padding(horizontal = horizontalPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(
                // r946：内容带（contentBandWidth）模式下，整组固定宽度 + 左对齐 ——
                // 带宽等于「图标槽 + 最长那条文案」时，图标与文字起点对所有按钮都在同一列。
                // 不传时保持原样：wrap content + 居中。
                modifier = if (contentBandWidth != null) Modifier.width(contentBandWidth) else Modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (contentBandWidth != null) {
                    Arrangement.Start
                } else {
                    Arrangement.Center
                }
            ) {
                if (loading) {
                    // r698（Spec 审查）：loading 时保留文字（转圈+文字并排）——原 Material Button
                    // 语义是「转圈+动态文案」（如「正在分析相似照片…」），只渲染转圈会丢状态信息。
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer8()
                } else {
                    leading?.let {
                        it()
                        Spacer8()
                    }
                }
                Text(
                    text = text,
                    color = if (enabled) contentColor else contentColor.copy(alpha = 0.5f),
                    maxLines = if (singleLine) 1 else if (flexibleHeight) 2 else Int.MAX_VALUE,
                    softWrap = !singleLine,
                    overflow = if (flexibleHeight && !singleLine) {
                        androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    } else {
                        androidx.compose.ui.text.style.TextOverflow.Clip
                    },
                    style = lqButtonTextStyle()
                )
            }
        }
    }
}

/**
 * r946：按钮文字的**唯一**样式来源。
 *
 * 完成页要按这几个标签的实际宽度算「共享内容带」（让三枚按钮的图标成列），
 * 量的必须与画的完全一致 —— 所以抽出来共用，别在调用点另抄一份。
 */
@Composable
internal fun lqButtonTextStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(
        fontSize = LqFont.Body,
        fontWeight = FontWeight.SemiBold
    )

@Composable
private fun Spacer8() {
    Box(Modifier.width(8.dp))
}
