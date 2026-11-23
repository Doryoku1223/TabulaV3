package com.tabula.v3.ui.components

import com.tabula.v3.data.model.ImageFile

/**
 * r741：ViewerState / SourceRect 原定义在 ViewerOverlay.kt（已随该组件退役删除）——
 * SwipeableViewerOverlay、牌堆与各列表页仍在用，抽成本文件独立保留。
 */
/**
 * 查看器覆盖层状态（牌堆 / 搜索页持有）。
 */
data class ViewerState(
    val image: ImageFile,
    val sourceRect: SourceRect,
    /** 同一批次的可翻页列表与起始位置。为空时查看器只显示这一张。 */
    val batch: List<ImageFile> = emptyList(),
    val index: Int = 0
)


/**
 * 源卡片位置信息（用于容器变换动画）
 */
data class SourceRect(
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f,
    val cornerRadius: Float = 16f
)
