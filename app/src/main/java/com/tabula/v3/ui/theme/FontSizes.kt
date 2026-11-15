@file:Suppress("MatchingDeclarationName") // r532：相关组件/常量同文件是有意结构

package com.tabula.v3.ui.theme

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 全 App 唯一的字号档位（spec 101 / r107）。
 *
 * 只给字号，不打包字重与行高 —— Material3 的 `MaterialTheme.typography.x` 是
 * `fontSize + fontWeight + lineHeight + letterSpacing` 四件套，直接套 style 会连带
 * 改掉行高字重，观感漂移不可控。需要"只换字号"时取这里的常量。
 *
 * 八档由原 24 种硬编码取值收敛而来（11/13/15/17/20/24/28/40），
 * 收敛映射见 spec 101；新增字号档位需要先改这张表，不要在调用点写字面量。
 */
object LqFont {
    /** 11sp 角标、徽标、极小注释（原 8 / 10 / 10.5 / 11 / 11.5） */
    val Micro: TextUnit = 11.sp

    /** 13sp 次要文字、说明、时间戳（原 12 / 12.5 / 13） */
    val Caption: TextUnit = 13.sp

    /** 15sp 正文默认档（原 14 / 14.5 / 15） */
    val Body: TextUnit = 15.sp

    /** 17sp 强调正文、列表主文字（原 16 / 17） */
    val Callout: TextUnit = 17.sp

    /** 20sp 卡片与页面标题（原 18 / 20） */
    val Title: TextUnit = 20.sp

    /** 24sp 大标题（原 22 / 24） */
    val Headline: TextUnit = 24.sp

    /** 28sp 超大标题，如月份标题（原 28 / 32） */
    val Display: TextUnit = 28.sp

    /** 40sp 首屏大数字，如牌堆计数器（原 36 / 40 / 42 / 48 / 56） */
    val Hero: TextUnit = 40.sp
}
