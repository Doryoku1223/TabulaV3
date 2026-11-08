package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.screens.CustomBottomSheet
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont

/**
 * r278（方案五，用户拍板）：筛选 Dock + 底部面板 —— 筛选与宫格融合的正式形态。
 *
 * 旧形态是宫格上方一行维度 chip（FilterChipMenu 逐枚点开），占掉一整行高度；新形态：
 * - 宫格上方**零筛选行**，全幅无遮挡；
 * - 页面底部悬浮一枚 Dock 胶囊「⚙ 筛选 · N」（N = 生效维度个数；0 时不带数字），
 *   点开**半屏面板**：六个维度分段选项平铺、**点选即时生效**（面板后面宫格实时刷新），
 *   顶部实时「结果 N 张 · 原共 M 张」+ 重置，「完成」只负责收面板。
 *
 * 判定口径零变化：本构件只做壳，各页面把既有筛选状态映射成 [FilterSectionSpec]，
 * 选项集与原 FilterChipMenu 一一对应不增不减。
 */

/** 一个筛选维度在面板里的一行：选项平铺，点选即回调。 */
data class FilterSectionSpec(
    val label: String,
    val optionLabels: List<String>,
    /** 当前值的文案（= optionLabels 中某项；「只看 N 月」这类动态选中项也走这里）。 */
    val selectedLabel: String,
    val onSelectIndex: (Int) -> Unit
)

/** 底部半屏筛选面板。由 [FilterDock] 打开；也可以单独使用（页面自管开关状态）。 */
@Composable
fun FilterSheetPanel(
    sections: List<FilterSectionSpec>,
    resultLine: String?,
    onReset: (() -> Unit)?,
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    CustomBottomSheet(
        title = "筛选",
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        if (resultLine != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    resultLine,
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor,
                    modifier = Modifier.weight(1f)
                )
                if (onReset != null) {
                    Text(
                        "重置",
                        fontSize = LqFont.Caption,
                        color = LqColor.AccentBlue,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onReset
                        )
                    )
                }
            }
        }
        sections.forEach { section ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(
                    section.label,
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    section.optionLabels.forEachIndexed { index, label ->
                        val selected = label == section.selectedLabel
                        Text(
                            label,
                            fontSize = LqFont.Caption,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else textColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) LqColor.AccentBlue
                                    else LqColor.secondaryText().copy(alpha = 0.16f)
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { section.onSelectIndex(index) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "完成",
            fontSize = LqFont.Body,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(LqColor.AccentBlue)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(vertical = 11.dp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}

/** 页面底部悬浮的筛选 Dock 胶囊 + 面板开关。放在宫格容器的 Box 里用 [Modifier.align] 定位。 */
@Composable
fun FilterDock(
    activeCount: Int,
    sections: List<FilterSectionSpec>,
    resultLine: String?,
    onReset: (() -> Unit)?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryTextColor: Color = LqColor.secondaryText()
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier
            .background(Color(0xFF1C1C1E).copy(alpha = 0.72f), RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { open = true }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Tune,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            if (activeCount > 0) "筛选 · $activeCount" else "筛选",
            fontSize = LqFont.Caption,
            color = Color.White,
            fontWeight = FontWeight.Medium
        )
    }
    if (open) {
        FilterSheetPanel(
            sections = sections,
            resultLine = resultLine,
            onReset = onReset,
            onDismiss = { open = false },
            containerColor = containerColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
    }
}


