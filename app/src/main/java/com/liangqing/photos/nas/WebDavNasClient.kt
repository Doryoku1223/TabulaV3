package com.liangqing.photos.nas

import kotlinx.coroutines.delay
import okhttp3.Credentials
import okhttp3.CertificatePinner
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.util.concurrent.TimeUnit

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

    override suspend fun listDirectory(path: NasPath): DirListing {
        val xml = PROPFIND_BODY.toRequestBody(XML)

        var lastError = "unknown"
        repeat(config.maxAttempts) { attempt ->
            val request = Request.Builder().url(url(path))
                .method("PROPFIND", xml)
                .header("Depth", "1")
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    when {
                        response.code == 207 -> {
                            // 流式解析：Camera/ 的单响应实测 13.9MB，整体读入会压垮手机内存。
                            val items = response.body?.byteStream()?.use { MultiStatusParser.parse(it) }
                                ?: return DirListing.Failed(attempt + 1, "空响应体")
                            return DirListing.Found(items)
                        }

                        response.code == 404 -> return DirListing.NotFound

                        response.code in RETRY_CODES -> lastError = "HTTP ${response.code}"

                        else -> return DirListing.Failed(1, "HTTP ${response.code} ${response.message}")
                    }
                }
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

    override suspend fun move(source: NasPath, destination: NasPath): NasOutcome =
        simpleRequest(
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
            client.newCall(request).execute().use { response ->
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
                client.newCall(builder.build()).execute().use { response ->
                    val fatalMessage = fatalStatusMessage(response.code, fatalCodes)
                    when {
                        response.code in successCodes -> return NasOutcome.Success
                        fatalMessage != null -> return NasOutcome.Failed(1, fatalMessage)
                        else -> lastError = "HTTP ${response.code} ${response.message}"
                    }
                }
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
