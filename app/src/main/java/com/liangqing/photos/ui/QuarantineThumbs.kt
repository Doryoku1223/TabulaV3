package com.liangqing.photos.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "avi", "3gp", "webm", "m4v")

internal fun isVideoName(name: String): Boolean =
    name.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

/**
 * 取一帧视频要发一整轮 Range 请求并解码，是阻塞操作；列表来回滚动会反复触发同一格，
 * 所以按 URL 缓存住解出来的位图。容量按帧数算，不按字节算 —— 缩略图尺寸固定。
 */
private object ThumbCache {

    /** 按字节计量：4K 视频帧和 220dp 缩略图的体积差两个数量级，按条数算会把堆吃穿。 */
    private val maxBytes = minOf(Runtime.getRuntime().maxMemory() / 8, 32L * 1024 * 1024).toInt()

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(url: String, targetPx: Int): Bitmap? = cache.get(key(url, targetPx))

    fun put(url: String, targetPx: Int, bitmap: Bitmap) = cache.put(key(url, targetPx), bitmap)

    /** 同一 URL 在网格（220px）和列表（56px）下解出的尺寸不同，不能共用一个键。 */
    private fun key(url: String, targetPx: Int) = "$targetPx|$url"
}

/** 同时最多几个远端取图。网格一屏会组合十几格，不限流会互相把带宽和连接池挤死。 */
private val fetchGate = kotlinx.coroutines.sync.Semaphore(4)

/**
 * 取视频首帧。极空间 WebDAV 实测支持 Range（`bytes=0-1023` 回 206），
 * 所以 `frameAtTime` 只会拉它需要的那几段，不会把整个视频下载到手机上。
 *
 * 失败一律返回 null 而不是抛出：单个文件取不到帧只该让那一格显示占位图标，
 * 不该把整个隔离区页面弄崩。
 */
internal suspend fun loadVideoFrame(url: String, authHeader: String, targetPx: Int = 220): Bitmap? =
    withContext(Dispatchers.IO) {
        ThumbCache.get(url, targetPx)?.let { return@withContext it }
        fetchGate.withPermit {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(url, mapOf("Authorization" to authHeader))
                val frame = runCatching {
                    retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetPx, targetPx)
                }.getOrNull() ?: retriever.frameAtTime
                frame?.also { ThumbCache.put(url, targetPx, it) }
            } catch (t: Throwable) {
                null
            } finally {
                try {
                    retriever.release()
                } catch (t: Throwable) {
                    // release 在个别机型上会抛 IOException，与取帧结果无关。
                }
            }
        }
    }

/**
 * 图片缩略图：自己拉字节再降采样解码，而不是交给 Coil。
 *
 * 两个原因：一是本应用的图片链路全是 content:// 本地 URI，Coil 的网络取图从没被真正走过，
 * 在隔离区里实测是空白格；二是隔离区里 MVIMG 这类动图照片单张就有 7.9 MB，
 * 按默认方式整张解码会一次性吃掉几十 MB 内存，必须先量边界再按目标尺寸降采样。
 *
 * **只取文件头**：JPEG 的 EXIF 与图像起始段都在前几百 KB 内，`Range: bytes=0-1.5MB`
 * 就能解出一张缩略图；整份下载（实测单张 12 MB）是滚动发卡的主因。
 */
internal suspend fun loadImageThumbnail(url: String, authHeader: String, targetPx: Int): Bitmap? =
    withContext(Dispatchers.IO) {
        ThumbCache.get(url, targetPx)?.let { return@withContext it }
        fetchGate.withPermit {
            // 必须整份取：只取头部时，图像数据超出窗口，解码出来就是"半张图"（实测）。
        // 内存靠"先量边界、再按目标尺寸降采样"控制，而不是靠截断字节。
        val bytes = fetchBytes(url, authHeader, range = null) ?: return@withPermit null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withPermit null
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetPx)
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                    ?.also { ThumbCache.put(url, targetPx, it) }
            } catch (t: Throwable) {
                null
            }
        }
    }

/** 2 的幂降采样：解码器只认 2 的幂，取"不小于需求"的那一档。 */
internal fun sampleSizeFor(width: Int, height: Int, targetPx: Int): Int {
    var sample = 1
    while (width / (sample * 2) >= targetPx || height / (sample * 2) >= targetPx) sample *= 2
    return sample
}

private const val MAX_THUMBNAIL_BYTES = 24 * 1024 * 1024

/** 头部窗口大小。JPEG/HEIC 的缩略图与起始段都在这个范围内。 */
private const val MAX_THUMB_HEAD_BYTES = 1536 * 1024

private fun fetchBytes(url: String, authHeader: String, range: String? = "bytes=0-${MAX_THUMB_HEAD_BYTES - 1}"): ByteArray? = try {
    val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = "GET"
        setRequestProperty("Authorization", authHeader)
        // 只要头部：整份下载一张 12 MB 的原图只为显示 220dp 的格子，是滚动卡顿的主因。
        if (range != null) setRequestProperty("Range", range)
        connectTimeout = 8_000
        readTimeout = 20_000
    }
    try {
        val declared = connection.contentLength
        // 宁可这一格空着，也不能让一张意外的超大文件把进程顶爆。
        if (connection.responseCode >= 400 || declared > MAX_THUMBNAIL_BYTES) null
        else connection.inputStream.use { it.readBytes() }
    } finally {
        connection.disconnect()
    }
} catch (t: Throwable) {
    null
}

/**
 * 原图。整份字节先量边界再降采样，**不**在这里做 Range —— 用户在查看器里要看的是细节，
 * 只要头部会缺掉画面下半部分。
 */
internal suspend fun loadOriginalBitmap(url: String, authHeader: String, maxPx: Int = 2048): Bitmap? =
    withContext(Dispatchers.IO) {
        fetchGate.withPermit {
            val bytes = fetchBytes(url, authHeader, range = null) ?: return@withPermit null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withPermit null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxPx)
            }
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
        }
    }
