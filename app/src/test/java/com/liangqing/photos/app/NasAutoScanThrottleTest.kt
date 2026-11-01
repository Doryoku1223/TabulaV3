package com.liangqing.photos.app

import com.liangqing.photos.app.NasSyncViewModel.Companion.shouldAutoScan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 冷启动自动扫描的节流判定（A4 方案 A）。
 *
 * 语义：0 = 每次都扫；15/30 = 距上次成功扫描不足间隔就跳过；-1 = 只手动扫；
 * 从未扫过（lastScanAt=0）永远要扫 —— 不然第一次用节流设置的用户永远等不来第一次扫描。
 * 手动刷新不走这里，永远立即扫。
 */
class NasAutoScanThrottleTest {

    private val now = 1_800_000_000_000L

    @Test fun `每次都扫_永远要扫`() {
        assertTrue(shouldAutoScan(0, now - 1_000, now))
        assertTrue(shouldAutoScan(0, now, now))
    }

    @Test fun `仅手动_永远不自动扫`() {
        assertFalse(shouldAutoScan(-1, 0, now))
        assertFalse(shouldAutoScan(-1, now - 3_600_000, now))
    }

    @Test fun `十五分钟间隔_期内跳过_到期要扫`() {
        val last = now - 14 * 60_000L
        assertFalse("14 分钟前扫过，还没到 15 分钟", shouldAutoScan(15, last, now))
        val lastExpired = now - 16 * 60_000L
        assertTrue("16 分钟前扫过，已到期", shouldAutoScan(15, lastExpired, now))
    }

    @Test fun `从未扫过_无论间隔都要扫`() {
        assertTrue(shouldAutoScan(15, 0, now))
        assertTrue(shouldAutoScan(30, 0, now))
    }

    @Test fun `失败后的重试不受节流压制_因为失败不记时刻`() {
        // 失败不写 lastScanAtMillis（保持 0），等效于从未扫过 —— 必然要重试
        assertTrue(shouldAutoScan(15, 0, now))
    }
}
