package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r354（B13）：点按 LIVE 后的自动收尾延时必须从 onPrepared 起算，
 * 保证「至少播完一遍」且不低于原 2500ms 口径（spec 352）。
 */
class LivePlaybackTimingTest {

    @Test
    fun shortClipKeepsTheOriginal2500msFloor() {
        // 合成探针约 1s：1s + 300ms 仍低于保底，走 2500ms。
        assertEquals(2500L, LivePlaybackTiming.autoStopDelayMs(1000))
        // bounce.mp4 2.3s 已越过 2200ms 边界，按「播完一遍 + 300ms」= 2600ms，
        // 这样才能保证可见播放窗口 ≥ 视频时长。
        assertEquals(2600L, LivePlaybackTiming.autoStopDelayMs(2300))
    }

    @Test
    fun longClipWaitsForOneFullPlaybackPlusMargin() {
        assertEquals(3300L, LivePlaybackTiming.autoStopDelayMs(3000))
        assertEquals(10300L, LivePlaybackTiming.autoStopDelayMs(10000))
    }

    @Test
    fun boundaryAt2200IsExactlyTheFloor() {
        assertEquals(2500L, LivePlaybackTiming.autoStopDelayMs(2200))
    }

    @Test
    fun invalidDurationNeverProducesNegativeDelay() {
        assertEquals(2500L, LivePlaybackTiming.autoStopDelayMs(0))
        assertEquals(2500L, LivePlaybackTiming.autoStopDelayMs(-1))
        assertEquals(2500L, LivePlaybackTiming.autoStopDelayMs(Int.MIN_VALUE))
    }
}
