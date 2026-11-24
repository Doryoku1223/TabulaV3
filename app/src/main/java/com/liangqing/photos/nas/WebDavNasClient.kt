package com.liangqing.photos.nas

import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Credentials
import okhttp3.CertificatePinner
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class WebDavConfig(
    val baseUrl: String,
    val username: String,
    val password: String,
    val certificatePins: List<String> = emptyList(),
    val connectTimeoutMillis: Long = 15_000,
    val readTimeoutMillis: Long = 120_000,
    val maxAttempts: Int = 3
)

class WebDavNasClient(private val config: WebDavConfig) : NasClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(config.connectTimeoutMillis, TimeUnit.MILLISECONDS)
        .readTimeout(config.readTimeoutMillis, TimeUnit.MILLISECONDS)
        // 改成 enqueue 之后并发受 Dispatcher 管：默认 maxRequestsPerHost=5 会把
        // NasScanner 实测最优的并发 8 悄悄压到 5（r171 量过 8→3.05s / 4→4.3s），所以显式抬开。
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 32
        })
        .addInterceptor(Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Authorization", Credentials.basic(config.username, config.password))
                    .header("Accept-Language", "zh-CN")
                    .build()
            )
        })
        .apply {
            // 只允许证书固定，不提供"信任所有"选项：局域网明文已经是一个可接受的取舍，
            // 关掉证书校验则会把手工误配的 URL 变成真正的中间人风险。
            if (config.certificatePins.isNotEmpty()) {
                certificatePinner(
                    CertificatePinner.Builder()
                        .apply { config.certificatePins.forEach { add(httpHost(), it) } }
                        .build()
                )
            }
        }
        .build()

    private fun httpHost() = config.baseUrl.substringAfter("//").substringBefore("/")

    private fun url(path: NasPath) = config.baseUrl.trimEnd('/') + NasEncoding.encode(path.value)

    /**
     * 所有请求的唯一出口。两件事必须在这一层做，调用方各自做就会漏（r267 的 `:654` 就是漏包 IO）：
     * ① 请求与响应体解析都在 OkHttp 的后台线程上，主线程调用也不会发网络；
     * ② **把协程取消接到 `Call.cancel()`** —— 取消协程并不会中断阻塞的 socket 读，
     * 不接这一手，`NasScanner` 的 40s 单目录上限就只是摆设，真实墙钟由 readTimeout(120s) 决定
     * （r274 用永不响应的本地服务实测：上限 400ms，实际 5112ms）。
     *
     * 必须用 `invokeOnCancellation` 而不是 `Job.invokeOnCompletion`：后者等的是"完成"，
     * 而卡在 socket 读里的协程永远不会完成，钩子根本不会触发（r274 第一版就这么失败的）。
     * `read` 在 `response.use` 里执行，所以流式解析也在取消的保护范围内。
     */
    private suspend fun <T> execute(request: Request, read: (Response) -> T): T =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { cont.resume(read(it)) }
                    } catch (e: Throwable) {
                        cont.resumeWithException(e)
                    }
                }
            })
        }

    override suspend fun listDirectory(path: NasPath): DirListing {
        val xml = PROPFIND_BODY.toRequestBody(XML)

        var lastError = "unknown"
        repeat(config.maxAttempts) { attempt ->
            val request = Request.Builder().url(url(path))
                .method("PROPFIND", xml)
                .header("Depth", "1")
                .build()
            try {
                // null = 这一轮可重试，继续退避；非 null 就是终态。
                val listing = execute(request) { response ->
                    when {
                        response.code == 207 -> {
                            // 流式解析：Camera/ 的单响应实测 13.9MB，整体读入会压垮手机内存。
                            val items = response.body?.byteStream()?.use { MultiStatusParser.parse(it) }
                            if (items == null) DirListing.Failed(attempt + 1, "空响应体") else DirListing.Found(items)
                        }

                        response.code == 404 -> DirListing.NotFound

                        response.code in RETRY_CODES -> {
                            lastError = "HTTP ${response.code}"
                            null
                        }

                        else -> DirListing.Failed(1, "HTTP ${response.code} ${response.message}")
                    }
                }
                if (listing != null) return listing
            } catch (e: IOException) {
                lastError = e.message ?: e.javaClass.simpleName
            } catch (e: TruncatedMultiStatusException) {
                lastError = e.message ?: "truncated"
            } catch (e: XmlPullParserException) {
                lastError = "xml: ${e.message}"
            }
            if (attempt < config.maxAttempts - 1) delay(backoff(attempt))
        }

        return DirListing.Failed(config.maxAttempts, lastError)
    }

    /**
     * r779（用户实测「撤销/还原后不立即呈现效果，过一会儿才出现在正确的位置」）：
     * 单文件元数据 = PROPFIND **Depth:0**，响应只有几百字节。
     *
     * 与 [listDirectory] 的分工：那个是「列整个目录」（Camera/ 单响应实测 13.9MB）；
     * 撤销/还原后要确认「这一张已经回到原位」，只能用这个，否则等于又扫一遍目录，
     * 用户感知就是「过一会儿才出现」。
     *
     * 返回 null = 不存在 / 读不到（调用方按「拿不到料」处理，不要当成已删除）。
     */
    override suspend fun stat(path: NasPath): NasItem? {
        val xml = PROPFIND_BODY.toRequestBody(XML)
        repeat(config.maxAttempts) { attempt ->
            val request = Request.Builder().url(url(path))
                .method("PROPFIND", xml)
                .header("Depth", "0")
                .build()
            try {
                // execute 的约定是「lambda 返回 null = 这一轮可重试」，而本方法 null 也可能是
                // 真的不存在 —— 用一个终态标记把两者分开，免得对 404 白等三轮退避。
                var terminal = false
                val item = execute(request) { response ->
                    when {
                        response.code == 207 -> {
                            terminal = true
                            response.body?.byteStream()?.use { MultiStatusParser.parse(it) }?.firstOrNull()
                        }
                        response.code == 404 -> {
                            terminal = true
                            null
                        }
                        response.code in RETRY_CODES -> null
                        else -> {
                            terminal = true
                            null
                        }
                    }
                }
                if (terminal) return item
            } catch (e: IOException) {
                // 同 listDirectory：网络抖动 → 退避重试
            } catch (e: Exception) {
                return null
            }
            if (attempt < config.maxAttempts - 1) delay(backoff(attempt))
        }
        return null
    }

    override suspend fun move(source: NasPath, destination: NasPath): NasOutcome =        simpleRequest(
            method = "MOVE",
            path = source,
            headers = arrayOf("Destination", url(destination), "Overwrite", "F"),
            successCodes = setOf(200, 201, 204),
            // 409/412 说明目标父目录不存在，403 是权限问题，重试都无意义。
            fatalCodes = setOf(403, 404, 409, 412)
        )

    override suspend fun delete(path: NasPath): NasOutcome =
        simpleRequest(
            method = "DELETE",
            path = path,
            headers = emptyArray(),
            successCodes = setOf(200, 204, 404),
            // 404 视为已达成目标；403 是权限，409 是有子项，重试都无意义。
            fatalCodes = setOf(403, 409)
        )

    override suspend fun createCollection(path: NasPath): NasOutcome =
        simpleRequest(
            method = "MKCOL",
            path = path,
            headers = emptyArray(),
            successCodes = setOf(200, 201, 204, 405),
            fatalCodes = setOf(409, 403)
        )

    override suspend fun ensureCollection(path: NasPath): NasOutcome {
        for (ancestor in creatableAncestors(path)) {
            val outcome = createCollection(ancestor)
            if (outcome is NasOutcome.Failed) return outcome
        }
        return NasOutcome.Success
    }

    override suspend fun capabilities(probePath: NasPath): NasCapabilities {
        val request = Request.Builder().url(url(probePath)).method("OPTIONS", null).build()
        return try {
            execute(request) { response ->
                val allow = response.header("Allow").orEmpty().uppercase()
                NasCapabilities(
                    supportsMove = "MOVE" in allow,
                    supportsDelete = "DELETE" in allow,
                    serverAgent = response.header("Server")
                )
            }
        } catch (e: IOException) {
            NasCapabilities(false, false, "unreachable: ${e.message}")
        }
    }

    override fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private suspend fun simpleRequest(
        method: String,
        path: NasPath,
        headers: Array<String>,
        successCodes: Set<Int>,
        fatalCodes: Set<Int>
    ): NasOutcome {
        var lastError = "unknown"
        repeat(config.maxAttempts) { attempt ->
            val builder = Request.Builder().url(url(path)).method(method, null)
            headers.toList().chunked(2).forEach { (k, v) -> builder.header(k, v) }
            try {
                val outcome = execute(builder.build()) { response ->
                    val fatalMessage = fatalStatusMessage(response.code, fatalCodes)
                    when {
                        response.code in successCodes -> NasOutcome.Success
                        fatalMessage != null -> NasOutcome.Failed(1, fatalMessage)
                        else -> {
                            lastError = "HTTP ${response.code} ${response.message}"
                            null
                        }
                    }
                }
                if (outcome != null) return outcome
            } catch (e: IOException) {
                lastError = e.message ?: e.javaClass.simpleName
            }
            if (attempt < config.maxAttempts - 1) delay(backoff(attempt))
        }
        return NasOutcome.Failed(config.maxAttempts, lastError)
    }

    private fun backoff(attempt: Int): Long = BACKOFF_MILLIS[minOf(attempt, BACKOFF_MILLIS.lastIndex)]

    companion object {
        /**
         * r267：401 一律不重试。三种写操作的 fatalCodes 各不相同（MOVE 有 412、DELETE 把 404 当成功），
         * 但「账号或密码不对」对它们同样都是终态，白等三轮退避还给不出可读提示。
         * 抽成纯函数供单测钉住：既要覆盖 401，也不能改变原有 fatal 码的语义。
         */
        internal fun fatalStatusMessage(code: Int, fatalCodes: Set<Int>): String? = when {
            code == 401 -> "HTTP 401 账号或密码不对（WebDAV 要用未掩码账号名）"
            code in fatalCodes -> "HTTP $code"
            else -> null
        }

        /**
         * 需要逐级 MKCOL 的祖先链，**不含**第一段（SMB 共享名：导出挂载点，
         * 对它 MKCOL 会回 400，且本就不该由 App 创建）。
         */
        internal fun creatableAncestors(path: NasPath): List<NasPath> {
            val segments = path.value.split('/').filter { it.isNotEmpty() }
            if (segments.size < 2) return emptyList()

            val ancestors = mutableListOf<NasPath>()
            var current = NasPath.of(NasPath.ROOT + segments.first())
            for (segment in segments.drop(1)) {
                current = current.child(segment)
                ancestors += current
            }
            return ancestors
        }

        private const val PROPFIND_BODY =
            """<?xml version="1.0"?><d:propfind xmlns:d="DAV:"><d:prop>""" +
                """<d:resourcetype/><d:getcontentlength/><d:getlastmodified/>""" +
                """</d:prop></d:propfind>"""

        private val XML = "application/xml; charset=utf-8".toMediaType()
        private val RETRY_CODES = setOf(429, 500, 502, 503, 504)
        private val BACKOFF_MILLIS = longArrayOf(200L, 800L, 2000L)
    }
}
