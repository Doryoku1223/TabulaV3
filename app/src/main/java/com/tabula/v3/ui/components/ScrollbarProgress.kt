package com.tabula.v3.ui.components

/**
 * r303（用户 2026-11-09 报障）：浏览页右缘滚动条的**位置要跟着页面滚动走**。
 *
 * r288–r302 的 `MonthTimelineRail` 平时停靠在轨道顶端，只在手指拖动它时才移动；
 * 用户要求「随着手指滑动页面同步精确向上或者向下」，所以拇指位置改由这里的
 * 0..1 进度驱动，拖动时仍以手指为准。
 *
 * 口径：`firstIndex` 是第一可见项的索引，`firstOffsetPx` 是它已滚出视口的像素，
 * `itemHeightPx` 是行高/项高（宫格取一行、列表取一项），`visibleItems` 是当前
 * 可见项数、`totalItems` 是总项数。分母用 `total - visible`（可滚动的项数），
 * 这样滚到底时恰好为 1，不会因为最后一屏凑不满而到不了底。
 *
 * 纯函数：单测覆盖边界（顶部/底部/超范围/无行高/内容一屏放得下）。
 */
object ScrollbarProgress {

    fun fraction(
        firstIndex: Int,
        firstOffsetPx: Int,
        itemHeightPx: Int,
        totalItems: Int,
        visibleItems: Int
    ): Float {
        if (totalItems <= 0 || visibleItems <= 0) return 0f
        val scrollable = totalItems - visibleItems
        if (scrollable <= 0) return 0f
        val withinItem = if (itemHeightPx > 0) firstOffsetPx.toFloat() / itemHeightPx else 0f
        return ((firstIndex + withinItem) / scrollable.toFloat()).coerceIn(0f, 1f)
    }
}
