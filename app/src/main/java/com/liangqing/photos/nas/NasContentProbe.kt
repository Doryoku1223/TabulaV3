package com.liangqing.photos.nas

import android.graphics.BitmapFactory
import com.tabula.v3.data.repository.NasContentCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * r644：从 NAS 上取一份文件的**首尾样本**，给重复组的「内容校验」与「分辨率」用。
 *
 * 只读：两个 Range GET，一个字节都不往 NAS 写。与 `NasTailProbe` 同一条安全口径 ——
 * 服务器忽略 Range 回 200 整份时，只有「整份不超过采样窗口」才接受，否则放弃（不把大文件
 * 读进内存）。拉不到就返回 null，上层据此记「未知」，绝不拿「不知道」冒充「一样」。
 */
object NasContentProbe {

    /** 一份文件的样本结论：抽样摘要 + 解码出的像素尺寸（非图片/拿不到时为 0）。 */
    data class Sample(val digest: String, val width: Int, val height: Int)

    suspend fun sample(url: String, authHeader: String, sizeBytes: Long): Sample? =
        withContext(Dispatchers.IO) {
            val ranges = NasContentCheck.ranges(sizeBytes)
            val head = fetch(url, authHeader, ranges.head) ?: return@withContext null
            val tail = ranges.tail?.let { fetch(url, authHeader, it) ?: return@withContext null }
            val (width, height) = boundsOf(head)
            Sample(
                digest = NasContentCheck.digest(head, tail),
                width = width,
                height = height
            )
        }

    /**
     * 解码边界只读文件头：JPEG 的 SOF / PNG 的 IHDR / HEIC 的 meta 都落在头 256 KB 内。
     * 拿不到（视频、截断、格式不认识）返回 0×0，界面照实写「分辨率未知」。
     */
    private fun boundsOf(bytes: ByteArray): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
        return if (options.outWidth > 0 && options.outHeight > 0) {
            options.outWidth to options.outHeight
        } else {
            0 to 0
        }
    }

    private fun fetch(url: String, authHeader: String, range: LongRange): ByteArray? = try {
        val wanted = (range.last - range.first + 1L).coerceAtLeast(1L)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", authHeader)
            setRequestProperty("Range", "bytes=${range.first}-${range.last}")
            connectTimeout = 8_000
            readTimeout = 20_000
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                null
            } else if (code == 200 && (connection.contentLength < 0 || connection.contentLength > wanted)) {
                // 服务器忽略 Range 回整份：大文件直接放弃，不读进内存。
                null
            } else {
                connection.inputStream.use { input ->
                    val buffer = ByteArray(wanted.toInt())
                    var read = 0
                    while (read < buffer.size) {
                        val n = input.read(buffer, read, buffer.size - read)
                        if (n <= 0) break
                        read += n
                    }
                    buffer.copyOf(read)
                }
            }
        } finally {
            connection.disconnect()
        }
    } catch (t: Throwable) {
        null
    }
}
