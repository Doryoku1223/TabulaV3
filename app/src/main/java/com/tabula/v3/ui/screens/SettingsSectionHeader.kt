package com.tabula.v3.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqFont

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
