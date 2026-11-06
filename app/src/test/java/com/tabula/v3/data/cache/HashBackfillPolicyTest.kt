package com.tabula.v3.data.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** r243：后台补算编排的红测试。 */
class HashBackfillPolicyTest {

    @Test
    fun `已成功的不再补算_未缓存的要算`() {
        val all = listOf("a", "b", "c")
        val cached = mapOf("a" to HashCachePolicy.STATUS_SUCCESS)
        assertEquals(
            listOf("b", "c"),
            HashBackfillPolicy.pendingKeys(all, cached, HashCachePolicy.CURRENT_VERSION)
        )
    }

    @Test
    fun `旧版本失败的要重算_当前版本失败的不反复算`() {
        val all = listOf("failed")
        val failed = mapOf("failed" to HashCachePolicy.STATUS_FAILED)
        assertEquals(listOf("failed"), HashBackfillPolicy.pendingKeys(all, failed, 1))
        assertTrue(
            HashBackfillPolicy.pendingKeys(all, failed, HashCachePolicy.CURRENT_VERSION).isEmpty()
        )
    }

    @Test
    fun `同一个 URI 只算一次`() {
        val all = listOf("x", "x", "y", "x")
        assertEquals(listOf("x", "y"), HashBackfillPolicy.pendingKeys(all, emptyMap(), 2))
    }

    @Test
    fun `空库与全已算完都不产生待算项`() {
        assertTrue(HashBackfillPolicy.pendingKeys(emptyList(), emptyMap(), 2).isEmpty())
        val all = listOf("a", "b")
        val cached = all.associateWith { HashCachePolicy.STATUS_SUCCESS }
        assertTrue(HashBackfillPolicy.pendingKeys(all, cached, 2).isEmpty())
    }

    @Test
    fun `进度按已算除以总数且钳在 0 到 1`() {
        assertEquals(0.3f, HashBackfillPolicy.progress(3, 10), 0.001f)
        assertEquals(0f, HashBackfillPolicy.progress(-5, 10), 0f)
        assertEquals(1f, HashBackfillPolicy.progress(20, 10), 0f)
        assertEquals(1f, HashBackfillPolicy.progress(0, 0), 0f)
    }

    @Test
    fun `完成判定：没有待算项也算完成`() {
        assertTrue(HashBackfillPolicy.isComplete(10, 10))
        assertTrue(HashBackfillPolicy.isComplete(0, 0))
        assertFalse(HashBackfillPolicy.isComplete(9, 10))
    }

    @Test
    fun `进度文案带千分位且明说不影响使用`() {
        assertEquals(
            "后台补算指纹 3,000 / 20,592 · 不影响使用",
            HashBackfillPolicy.progressText(3000, 20592)
        )
    }

    @Test
    fun `有待算项且没任务在跑才排队`() {
        assertTrue(HashBackfillPolicy.shouldEnqueue(10, false))
        assertFalse(HashBackfillPolicy.shouldEnqueue(10, true))
        assertFalse(HashBackfillPolicy.shouldEnqueue(0, false))
    }
}
