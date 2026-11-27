package com.liangqing.photos.app

import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.QuarantinedItem
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 批量还原的汇总规则。这里出错的代价是把没搬回去的文件当成已还原 —— 手机端恢复弹窗会
 * 引导用户去恢复一个根本不在原位的文件，所以成功集合必须从结果精确反推，绝不能前缀猜。
 */
class RestoreBatchSummaryTest {

    /** task: i18n-batch2 —— 真实文案在资源里（qvm_no_result），测试只关心「这句按语言传进来了」。 */
    private val NO_RESULT = "NO_RESULT"

    private fun item(name: String) = QuarantinedItem(
        path = NasPath.of("/q/$name"),
        originalPath = NasPath.of("/photos/$name"),
        month = "2026-10",
        displayName = name,
        sizeBytes = 1L,
        lastModifiedMillis = null
    )

    @Test
    fun allSuccessRestoresEverythingInOrder() {
        val items = listOf(item("a.jpg"), item("b.jpg"), item("c.jpg"))
        val results = items.associateWith { NasOutcome.Success }
        val summary = summarizeRestoreBatch(items, results, NO_RESULT)

        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), summary.restored.map { it.displayName })
        assertEquals(3, summary.okCount)
        assertEquals(0, summary.failedCount)
        assertEquals(emptyList<String>(), summary.failures)
    }

    /** 失败与成功交错：成功集合只含真正搬回去的，顺序仍按调用方给的原序。 */
    @Test
    fun interleavedFailuresOnlyCountActualRestores() {
        val a = item("a.jpg")
        val b = item("b.jpg")
        val c = item("c.jpg")
        val items = listOf(a, b, c)
        val results = mapOf(
            a to NasOutcome.Failed(attempts = 3, lastError = "409 Conflict"),
            b to NasOutcome.Success,
            c to NasOutcome.Success
        )
        val summary = summarizeRestoreBatch(items, results, NO_RESULT)

        // 旧实现 items.take(ok) 会把失败的 a.jpg 也塞进"已还原"——这正是要钉死的坑。
        assertEquals(listOf("b.jpg", "c.jpg"), summary.restored.map { it.displayName })
        assertEquals(listOf("a.jpg: 409 Conflict"), summary.failures)
        assertEquals(2, summary.okCount)
        assertEquals(1, summary.failedCount)
    }

    @Test
    fun allFailuresRestoresNothing() {
        val items = listOf(item("x.mp4"), item("y.mp4"))
        val results = items.associateWith { NasOutcome.Failed(attempts = 2, lastError = "502") }
        val summary = summarizeRestoreBatch(items, results, NO_RESULT)

        assertEquals(0, summary.okCount)
        assertEquals(2, summary.failedCount)
        assertEquals(listOf("x.mp4: 502", "y.mp4: 502"), summary.failures)
    }

    @Test
    fun missingResultIsTreatedAsFailureNotSuccess() {
        // 并发结果丢条目是异常情况：宁可算失败让人重试，也不能静默当成成功。
        val a = item("a.jpg")
        val summary = summarizeRestoreBatch(listOf(a), emptyMap(), NO_RESULT)
        assertEquals(0, summary.okCount)
        assertEquals(1, summary.failedCount)
        assertEquals(listOf("a.jpg: $NO_RESULT"), summary.failures)
    }
}
