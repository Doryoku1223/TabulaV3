package com.tabula.v3.ui.screens

import androidx.compose.ui.unit.dp

/**
 * r604（用户 2026-11-18）：「整个二级设置页面，每个板块距离左上角的标题小字的间距没有统一」。
 *
 * 原来每页自己摆 Spacer：设置主页 28、显示设置 24、标签收纳 20、振动 28、本地索引 20/28 ——
 * 同一层页面四种节奏，截图并排看很乱。收口成一套 token，新页面直接用，别再手写数字。
 */
object SettingsSpacing {
    /** 页面顶部第一个分区之前。 */
    val PageTop = 12.dp

    /** 两个分区之间（上一张卡底 → 下一个标题）。 */
    val SectionGap = 24.dp

    /** 分区标题相对卡片左缘的内缩。 */
    val HeaderStart = 4.dp

    /** 分区标题 → 卡片顶部。 */
    val HeaderBottom = 7.dp
}
