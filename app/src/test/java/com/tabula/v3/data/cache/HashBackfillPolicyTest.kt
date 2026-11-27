package com.tabula.v3.data.cache

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** r243：后台补算编排的红测试。task: i18n-tail-3：文案断言改成「资源键 + 参数」。 */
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
        val text = HashBackfillPolicy.progressText(3000, 20592)
        assertEquals(R.string.hbp_progress, text.resId)
        assertEquals(listOf<Any>("3,000", "20,592"), text.args)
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
        // null = 整行不出现（原来是空串，靠 isNotBlank 判）。
        assertNull(HashBackfillPolicy.outcomeText(28451, 0))
        assertNull(HashBackfillPolicy.outcomeText(0, 0))
    }

    @Test
    fun `整库失败与部分失败是两句话`() {
        assertEquals(R.string.hbp_outcome_all_failed, HashBackfillPolicy.outcomeText(0, 20592)?.resId)
        assertEquals(R.string.hbp_outcome_partial, HashBackfillPolicy.outcomeText(28451, 3)?.resId)
        assertEquals(listOf<Any>("3"), HashBackfillPolicy.outcomeText(28451, 3)?.args)
        assertEquals(listOf<Any>("20,592"), HashBackfillPolicy.outcomeText(10, 20592)?.args)
    }

    @Test
    fun `这一行绝不放原因——真机把它截断过`() {
        // 真机那一格 942px 比模拟器 854px 还宽，却仍把 `Cannot open input stream` 截成 `…input strea`：
        // 不同 ROM 默认字体宽度不同，用像素反推字符数本身就不成立。
        // ⇒ 文案与原因解耦，原因只在 diagnosticsLine 出现（那一行不限长度）。
        val line = HashBackfillPolicy.outcomeText(28352, 3)!!
        assertEquals(R.string.hbp_outcome_partial, line.resId)
        // 禁令保留：结果行的任何参数里都不许出现失败原因原文。
        assertFalse(line.args.any { it.toString().contains("Cannot") })
        val diag = HashBackfillPolicy.diagnosticsLine(false, 28352, 3, "Cannot open input stream")
        assertTrue(diag.args.any { it.toString().contains("Cannot open input stream") })
    }

    @Test
    fun `诊断行区分没统计_在跑_有失败`() {
        assertEquals(
            R.string.hbp_diag_not_counted,
            HashBackfillPolicy.diagnosticsLine(false, 0, 0, "").resId
        )
        assertEquals(
            R.string.hbp_diag_running,
            HashBackfillPolicy.diagnosticsLine(true, 0, 0, "").resId
        )
        assertEquals(
            listOf<Any>("28,451", "0"),
            HashBackfillPolicy.diagnosticsLine(false, 28451, 0, "").args
        )
        val withReason = HashBackfillPolicy.diagnosticsLine(false, 0, 51307, "Decode failed")
        assertEquals(R.string.hbp_diag_counts_reason, withReason.resId)
        assertEquals(listOf<Any>("0", "51,307", "Decode failed"), withReason.args)
    }

    @Test
    fun `全库口径：早就算完的设备也能报出被钉死的那几条`() {
        // 真机实测（236/0.53.88）：28454 条记录里 28451 成功、3 条失败，且没有"新一轮补算"。
        // r264 的"上一轮"口径在这种情况下什么都不说；r265 起按全库报，这 3 条必须露出来。
        assertEquals(R.string.hbp_outcome_partial, HashBackfillPolicy.outcomeText(28451, 3)?.resId)
        assertEquals(
            listOf<Any>("28,451", "3"),
            HashBackfillPolicy.diagnosticsLine(false, 28451, 3, "").args
        )
        // 全库一条都没算出来时，仍然要说"全库失败"而不是"有 N 张没算出来"
        assertEquals(R.string.hbp_outcome_all_failed, HashBackfillPolicy.outcomeText(0, 28454)?.resId)
    }
}
