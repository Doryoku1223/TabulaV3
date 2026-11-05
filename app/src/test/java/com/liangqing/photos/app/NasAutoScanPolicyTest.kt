package com.liangqing.photos.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r201：冷启动 NAS 自动扫描 = 既有节流 + 新增 WiFi 约束。
 * 「首次必扫 / 失败重试」靠 lastScanAt=0，节流语义与 NasAutoScanThrottleTest 保持同一处实现。
 */
class NasAutoScanPolicyTest {

    private val now = 1_800_000_000_000L

    private fun should(
        interval: Int,
        last: Long,
        wifi: Boolean = true,
        metered: Boolean = false
    ) = NasAutoScanPolicy.shouldAutoScan(interval, last, now, wifi, metered)

    @Test fun `首次扫_WiFi下必扫_不受15分钟间隔影响`() {
        assertTrue(should(15, 0L))
        assertTrue(should(30, 0L))
        assertTrue(should(0, 0L))
    }

    @Test fun `移动数据下跳过_哪怕从没扫过`() {
        assertFalse(should(15, 0L, wifi = false))
        assertFalse(should(0, 0L, wifi = false))
    }

    @Test fun `被标成计费的WiFi也跳过`() {
        assertFalse(should(15, 0L, wifi = true, metered = true))
        assertFalse(should(0, now - 60_000L, wifi = true, metered = true))
    }

    @Test fun `无网络时跳过_下次开App仍会因lastScanAt为0重试`() {
        assertFalse(should(15, 0L, wifi = false, metered = false))
        assertTrue("连上 WiFi 的下一轮仍要扫", should(15, 0L))
    }

    @Test fun `十四分钟内跳过_十六分钟到期要扫`() {
        assertFalse(should(15, now - 14 * 60_000L))
        assertTrue(should(15, now - 16 * 60_000L))
        assertFalse("到期但不在 WiFi 也跳过", should(15, now - 16 * 60_000L, wifi = false))
    }

    @Test fun `用户设成仅手动_任何网络都不自动扫`() {
        assertFalse(should(-1, 0L))
        assertFalse(should(-1, now - 86_400_000L))
    }

    @Test fun `每次都扫的设置也仍限WiFi`() {
        assertTrue(should(0, now - 1_000L))
        assertFalse(should(0, now - 1_000L, wifi = false))
    }

    @Test fun `wifiAllows只认非计费的WiFi传输`() {
        assertTrue(NasAutoScanPolicy.wifiAllows(true, false))
        assertFalse(NasAutoScanPolicy.wifiAllows(true, true))
        assertFalse(NasAutoScanPolicy.wifiAllows(false, false))
        assertFalse(NasAutoScanPolicy.wifiAllows(false, true))
    }
}
