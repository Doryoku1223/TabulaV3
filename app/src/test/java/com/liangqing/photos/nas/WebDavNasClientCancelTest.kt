package com.liangqing.photos.nas

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch

/**
 * r274（P1-1）：`NasScanner` 的 `withTimeout(40s)` 包着 OkHttp 的同步 `execute()`，
 * 协程取消不会中断阻塞 socket读 ⇒ 单目录的真实墙钟由 `readTimeout` 决定，不是 40s。
 *
 * 这里用一个**永不响应**的本地 HTTP 服务把这件事钉死：取消后必须立刻返回，
 * 而不是等到底层 readTimeout。同一份夹具也守住 207 / 404 / 写操作原有语义。
 *
 * 两处夹具细节是踩出来的：① 阻塞调用必须放在 `Dispatchers.IO`（`runBlocking` 的单线程事件循环
 * 被 socket 读占住时，超时定时器根本轮不到执行，测出来的"超时"是假的）；
 * ② `MultiStatusParser` 用 `XmlPullParserFactory`，纯 JVM 下 not mocked，必须走 Robolectric。
 */
@RunWith(RobolectricTestRunner::class)
class WebDavNasClientCancelTest {

    private lateinit var server: ServerSocket
    private val accepted = CopyOnWriteArrayList<Socket>()

    private fun startServer(handler: (Socket) -> Unit) {
        server = ServerSocket(0, 16, InetAddress.getLoopbackAddress())
        val acceptor = Thread {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (e: IOException) {
                    return@Thread
                }
                accepted += socket
                val worker = Thread { try { handler(socket) } catch (e: Exception) { Unit } }
                worker.isDaemon = true
                worker.start()
            }
        }
        acceptor.isDaemon = true
        acceptor.start()
    }

    private fun baseUrl() = "http://127.0.0.1:${server.localPort}"

    @After
    fun tearDown() {
        accepted.forEach { runCatching { it.close() } }
        runCatching { server.close() }
    }

    private fun reply(socket: Socket, status: String, body: String = "") {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status\r\nContent-Type: application/xml; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(head.toByteArray(Charsets.US_ASCII))
            write(bytes)
            flush()
        }
    }

    private val oneFile = """
        <?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:">
        <D:response><D:href>/share/Camera/</D:href><D:propstat><D:prop>
        <D:resourcetype><D:collection/></D:resourcetype>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
        <D:response><D:href>/share/Camera/IMG_1.jpg</D:href><D:propstat><D:prop>
        <D:getcontentlength>443362</D:getcontentlength><D:resourcetype/>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
        </D:multistatus>
    """.trimIndent()

    @Test
    fun `取消要真的掐断卡死的 PROPFIND`() {
        val release = CountDownLatch(1)
        startServer { release.await() }
        val client = WebDavNasClient(
            WebDavConfig(baseUrl(), "u", "p", readTimeoutMillis = 5_000, maxAttempts = 1)
        )

        val startedAt = System.nanoTime()
        val outcome = runBlocking {
            try {
                withTimeout(400) {
                    withContext(Dispatchers.IO) { client.listDirectory(NasPath.of("/share/Camera")) }
                }
                "returned"
            } catch (e: TimeoutCancellationException) {
                "timeout"
            }
        }
        val elapsed = (System.nanoTime() - startedAt) / 1_000_000
        release.countDown()
        client.close()

        assertEquals("超时必须以 TimeoutCancellationException 收场", "timeout", outcome)
        assertTrue("取消后仍等了 ${elapsed}ms，说明阻塞 IO 没被掐断", elapsed < 2_000)
    }

    @Test
    fun `扫描器的单目录超时是墙钟上限而不是摆设`() {
        val release = CountDownLatch(1)
        startServer { release.await() }
        val client = WebDavNasClient(
            WebDavConfig(baseUrl(), "u", "p", readTimeoutMillis = 5_000, maxAttempts = 1)
        )
        val scanner = NasScanner(client = client, directoryTimeoutMillis = 400)

        val startedAt = System.nanoTime()
        val result = runBlocking {
            withContext(Dispatchers.IO) { scanner.scan(listOf(NasPath.of("/share/Camera"))) }
        }
        val elapsed = (System.nanoTime() - startedAt) / 1_000_000
        release.countDown()
        client.close()

        assertTrue("单目录上限 400ms，实际整轮 ${elapsed}ms", elapsed < 2_000)
        assertTrue("超时必须记成问题让熔断生效：${result.incompleteBecause}", result.incompleteBecause.size == 1)
        assertTrue(result.incompleteBecause.first().contains("400ms"))
    }

    @Test
    fun `正常 207 仍然逐条解析`() {
        startServer { reply(it, "207 Multi-Status", oneFile) }
        val client = WebDavNasClient(WebDavConfig(baseUrl(), "u", "p"))

        val listing = runBlocking { client.listDirectory(NasPath.of("/share/Camera")) }
        client.close()

        val entries = (listing as DirListing.Found).entries
        assertEquals(2, entries.size)
        assertTrue(entries.first().isCollection)
        assertEquals(443_362L, entries.last().sizeBytes)
        assertEquals("IMG_1.jpg", entries.last().displayName)
    }

    @Test
    fun `404 仍然读成 NotFound 而不是失败`() {
        startServer { reply(it, "404 Not Found") }
        val client = WebDavNasClient(WebDavConfig(baseUrl(), "u", "p"))

        val listing = runBlocking { client.listDirectory(NasPath.of("/share/None")) }
        client.close()

        assertEquals(DirListing.NotFound, listing)
    }

    @Test
    fun `写操作的成功与 401 终态都不变`() {
        startServer { reply(it, "204 No Content") }
        val ok = WebDavNasClient(WebDavConfig(baseUrl(), "u", "p"))
        assertEquals(NasOutcome.Success, runBlocking { ok.move(NasPath.of("/share/a.jpg"), NasPath.of("/share/b.jpg")) })
        ok.close()
        runCatching { server.close() }

        startServer { reply(it, "401 Unauthorized") }
        val denied = WebDavNasClient(WebDavConfig(baseUrl(), "u", "p"))
        val outcome = runBlocking { denied.delete(NasPath.of("/share/a.jpg")) }
        denied.close()

        assertTrue(outcome is NasOutcome.Failed)
        assertEquals("401 只走一次，不退避重试", 1, (outcome as NasOutcome.Failed).attempts)
        assertTrue(outcome.lastError.contains("未掩码账号名"))
    }
}