package com.tabula.v3.ui.screens

import androidx.compose.ui.unit.Dp

/**
 * 牌堆主函数签名剩余散参的打包（r144，主函数寄存器手术第四轮/收官）。
 * r141/r143 证实：参数打包降「调用点实参 + 函数体存活参数」双处，是唯一稳定有效的降压手段。
 */

/** 首屏加载小屏的四参数（喂给 LoadingState）。 */
data class DeckLoadingArgs(
    val loadingProgress: Float = 0f,
    val loadingPhase: String = "正在扫描照片...",
    val loadingScanned: Int = 0,
    val loadingTotal: Int = 0
)

/** 快捷操作按钮组（显隐/位置/拖动回调）。 */
data class DeckQuickActionArgs(
    val quickActionEnabled: Boolean = false,
    val leftHandButtonX: Float = 0.85f,
    val leftHandButtonY: Float = 0.55f,
    val onQuickActionPositionChanged: (isLeftHand: Boolean, x: Float, y: Float) -> Unit = { _, _, _ -> }
)
