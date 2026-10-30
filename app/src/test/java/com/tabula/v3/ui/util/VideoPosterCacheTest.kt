package com.tabula.v3.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 崩溃现场：`java.lang.OutOfMemoryError` 于无障碍遍历时的 80 字节分配。
 * 真正吃满堆的是**按原始分辨率缓存的视频封面帧**（4K 一帧 ≈33 MB，旧实现按"12 条"计上限）。
 * 这里钉住"缓存上限按字节算，且不超过 32 MB / 堆的 1/8"。
 */
class VideoPosterCacheTest {

    @Test
    fun cacheBudgetIsAByteBudgetAndCapped() {
        val budget = VideoPoster.cacheBudgetBytes(maxHeapBytes = 256L * 1024 * 1024)
        assertEquals(32 * 1024 * 1024L, budget)
        assertTrue("预算必须小于堆的 1/3，否则一帧都放不下就要 GC", budget < 256L * 1024 * 1024 / 3)
    }

    @Test
    fun smallHeapGetsASmallerBudget() {
        val budget = VideoPoster.cacheBudgetBytes(maxHeapBytes = 128L * 1024 * 1024)
        assertEquals(16L * 1024 * 1024, budget)
    }

    @Test
    fun oneScaledFrameAlwaysFitsTheBudget() {
        val budget = VideoPoster.cacheBudgetBytes(256L * 1024 * 1024)
        val oneFrameBytes = 1080L * 1440 * 4
        assertTrue("降采样后单帧必须能进缓存，否则等于没缓存", oneFrameBytes <= budget)
    }
}
