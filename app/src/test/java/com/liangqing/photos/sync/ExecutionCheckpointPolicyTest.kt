package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r200 ⑥：执行层断点续传。
 *
 * 只保存「已完成身份键」，续的时候**重新扫描**生成新计划再跳过这些键 ——
 * 不序列化旧 SyncPlan（里面有 NasClient、路径对象等不可持久化引用，而且 NAS 状态可能已经变了，
 * 拿旧计划继续反而危险）。默认不动，用户点「继续上次」才用。
 */
class ExecutionCheckpointPolicyTest {

    private val now = 1_800_000_000_000L

    private fun cp(completed: Set<String>, total: Int = 5, at: Long = now) =
        ExecutionCheckpoint(total = total, completedKeys = completed, atMillis = at)

    @Test
    fun `剩余项保序且跳过已完成`() {
        val all = listOf("a@1", "b@2", "c@3", "d@4")
        val rest = ExecutionCheckpointPolicy.remaining(cp(setOf("a@1", "c@3"), total = 4), all)

        assertEquals(listOf("b@2", "d@4"), rest)
    }

    @Test
    fun `已完成的键不在新计划里也不报错`() {
        val rest = ExecutionCheckpointPolicy.remaining(cp(setOf("gone@9")), listOf("a@1", "b@2"))
        assertEquals(listOf("a@1", "b@2"), rest)
    }

    @Test
    fun `部分完成才提示继续 全完成或零完成都不提示`() {
        assertTrue(ExecutionCheckpointPolicy.shouldOffer(cp(setOf("a", "b"), total = 5), now))
        assertFalse("全做完不该再提示", ExecutionCheckpointPolicy.shouldOffer(cp(setOf("a", "b"), total = 2), now))
        assertFalse("一个都没做等于没有断点", ExecutionCheckpointPolicy.shouldOffer(cp(emptySet()), now))
    }

    @Test
    fun `超过 24 小时的断点过期 不拿昨天的进度今天续`() {
        val old = now - ExecutionCheckpointPolicy.TTL_MILLIS - 1
        assertTrue(ExecutionCheckpointPolicy.isExpired(cp(setOf("a"), at = old), now))
        assertFalse(ExecutionCheckpointPolicy.shouldOffer(cp(setOf("a"), at = old), now))
        assertFalse(ExecutionCheckpointPolicy.isExpired(cp(setOf("a"), at = now - 1000), now))
    }

    @Test
    fun `进度文案报真实兑现数 不报请求数`() {
        // task: i18n-batch2 —— 文案已进资源（nas_sync_resume_progress）；这里钉「用哪条键、传哪两个数」。
        val label = ExecutionCheckpointPolicy.progressLabel(cp(setOf("a", "b", "c"), total = 8))
        assertEquals(com.tabula.v3.R.string.nas_sync_resume_progress, label.resId)
        assertEquals(listOf(3, 8), label.args)
    }
}
