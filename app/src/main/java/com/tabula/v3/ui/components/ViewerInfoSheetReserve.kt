package com.tabula.v3.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * r945：详情抽屉「给画面让位」的高度计算。
 *
 * 为什么要单独抽出来：原来两处调用都直接写 `ViewerInfoSheetHeight`（380dp 的估价）。
 * 竖屏时它还算合适，但**横屏视频全屏**（视口高约 411dp）时，380 让完只剩 31dp，
 * 再扣控制条预留 52dp ⇒ 画面可用高度归零，视频整块消失。
 *
 * 规则：取「偏好值」与「视口 45%」二者的较小值。
 * - 竖屏 891dp：`891 × 0.45 ≈ 401`，大于 380 ⇒ 仍是 380，**观感与修复前逐 dp 相同**；
 * - 横屏 411dp：`411 × 0.45 ≈ 185` ⇒ 让出 185dp，画面还剩 226dp；
 * - 极小视口（分屏等）：按比例继续缩，不会出现负值。
 *
 * 纯函数，便于单测；不做「随抽屉内容实测高度」那套（要加两处回调 + 动画，属独立一轮，
 * 见 `docs/TODO.md` 的 ViewerInfoSheetHeight 条目）。
 */
internal object ViewerInfoSheetReserve {

    /** 让位高度最多占视口的比例。0.45 的来历见 KDoc：横屏下要给画面留出过半高度。 */
    const val RATIO = 0.45f

    fun of(
        viewportHeight: Dp,
        preferred: Dp = ViewerInfoSheetHeight
    ): Dp {
        if (viewportHeight <= 0.dp) return 0.dp
        val cap = viewportHeight * RATIO
        return preferred.coerceAtMost(cap).coerceAtLeast(0.dp)
    }
}
