package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StagedDeleteStateTest {

    @Test
    fun stageMergesWithoutDuplicatesAndKeepsOrder() {
        val s = StagedDeleteState()
            .stage(listOf("a", "b"))
            .stage(listOf("b", "c"))
        assertEquals(listOf("a", "b", "c"), s.requestsOnSubmit())
        assertEquals(3, s.size)
    }

    @Test
    fun stagingNeverProducesDeleteRequests() {
        // 关键红线：标记待删是纯本地状态，绝不能发出 WebDAV DELETE。
        val s = StagedDeleteState().stage(listOf("a", "b", "c"))
        assertTrue(s.requestsWhileStaged().isEmpty())
        assertEquals(3, s.requestsOnSubmit().size)
    }

    @Test
    fun unstageRemovesOnlyThatKeyAndCancelAllClears() {
        val s = StagedDeleteState().stage(listOf("a", "b", "c"))
        val afterUnstage = s.unstage("b")
        assertEquals(listOf("a", "c"), afterUnstage.requestsOnSubmit())
        assertTrue("b" !in afterUnstage)
        assertTrue(afterUnstage.cancelAll().isEmpty)
    }

    @Test
    fun leavingPageMustCommitInsteadOfSilentlyCancelling() {
        val empty = StagedDeleteState()
        assertFalse(empty.shouldCommitOnLeave())
        assertTrue(empty.requestsOnSubmit().isEmpty())

        val staged = StagedDeleteState().stage(listOf("a", "b"))
        assertTrue(staged.shouldCommitOnLeave())
        assertEquals(listOf("a", "b"), staged.requestsOnSubmit())
    }

    @Test
    fun cancelAllThenLeaveDoesNotCommitAnything() {
        val s = StagedDeleteState().stage(listOf("a", "b")).cancelAll()
        assertFalse(s.shouldCommitOnLeave())
        assertTrue(s.requestsOnSubmit().isEmpty())
    }
}
