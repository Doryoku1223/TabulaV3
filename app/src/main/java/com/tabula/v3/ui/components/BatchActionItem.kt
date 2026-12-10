package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius

/**
 * 批量选择底栏的动作项：28dp 彩色图标 + 12sp 文字纵排。
 *
 * 相册页的「复制到图集/移动到图集/删除」是这个形态，四清单/隔离区此前用的是
 * Material 胶囊按钮（OutlinedButton/Button 横排），同一 App 两套"照片处理方式"
 * 长相（用户实测反馈）。现在所有批量动作栏都用这一个构件。
 */
@Composable
fun androidx.compose.foundation.layout.RowScope.BatchActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // r282：每项等宽 weight(1f) 满宽分布（原 SpaceEvenly + 每项 24dp 横向内边距，
        // 四项总宽超屏，「删除」被顶出右缘文字竖排截断——用户实机截图实锤）。
        modifier = modifier
            .weight(1f)
            .clip(RoundedCornerShape(LqRadius.Tile))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = tint,
            fontSize = LqFont.Caption,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Visible
        )
    }
}

/** 批量动作栏的横向排布容器：SpaceEvenly（r282 起各项等宽 weight(1f)，均布由等宽保证）。 */
@Composable
fun BatchActionRow(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * 批量动作栏外壳：渐变底（透明→95% 黑/白）+ 导航栏留白 + 统一内边距。
 *
 * 相册页、四清单、隔离区、回收站共用这一份 —— 此前相册页自己手写了一份，
 * 图标是 Rounded、内边距 12dp，与其它页的 Outlined/10dp 漂开了（r152）。
 */
@Composable
fun BatchActionBar(
    modifier: Modifier = Modifier,
    /**
     * r657：栏顶的一行说明（「已选 N 组 · 共 M 份 · 可释放 X」这类计数）。
     * 放在渐变底内而不是栏外，否则文字压在列表内容上会看不清；不传则与原来完全一致。
     */
    summary: String? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val isDark = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    // task: bottom-bar —— 宽屏档（EXPANDED）底栏要让出与底部 Dock 同一份「状态栏 + 8dp」，
    // 否则 a11y 窗口根节点的可见区下缘少算一条状态栏，整条动作栏落到可见区外（uiautomator 读 [0,0][0,0]）；
    // 手机档恒 10dp，视觉零变化。
    // background 在 padding 之前 ⇒ 渐变会跟着抬高/变高、一直铺到屏底，不会露出实心带。
    val bottomPadding = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
        LqResponsive.bottomDockBottomPadding()
    } else {
        10.dp
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        if (isDark) Color.Black.copy(alpha = 0.95f)
                        else Color.White.copy(alpha = 0.95f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = bottomPadding)
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (summary != null) {
                // r658（用户报障：多选后底栏上方的小字看不清，建议居中）：
                // 原来用 secondaryText + 左对齐，压在渐变底最淡的那一侧；改成居中 + 提亮一档。
                Text(
                    text = summary,
                    color = com.tabula.v3.ui.theme.LqColor.primaryText(isDark).copy(alpha = 0.78f),
                    fontSize = LqFont.Caption,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )
            }
            BatchActionRow(content = content)
        }
    }
}
