package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor

/**
 * r759：全 App 顶栏「⋮」菜单的唯一实现。
 *
 * **病（用户 2026-11-23 报障）**：
 * 1. 「卡片切了圆角，但是底下还有一层没有切圆角」—— 相册浏览页把圆角写在
 *    `DropdownMenu` 的 **`modifier.background(shape = 16.dp)`** 上，而 M3 的 `DropdownMenu`
 *    内部还会画一层自己的 `Surface`（`MenuDefaults.shape` 只有 4dp 圆角 + 自己的容器色）。
 *    于是：16dp 圆角的底板在后面，4dp 圆角的实心块盖在前面，四角露出「没切圆角」的那一层。
 *    正解是把圆角/底色交给 M3 的 `shape` / `containerColor` 参数，让内部 Surface 自己就是那个形状，
 *    不要再拿 modifier 叠一层背景。
 * 2. 回收站那枚「⋮」用的是裸 `DropdownMenu`（默认 4dp 圆角 + 默认容器色），与相册那枚两套观感。
 *    现在两处共用本组件。
 *
 * @param width 菜单宽度；`null` = 按内容自适应（回收站那几条文案较长，硬定 180dp 会被挤压/换行；
 *   相册页保持它原本的 180dp）。
 * @param cornerRadius 圆角。照片长按菜单（深色小卡）用 12dp，其余统一 16dp。
 * @param containerColor 传 null 走主题卡片色（`LqColor.cardElevated`）；照片长按菜单传深色，
 *   因为它的落点在照片上、需要恒定对比度（白字深底，深浅主题都读得清）。
 */
@Composable
fun LqDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    cornerRadius: Dp = 16.dp,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = if (width != null) modifier.width(width) else modifier,
        shape = RoundedCornerShape(cornerRadius),
        containerColor = containerColor ?: LqColor.cardElevated(isDark),
        // 默认 3dp tonalElevation 会在容器色上再叠一层色调，浅色下发灰、与卡片对不上；取 0。
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        content = content
    )
}
