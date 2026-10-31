package com.liangqing.photos.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 批量闸门。写松了，一次误滑就会带走一整批文件；写太紧，恢复隔离区都做不了。
 * 这两条边界都必须被钉住。
 */
class DeckBulkGateTest {

    @Test
    fun smallBatchGoesStraightThrough() {
        val verdict = DeckBulkGate.evaluate(count = 5, allowBulk = false, threshold = 300)

        assertTrue(verdict.allowed)
        assertFalse(verdict.needsConfirmation)
        assertNull(verdict.message)
    }

    @Test
    fun exactlyAtThresholdIsStillAllowed() {
        assertTrue(DeckBulkGate.evaluate(count = 300, allowBulk = false, threshold = 300).allowed)
    }

    @Test
    fun overThresholdNeedsAConfirmation() {
        val verdict = DeckBulkGate.evaluate(count = 301, allowBulk = false, threshold = 300)

        assertFalse("没放行时不能直接执行", verdict.allowed)
        assertTrue("但要让用户确认一次，而不是直接拒绝", verdict.needsConfirmation)
        assertTrue(verdict.message!!.contains("301"))
        assertTrue(verdict.message!!.contains("300"))
    }

    @Test
    fun bulkAllowSwitchLiftsTheGate() {
        val verdict = DeckBulkGate.evaluate(count = 5000, allowBulk = true, threshold = 300)

        assertTrue(verdict.allowed)
        assertFalse(verdict.needsConfirmation)
    }

    @Test
    fun restoreOnlyIsNeverBlocked() {
        // 放回是可逆的、而且是把东西救回来；拦住它等于让人无法恢复。
        val verdict = DeckBulkGate.evaluate(
            count = 5000,
            allowBulk = false,
            threshold = 300,
            isRestoreOnly = true
        )

        assertTrue(verdict.allowed)
        assertFalse(verdict.needsConfirmation)
    }

    @Test
    fun emptyBatchIsRejectedQuietly() {
        val verdict = DeckBulkGate.evaluate(count = 0, allowBulk = true)

        assertFalse(verdict.allowed)
        assertFalse("空批次不需要弹确认", verdict.needsConfirmation)
        assertEquals("没有要处理的项。", verdict.message)
    }
}
