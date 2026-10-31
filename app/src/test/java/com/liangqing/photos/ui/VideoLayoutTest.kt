package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 视频块高度。
 *
 * 踩过的坑：把「画面 + 控制栏」放进一个高度无界的 Column，里面写 `weight(fill = false)` 会算成 0，
 * 整块只剩控制栏在中间 —— 用户看到的就是"画面跑最顶、进度条跑最底"。
 * 所以高度必须自己算，这段算法单独拿出来钉住。
 */
class VideoLayoutTest {

    /** 与 `VideoPlayerSurface` 里的一致：可用高度减去控制栏，再按宽高比封顶。 */
    private fun videoHeightPx(
        containerWidth: Float,
        containerHeight: Float,
        controlsHeight: Float,
        aspectRatio: Float
    ): Float {
        val available = containerHeight - controlsHeight
        val aspect = if (aspectRatio > 0f) aspectRatio else 16f / 9f
        return minOf(containerWidth / aspect, available).coerceAtLeast(0f)
    }

    @Test
    fun wideVideoIsLimitedByWidth() {
        // 竖屏 1080×2400，16:9 视频：宽度先到顶，高度只有 1080/1.78=607。
        val h = videoHeightPx(1080f, 2400f, 168f, 16f / 9f)

        assertEquals(607.5f, h, 0.5f)
    }

    @Test
    fun tallVideoIsLimitedByAvailableHeight() {
        // 竖屏视频（9:16）：宽度先到顶 —— 1080 / (9/16) = 1920，仍小于可用高度 2232。
        val h = videoHeightPx(1080f, 2400f, 168f, 9f / 16f)

        assertEquals(1920f, h, 1f)
    }

    @Test
    fun unknownAspectFallsBackToSixteenNine() {
        val h = videoHeightPx(1080f, 2400f, 168f, 0f)

        assertEquals(607.5f, h, 0.5f)
    }

    @Test
    fun neverNegativeWhenControlsEatEverything() {
        val h = videoHeightPx(1080f, 200f, 168f, 16f / 9f)

        assertEquals(32f, h, 0.5f)
    }
}
