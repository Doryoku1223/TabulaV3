package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 缩略图的纯计算部分。取字节与解码要真机网络，这里只锁住两个会直接决定"会不会把进程顶爆"的判断。
 */
class QuarantineThumbsTest {

    @Test
    fun sampleSizeStopsAtTheLargestPowerOfTwoStillAboveTarget() {
        assertEquals("4000px 原图按 168px 目标降到 250px，再翻一档就低于目标", 16, sampleSizeFor(4000, 3000, 168))
        assertEquals(1, sampleSizeFor(100, 80, 168))
        assertEquals(4, sampleSizeFor(1200, 900, 250))
    }

    @Test
    fun tinyOrUnknownDimensionsNeverProduceZeroSample() {
        // inSampleSize 必须 >= 1，0 会让解码器抛异常。
        assertEquals(1, sampleSizeFor(0, 0, 168))
        assertEquals(1, sampleSizeFor(1, 1, 168))
    }

    @Test
    fun hardCapKeepsLongestSideAtOrBelowMaxPx() {
        // 与 sampleSizeFor 的「软封顶 [target,2target)」相反：硬封顶取最小 2 的幂使最长边 <= maxPx，
        // 结果落在 (maxPx/2, maxPx]，内存有界。5000px 原图按 3072 封顶降到 2500px（≈28MB ARGB），不会近全尺寸解码。
        assertEquals(2, sampleSizeForCap(5000, 3750, 3072))
        assertEquals(2, sampleSizeForCap(6144, 4096, 3072))
        assertEquals(4, sampleSizeForCap(4000, 3000, 1600))
        // 已经不超过封顶就不降采样，避免无谓损失清晰度。
        assertEquals(1, sampleSizeForCap(3000, 2000, 3072))
        assertEquals(1, sampleSizeForCap(3072, 2304, 3072))
    }

    @Test
    fun hardCapResultNeverExceedsMaxPxAcrossSizes() {
        for (src in intArrayOf(1600, 3000, 4000, 5000, 6144, 8000, 12000)) {
            val sample = sampleSizeForCap(src, src * 3 / 4, 3072)
            assertTrue("sample>=1", sample >= 1)
            assertTrue("最长边 $src/$sample 必须 <= 3072", src / sample <= 3072)
        }
    }

    @Test
    fun hardCapGuardsZeroAndUnknownDimensions() {
        assertEquals(1, sampleSizeForCap(0, 0, 3072))
        assertEquals(1, sampleSizeForCap(1, 1, 3072))
        assertEquals(1, sampleSizeForCap(4000, 3000, 0))
    }

    @Test
    fun videoDetectionIsCaseInsensitiveAndExtensionOnly() {
        assertTrue(isVideoName("VID_20250613_143019.mp4"))
        assertTrue(isVideoName("Clip.MOV"))
        assertFalse(isVideoName("MVIMG_20240209_163658.jpg"))
        assertFalse("没有扩展名不能猜它是视频", isVideoName("noext"))
    }
}
