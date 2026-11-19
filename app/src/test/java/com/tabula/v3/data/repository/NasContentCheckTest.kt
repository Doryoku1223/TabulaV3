package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r644：内容校验口径。钉住三件事：样本区间（头尾各 256 KB、小文件整份）、
 * 摘要对头尾/顺序敏感、结论「拉不到不冒充一样」。
 */
class NasContentCheckTest {

    private val sample = NasContentCheck.SAMPLE_BYTES.toLong()

    @Test
    fun `大文件取头尾两段不下载中间`() {
        val ranges = NasContentCheck.ranges(10L * 1024 * 1024)
        assertEquals(0L, ranges.head.first)
        assertEquals(sample - 1, ranges.head.last)
        assertEquals(10L * 1024 * 1024 - sample, ranges.tail?.first)
        assertEquals(10L * 1024 * 1024 - 1, ranges.tail?.last)
    }

    @Test
    fun `不超过两倍窗口的文件取整份`() {
        listOf(1L, 1024L, sample, sample * 2).forEach { size ->
            val ranges = NasContentCheck.ranges(size)
            assertEquals(0L, ranges.head.first)
            assertEquals(size - 1, ranges.head.last)
            assertNull(ranges.tail)
        }
        // 刚过两倍窗口就回到头尾抽样
        val justOver = NasContentCheck.ranges(sample * 2 + 1)
        assertEquals(sample - 1, justOver.head.last)
        assertEquals(sample + 1, justOver.tail?.first)
    }

    @Test
    fun `摘要认内容也认头尾顺序`() {
        val head = ByteArray(64) { it.toByte() }
        val tail = ByteArray(64) { (it + 100).toByte() }
        assertEquals(NasContentCheck.digest(head, tail), NasContentCheck.digest(head, tail))
        assertNotEquals(NasContentCheck.digest(head, tail), NasContentCheck.digest(tail, head))
        assertNotEquals(NasContentCheck.digest(head, null), NasContentCheck.digest(head, tail))
        assertEquals(64, NasContentCheck.digest(head, null).length)
    }

    @Test
    fun `同组摘要一致才算内容一致`() {
        assertEquals(
            NasContentCheck.Verdict.SAME,
            NasContentCheck.verdict(listOf("a", "a", "a"))
        )
        assertEquals(
            NasContentCheck.Verdict.DIFFERS,
            NasContentCheck.verdict(listOf("a", "a", "b"))
        )
    }

    @Test
    fun `拉不到不冒充一样`() {
        assertEquals(
            NasContentCheck.Verdict.UNKNOWN,
            NasContentCheck.verdict(listOf("a", null))
        )
        assertEquals(
            NasContentCheck.Verdict.UNKNOWN,
            NasContentCheck.verdict(listOf(null, null))
        )
        // 已经证明有一对不同，哪怕第三份拉不到也是「不同」
        assertEquals(
            NasContentCheck.Verdict.DIFFERS,
            NasContentCheck.verdict(listOf("a", "b", null))
        )
        assertEquals(
            NasContentCheck.Verdict.UNKNOWN,
            NasContentCheck.verdict(listOf("a"))
        )
    }
}
