package com.tabula.v3.ui.components

/**
 * 按钮语义档位（r650）。全 App 的按钮只允许这三种，别再用 `Button` / `OutlinedButton` /
 * `TextButton` 的默认样式各写一套。
 */
enum class LqButtonTone {
    /** 主按钮：实心强调色底 + 深色字。一个页面（或一张卡）里最多一枚。 */
    Primary,

    /** 次按钮：浅底 + 实色描边。用于「清除记录」「复制诊断信息」这类并列动作。 */
    Secondary,

    /** 文字按钮：无底无边，强调色字。用于弹层里的「取消」等弱动作。 */
    Text
}
