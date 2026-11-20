package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 视频块高度。
 *
 * 踩过的坑：把「画面 + 控制栏」放进一个高度无界的 Column，里面写 `weight(fill = false)` 会算成 0，
 * 整块只剩控制栏在中间 —— 用户看到的就是"画面跑最顶、进度条跑最底"。
 * r675 起控制栏改为**浮在画面底部**（再按底部操作行高度上移），画面吃满可用高度、不再被
 * 控制栏高度压小；高度仍然自己算，按宽高比封顶。
 */
class VideoLayoutTest {

    /** 与 `VideoPlayerSurface` 里的一致：可用高度不扣控制栏，直接按宽高比封顶。 */
    private fun videoHeightPx(
        containerWidth: Float,
        containerHeight: Float,
        aspectRatio: Float
    ): Float {
        val aspect = if (aspectRatio > 0f) aspectRatio else 16f / 9f
        return minOf(containerWidth / aspect, containerHeight).coerceAtLeast(0f)
    }

    @Test
    fun wideVideoIsLimitedByWidth() {
        // 竖屏 1080×2400，16:9 视频：宽度先到顶，高度只有 1080/1.78=607。
        val h = videoHeightPx(1080f, 2400f, 16f / 9f)

        assertEquals(607.5f, h, 0.5f)
    }

    @Test
    fun tallVideoIsLimitedByAvailableHeight() {
        // 竖屏视频（9:16）：宽度先到顶 —— 1080 / (9/16) = 1920，短于容器 2400。
        val h = videoHeightPx(1080f, 2400f, 9f / 16f)

        assertEquals(1920f, h, 1f)
    }

    @Test
    fun unknownAspectFallsBackToSixteenNine() {
        val h = videoHeightPx(1080f, 2400f, 0f)

        assertEquals(607.5f, h, 0.5f)
    }

    @Test
    fun containerHeightCapsVideo() {
        val h = videoHeightPx(1080f, 200f, 16f / 9f)

        assertEquals(200f, h, 0.5f)
    }
}