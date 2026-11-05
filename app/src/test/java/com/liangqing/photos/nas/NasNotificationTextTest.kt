package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r200 ⑤：后台扫描完成通知与「大批差异」第二条通知的文案/阈值。
 * 通知只由后台 Worker 发（前台用户正看着，不该被同一条消息打扰）。
 */
class NasNotificationTextTest {

    @Test
    fun `差异总数是三类之和`() {
        assertEquals(0, NasNotificationText.diffCount(0, 0, 0))
        assertEquals(13, NasNotificationText.diffCount(5, 6, 2))
    }

    @Test
    fun `达到阈值才发第二条 临界值要包含`() {
        assertFalse(NasNotificationText.shouldNotifyLargeDiff(0))
        assertFalse(NasNotificationText.shouldNotifyLargeDiff(NasNotificationText.LARGE_DIFF_THRESHOLD - 1))
        assertTrue(NasNotificationText.shouldNotifyLargeDiff(NasNotificationText.LARGE_DIFF_THRESHOLD))
        assertTrue(NasNotificationText.shouldNotifyLargeDiff(300))
    }

    @Test
    fun `扫描完成文案带两侧总数与四类差异`() {
        val body = NasNotificationText.scanBody(
            nasTotal = 228, phoneTotal = 2563, aligned = 0,
            nasOnly = 228, phoneOnly = 2563, sizeMismatch = 0,
            outcomeLabel = "规模熔断"
        )

        assertTrue(body.contains("规模熔断"))
        assertTrue(body.contains("NAS 228"))
        assertTrue(body.contains("手机 2563"))
        assertTrue(body.contains("对齐 0"))
        assertTrue(body.contains("NAS 独有 228"))
        assertTrue(body.contains("手机独有 2563"))
    }

    @Test
    fun `大批差异标题带确切项数 不写模糊词`() {
        val title = NasNotificationText.largeDiffTitle(128)
        assertTrue(title.contains("128"))
        assertTrue(NasNotificationText.largeDiffBody(128).contains("128"))
    }

    @Test
    fun `通知渠道固定 不随轮次变`() {
        assertEquals("liangqing_nas_scan", NasNotificationText.CHANNEL_ID)
        assertEquals("NAS 后台扫描完成", NasNotificationText.scanTitle())
    }
}
