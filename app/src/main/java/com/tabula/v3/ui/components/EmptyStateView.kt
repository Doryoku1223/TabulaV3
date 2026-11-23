package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor

/** 全 App 统一的强调蓝（与按钮/链接同色，r85 起唯一）。 */
private val LinkBlue = LqColor.AccentBlue

/**
 * 全 App 统一的空态：图标圆底 + 标题 + 描述（+ 可选动作）。
 *
 * 之前四处各写各的：回收站"图标+标题+描述"、四清单页纯文字、相册详情文字+链接、
 * 筛选空态又是另一套。视觉一致性高于局部美观，现在只有一个实现（回收站样式为基准）。
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    /** r755：fullScreen = 全屏居中（牌堆/重复页）；false = 内容区内嵌（四清单/相册/回收站）。 */
    fullScreen: Boolean = false,
    /** 自定义头部（牌堆的 App Logo / 重复页无头部时留空）——给了就取代默认圆形图标。 */
    header: (@Composable () -> Unit)? = null,
    /** 动作之后的附加内容（重复页的「已处理 N 组」「累计清理」战果）。 */
    extra: (@Composable ColumnScope.() -> Unit)? = null,
    /** 标题样式覆盖（牌堆原用 headlineMedium）。 */
    titleStyle: androidx.compose.ui.text.TextStyle? = null,
    /** 描述是否居中（全屏模式默认居中）。 */
    descriptionCentered: Boolean = fullScreen,
    /** 内容横向内边距（全屏模式原为 32dp）。 */
    horizontalPadding: androidx.compose.ui.unit.Dp = 0.dp
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val content: @Composable ColumnScope.() -> Unit = {
        if (header != null) {
            header()
        } else {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(Color.Gray.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = secondaryTextColor.copy(alpha = 0.5f)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            style = titleStyle ?: MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            textAlign = if (descriptionCentered) TextAlign.Center else TextAlign.Start
        )
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryTextColor,
                textAlign = if (descriptionCentered) TextAlign.Center else TextAlign.Start
            )
        }
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = actionText,
                color = LinkBlue,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onAction() }
                    .padding(6.dp)
            )
        }
        if (extra != null) extra()
    }
    if (fullScreen) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = horizontalPadding),
                content = content
            )
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}
