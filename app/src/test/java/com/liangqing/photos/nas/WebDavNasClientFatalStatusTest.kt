package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r267：401 原来不在任何写操作的 fatalCodes 里，凭据错会白等三轮退避（200/800/2000ms）
 * 才报一句「HTTP 401」。这里钉住两件事：401 一律终态且给可读提示；原有 fatal 码语义不变。
 */
class WebDavNasClientFatalStatusTest {

    private val moveFatal = setOf(403, 404, 409, 412)
    private val deleteFatal = setOf(403, 409)
    private val mkcolFatal = setOf(409, 403)

    @Test
    fun `401 对三种写操作都是终态且给可读提示`() {
        listOf(moveFatal, deleteFatal, mkcolFatal).forEach { fatal ->
            val message = WebDavNasClient.fatalStatusMessage(401, fatal)
            assertTrue(message != null)
            assertTrue(message!!.contains("401"))
            assertTrue(message.contains("未掩码账号名"))
        }
    }

    @Test
    fun `原有 fatal 码语义不变`() {
        assertEquals("HTTP 412", WebDavNasClient.fatalStatusMessage(412, moveFatal))
        assertEquals("HTTP 403", WebDavNasClient.fatalStatusMessage(403, deleteFatal))
        assertEquals("HTTP 409", WebDavNasClient.fatalStatusMessage(409, mkcolFatal))
    }

    @Test
    fun `可重试状态码返回 null 继续退避`() {
        assertNull(WebDavNasClient.fatalStatusMessage(500, moveFatal))
        assertNull(WebDavNasClient.fatalStatusMessage(429, deleteFatal))
        assertNull(WebDavNasClient.fatalStatusMessage(204, moveFatal))
    }
}
