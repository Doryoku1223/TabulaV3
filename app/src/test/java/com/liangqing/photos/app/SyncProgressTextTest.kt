package com.liangqing.photos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncProgressTextTest {

    @Test
    fun everyBusyPhaseHasItsOwnWording() {
        val texts = SyncPhase.entries.map { SyncUiState.Scanning(it).progressText() }
        assertEquals(SyncPhase.entries.size, texts.toSet().size)
        assertEquals("扫描中…", SyncUiState.Scanning(SyncPhase.SCAN).progressText())
        assertEquals("正在执行本轮同步…", SyncUiState.Scanning(SyncPhase.EXECUTE).progressText())
    }

    @Test
    fun aSettledStateHasNoProgressText() {
        assertEquals("", SyncUiState.Idle.progressText())
        assertEquals("", SyncUiState.Failed("断连了").progressText())
    }
}
