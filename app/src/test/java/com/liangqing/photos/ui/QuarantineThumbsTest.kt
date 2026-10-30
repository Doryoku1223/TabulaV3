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
    fun videoDetectionIsCaseInsensitiveAndExtensionOnly() {
        assertTrue(isVideoName("VID_20250613_143019.mp4"))
        assertTrue(isVideoName("Clip.MOV"))
        assertFalse(isVideoName("MVIMG_20240209_163658.jpg"))
        assertFalse("没有扩展名不能猜它是视频", isVideoName("noext"))
    }
}
