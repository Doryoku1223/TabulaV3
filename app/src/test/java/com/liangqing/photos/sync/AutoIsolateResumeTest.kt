package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r594 护栏：缓存态排队后的「续做/跳过」判定。
 *
 * 这条判定直接决定**搬哪些文件**，错一点就会拿旧清单指挥新扫描。
 * 三个必须成立的性质：
 * 1. 只搬到仍在本轮 NAS 独有清单里的项；
 * 2. 已不在的项一个都不能搬，且要单独计数（用户要看到「另有 N 项已跳过」）；
 * 3. 顺序跟用户勾选顺序一致（回执与日志读起来才对得上）。
 */
class AutoIsolateResumeTest {

    @Test
    fun allStillPresentRunsEverything() {
        val plan = AutoIsolateResume.plan(
            pending = listOf("a.jpg@100", "b.jpg@200"),
            present = setOf("a.jpg@100", "b.jpg@200", "c.jpg@300")
        )
        assertEquals(setOf("a.jpg@100", "b.jpg@200"), plan.run)
        assertTrue(plan.skipped.isEmpty())
        assertTrue(plan.hasWork)
    }

    @Test
    fun vanishedItemsAreSkippedNotRun() {
        val plan = AutoIsolateResume.plan(
            pending = listOf("a.jpg@100", "gone.jpg@200", "b.jpg@300"),
            present = setOf("a.jpg@100", "b.jpg@300")
        )
        assertEquals(setOf("a.jpg@100", "b.jpg@300"), plan.run)
        assertEquals(setOf("gone.jpg@200"), plan.skipped)
        assertTrue("跳过的项独立成组，回执里要报数", plan.skipped.size == 1)
    }

    @Test
    fun nothingLeftMeansNoWork() {
        val plan = AutoIsolateResume.plan(
            pending = listOf("gone1@1", "gone2@2"),
            present = emptySet()
        )
        assertFalse("一项都不在就不能起隔离", plan.hasWork)
        assertTrue(plan.run.isEmpty())
        assertEquals(2, plan.skipped.size)
    }

    @Test
    fun emptyPendingIsHarmless() {
        val plan = AutoIsolateResume.plan(pending = emptyList(), present = setOf("x@1"))
        assertFalse(plan.hasWork)
        assertTrue(plan.skipped.isEmpty())
    }

    @Test
    fun keepsSelectionOrder() {
        val plan = AutoIsolateResume.plan(
            pending = listOf("c@3", "a@1", "b@2"),
            present = setOf("a@1", "b@2", "c@3")
        )
        assertEquals(listOf("c@3", "a@1", "b@2"), plan.run.toList())
    }

    @Test
    fun sizeMismatchIsADifferentIdentity() {
        // 身份 key = displayName@size：同名文件大小变了就是另一份，不能当成同一项搬
        val plan = AutoIsolateResume.plan(
            pending = listOf("IMG_0001.jpg@1234"),
            present = setOf("IMG_0001.jpg@9999")
        )
        assertFalse(plan.hasWork)
        assertEquals(setOf("IMG_0001.jpg@1234"), plan.skipped)
    }
}
