package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** r268：把「哪些异常该重试」钉成纯函数，别让 Worker 的 catch 一句话决定。 */
class NasWorkFailurePolicyTest {

    @Test
    fun `网络类异常交给 WorkManager 退避重试`() {
        listOf(
            IOException("connection reset"),
            SocketTimeoutException("read timed out"),
            UnknownHostException("nas.local")
        ).forEach { error ->
            assertEquals(WorkFailure.RETRY, NasWorkFailurePolicy.classify(error))
        }
    }

    @Test
    fun `编程与配置错误是终态，不再空转重试`() {
        listOf(
            IllegalStateException("room closed"),
            IllegalArgumentException("bad scope key"),
            NullPointerException(),
            SecurityException("no permission")
        ).forEach { error ->
            assertEquals(WorkFailure.TERMINAL, NasWorkFailurePolicy.classify(error))
        }
    }

    @Test
    fun `失败原因压成一行且限长`() {
        val longMessage = "x".repeat(500)
        val note = NasWorkFailurePolicy.note(RuntimeException("首行\n第二行 $longMessage"))

        assertFalse(note.contains('\n'))
        assertFalse(note.contains('\r'))
        assertTrue(note.startsWith("RuntimeException: "))
        assertTrue("note 应被截到上限，实际 ${note.length}", note.length <= 180)
        assertTrue(note.substringAfter(": ").startsWith("首行 第二行"))
    }

    @Test
    fun `空 message 只给异常名`() {
        assertEquals("RuntimeException", NasWorkFailurePolicy.note(RuntimeException()))
        assertEquals("IllegalStateException", NasWorkFailurePolicy.note(IllegalStateException("  ")))
    }
}
