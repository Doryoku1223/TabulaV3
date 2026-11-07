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
        // r264：这一条正是 G18 的复发面——自动排队永不重算当前版本的失败，
        // 出口只有 ImageHashCache.clearFailures() + 「重新补算」。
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

    @Test
    fun `失败原因取出现最多的那条`() {
        val counts = mutableMapOf<String, Int>()
        HashBackfillPolicy.mergeFailureCounts(
            counts,
            listOf("Cannot open input stream", "OOM", "Cannot open input stream")
        )
        assertEquals("Cannot open input stream", HashBackfillPolicy.topFailureReason(counts))
        assertEquals(2, counts["Cannot open input stream"])
        assertEquals(3, counts.values.sum())
    }

    @Test
    fun `空原因不进台账`() {
        val counts = mutableMapOf<String, Int>()
        HashBackfillPolicy.mergeFailureCounts(counts, listOf("", "  "))
        assertTrue(counts.isEmpty())
        assertEquals("", HashBackfillPolicy.topFailureReason(counts))
    }

    @Test
    fun `全算成时不占版面`() {
        assertEquals("", HashBackfillPolicy.outcomeText(20592, 0, ""))
        assertEquals("", HashBackfillPolicy.outcomeText(20592, 0, "Cannot open input stream"))
    }

    @Test
    fun `整库失败要说出原因`() {
        assertEquals(
            "指纹全库算失败：Cannot open input stream",
            HashBackfillPolicy.outcomeText(0, 20592, "Cannot open input stream")
        )
    }

    @Test
    fun `部分失败与没记到原因是两句话`() {
        assertEquals(
            "指纹有 3 张没算出来：OOM",
            HashBackfillPolicy.outcomeText(100, 3, "OOM")
        )
        assertEquals("指纹全库算失败 · 原因未记录", HashBackfillPolicy.outcomeText(0, 5, ""))
        assertEquals("指纹有 5 张没算出来", HashBackfillPolicy.outcomeText(10, 5, ""))
    }

    @Test
    fun `长原因不上屏，只指路诊断信息，保证一行装得下`() {
        val long = "ImageDecoder: java.lang.IllegalArgumentException: Failed to decode"
        assertEquals(
            "指纹全库算失败 · 原因见诊断信息",
            HashBackfillPolicy.outcomeText(0, 20592, long)
        )
        assertEquals(
            "指纹有 12 张没算出来 · 原因见诊断信息",
            HashBackfillPolicy.outcomeText(100, 12, long)
        )
        // 短原因原样上屏
        assertEquals(
            "指纹全库算失败：Decode failed",
            HashBackfillPolicy.outcomeText(0, 5, "Decode failed")
        )
        // 两种写法都不超过一行能装的 24 个汉字位
        assertTrue(HashBackfillPolicy.outcomeText(0, 5, long).length <= 17)
    }

    @Test
    fun `诊断行区分没跑_在跑_有失败`() {
        assertEquals("还没有补算记录", HashBackfillPolicy.diagnosticsLine(false, 0, 0, ""))
        assertEquals(
            "后台补算进行中（这一轮的成功/失败数还没写回）",
            HashBackfillPolicy.diagnosticsLine(true, 0, 0, "")
        )
        assertEquals(
            "上一轮补算：成功 20,592 · 失败 0",
            HashBackfillPolicy.diagnosticsLine(false, 20592, 0, "")
        )
        assertEquals(
            "上一轮补算：成功 0 · 失败 51,307 · 原因：Decode failed",
            HashBackfillPolicy.diagnosticsLine(false, 0, 51307, "Decode failed")
        )
    }
}
