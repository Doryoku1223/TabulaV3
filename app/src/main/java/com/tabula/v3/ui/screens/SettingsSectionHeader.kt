package com.tabula.v3.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqFont

/**
 * r606（用户 2026-11-18）：「Nas 同步、综合统计 里面还有板块和左上角板块标题的间距没有统一」。
 *
 * 根因：标题和它下面那张卡如果是**两个兄弟节点**，父布局的 `verticalArrangement` 会在中间再插一道
 * （NAS 页外层 Column 是 `spacedBy(12.dp)`，于是「标题 → 卡片」变成 12 + 7 ≈ 19dp，而设置页是 7dp）。
 * 把标题和内容包进同一个节点，间距就只由 [SettingsSpacing.HeaderBottom] 决定，不再受父布局影响。
 *
 * @param topGap 标题上方的留白。默认整段 24dp；父布局自己已给间距的页面（如 NAS 页的 spacedBy(12)）
 *               传 `SettingsSpacing.SectionGap - 12.dp`，避免叠加成 36dp。
 */
@Composable
fun SettingsSection(
    title: String,
    textColor: Color,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    topGap: Dp = SettingsSpacing.SectionGap,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.padding(top = topGap)) {
        SectionHeader(title, textColor, trailingText)
        // 内容自己也是一列：NAS 页里一个分区内可能同时有好几张卡/横幅（本轮结果就有），
        // 包进同一个节点后父布局不再给间距，这里得自己发（12dp，与原先 spacedBy 同口径）。
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

// r601：从 SettingsScreen.kt 拆出来 —— 加 trailingText 后 SettingsScreenKt 的寄存器从 226 涨到 235，
// 余量只剩 20。按既有做法（GlassGroupCard 当年也是这么拆的）把不依赖页面状态的纯组件挪出大文件。
@Suppress("ModifierMissing", "ComposeModifierMissing") // 页面级对称组件，调用方不传 modifier（导航直调）
// r596 教训：detekt compose-rules 叫 ModifierMissing、lint 叫 ComposeModifierMissing，只写一个会来回踢皮球。
@Composable
fun SectionHeader(
    title: String,
    textColor: Color,
    /** r601：右侧可挂一行弱化说明（如「12 个相册」），与标题同基线，避免各页自己写一套。 */
    trailingText: String? = null
) {
    // r595（用户要求 iOS 27 风格）：分区标题按 iOS 分组列表口径 —— 13sp、常规字重、次要色，
    // 左缩 4dp（与卡片左缘只差一点，视觉上贴住自己那一组）。原来 15sp 粗体、缩进 12dp，
    // 读起来像第二个小标题，把整页切得太碎。
    val style = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.Normal,
        fontSize = LqFont.Caption
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = SettingsSpacing.HeaderStart,
                end = SettingsSpacing.HeaderStart,
                bottom = SettingsSpacing.HeaderBottom
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            style = style,
            color = textColor.copy(alpha = 0.55f)
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = style,
                color = textColor.copy(alpha = 0.45f)
            )
        }
    }
}
