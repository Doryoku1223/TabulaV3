package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r975：统计页「变化量」的涨跌一对色。
 *
 * 为什么单独一个对象、不并进 [LqPalette]：这一对不是「页面上的面」，而是**语义色**
 * （涨 = 坏，跌 = 释放空间），明暗同值、不随主题翻转，也**不随 spec 变体切换**。
 * 与 [LqViewerTone] / [LqSurfaceTone] 的固定配方同一个判据。
 *
 * 为什么不复用 [LqIconTint.Red] / [LqIconTint.Green]：[LqIconTint] 是图标**色相**表
 * （网络=橙、存储=绿…），这两个值是要能单独调的「趋势红 / 趋势绿」——统计页概览卡与
 * 图集行共 12 处消费者，改一档就一起变。
 *
 * 取值逐位搬自 `StatisticsScreen` 的原字面量（`#FF6B6B` / `#51CF66`），换令牌后逐像素不变。
 * 注意 `#FF6B6B` 与 [LqViewerTone.Danger] 同值：那一档是查看器的危险动作色，两者目前同值
 * 但**不合并** —— 语义不同，将来调其中一个不该牵动另一个。
 */
object LqTrendTone {

    /** 涨（占用变多）：`#FF6B6B`。 */
    val Up = Color(0xFFFF6B6B)

    /** 跌（占用变少 / 释放）：`#51CF66`。 */
    val Down = Color(0xFF51CF66)
}
