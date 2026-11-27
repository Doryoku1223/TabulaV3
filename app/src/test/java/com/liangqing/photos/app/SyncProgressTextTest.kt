package com.liangqing.photos.app

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * task: i18n-cleanup —— 忙态文案已迁资源，纯函数只返回资源键。
 * 本测试钉住「每个阶段文案不同 / 非扫描态没有忙态文案」两条原意。
 */
class SyncProgressTextTest {

    @Test
    fun everyBusyPhaseHasItsOwnWording() {
        val keys = SyncPhase.entries.map { SyncUiState.Scanning(it).progressTextRes() }
        assertEquals(SyncPhase.entries.size, keys.toSet().size)
        assertEquals(R.string.sync_prog_scan, SyncUiState.Scanning(SyncPhase.SCAN).progressTextRes())
        assertEquals(R.string.sync_prog_execute, SyncUiState.Scanning(SyncPhase.EXECUTE).progressTextRes())
    }

    @Test
    fun aSettledStateHasNoProgressText() {
        assertNull(SyncUiState.Idle.progressTextRes())
        assertNull(SyncUiState.Failed("断连了").progressTextRes())
    }
}
