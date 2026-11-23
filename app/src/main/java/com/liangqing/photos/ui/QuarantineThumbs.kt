package com.liangqing.photos.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "avi", "3gp", "webm", "m4v")

internal fun isVideoName(name: String): Boolean =
    name.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

/**
 * 缩略图缓存。**按字节计量**：4K 视频帧和 220dp 缩略图的体积差两个数量级，按条数算会把堆吃穿。
 */
private object ThumbCache {

    private val maxBytes = minOf(Runtime.getRuntime().maxMemory() / 8, 32L * 1024 * 1024).toInt()

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(url: String, targetPx: Int, prefixOnly: Boolean): Bitmap? =
        cache.get(key(url, targetPx, prefixOnly))

    fun put(url: String, targetPx: Int, prefixOnly: Boolean, bitmap: Bitmap) =
        cache.put(key(url, targetPx, prefixOnly), bitmap)

    /** 头部预览图与全量图是不同的产物，键必须分开，否则"先模糊后清晰"会互相覆盖。 */
    private fun key(url: String, targetPx: Int, prefixOnly: Boolean) =
        "$targetPx|${if (prefixOnly) "p" else "f"}|$url"
}

/** 网格里已经解出来的那张，按同样的尺寸键取回来 —— 查看器点开的第一帧不用再等网络。 */
internal fun cachedThumbnail(url: String, targetPx: Int): Bitmap? =
    ThumbCache.get(url, targetPx, prefixOnly = false) ?: ThumbCache.get(url, targetPx, prefixOnly = true)

/** 同时最多几个远端取图。网格一屏会组合十几格，不限流会互相把带宽和连接池挤死。
 *  r534（用户勾选「NAS 缩略图滚动优化」）：4 并发是大清单灰格堆积的主因之一——
 *  一屏 12 格排队等 4 个槽位，局域网带宽足够支撑更高并发；提到 8 并让一屏
 *  首轮全部在飞，后续滚动按需补位。连接池仍受 OkHttp/HttpURLConnection 默认
 *  per-host 上限约束，不会真的无限并发。 */
private val fetchGate = Semaphore(8)

/**
 * 图片缩略图：自己拉字节再降采样解码，而不是交给 Coil。
 *
 * 两个原因：一是本应用的图片链路全是 content:// 本地 URI，Coil 的网络取图从没被真正走过，
 * 在隔离区里实测是空白格；二是隔离区里 MVIMG 这类动图照片单张就有 7.9 MB，
 * 按默认方式整张解码会一次性吃掉几十 MB 内存。
 *
 * **两级加载**：
 * - `prefixOnly = true` 只取头部 1.5 MB，先出"上半张"当占位 —— 极快，但**不是完整图**；
 * - `prefixOnly = false` 取整份再降采样，用于滚动停下后替换。
 *
 * 之前只取头部就直接当缩略图用，结果大图显示成"半张"（实测）。两级加载同时解决速度与正确性。
 */
internal suspend fun loadImageThumbnail(
    url: String,
    authHeader: String,
    targetPx: Int,
    prefixOnly: Boolean = false,
    config: Bitmap.Config = Bitmap.Config.RGB_565,
    /**
     * r646：小格子（60dp 一行的缩略图）用它 —— 只拉文件头找 **EXIF 内嵌缩略图**，命中就
     * 不再下载整份。重复页一组 60 份 × 2.7 MB 以前要 162 MB，现在约 60 × 64 KB。
     * 拿不到（非 JPEG / 没有内嵌缩略图 / 服务器忽略 Range）自动回退到原来的整份下载。
     */
    preferEmbedded: Boolean = false
): Bitmap? = withContext(Dispatchers.IO) {
    ThumbCache.get(url, targetPx, prefixOnly)?.let { return@withContext it }
    // r614（用户报障②）：内存逐出后先问磁盘二级缓存（只有完整图值得落盘；
    // 头部预览图不是稳定产物，不缓存）。命中直接回填内存缓存，回滚零网络。
    if (!prefixOnly) {
        com.liangqing.photos.cache.NasThumbDiskCache.get(url, targetPx)?.let { disk ->
            ThumbCache.put(url, targetPx, prefixOnly, disk)
            return@withContext disk
        }
    }
    fetchGate.withPermit {
        // r646：走内嵌缩略图捷径（同样是取图，一并占 fetchGate 的槽位，别让它绕过并发限制）。
        if (preferEmbedded && !prefixOnly && looksLikeJpeg(url)) {
            val head = fetchHeadBytes(url, authHeader, EMBEDDED_THUMB_HEAD_BYTES)
            val embedded = head?.let { com.liangqing.photos.nas.JpegExifThumbnail.extract(it) }
            val decoded = embedded?.let { decodeDownsampled(it, targetPx, config) }
            if (decoded != null) {
                ThumbCache.put(url, targetPx, prefixOnly = false, decoded)
                com.liangqing.photos.cache.NasThumbDiskCache.put(url, targetPx, decoded)
                return@withPermit decoded
            }
            // 没有内嵌缩略图 ⇒ 落到下面的整份下载，行为与以前一致。
        }
        val range = if (prefixOnly) "bytes=0-${MAX_THUMB_HEAD_BYTES - 1}" else null
        val bytes = fetchBytes(url, authHeader, range) ?: return@withPermit null
        decodeDownsampled(bytes, targetPx, config)?.also { decoded ->
            // r729（用户报障「竖图在 NAS 牌堆里变成横图」）：BitmapFactory 不应用 EXIF
            // orientation——竖拍照片存储是横像素（旋转 90° 记在 EXIF 里），解出来就是横
            // Bitmap，卡也跟着横。整份路径按 EXIF 校正后再缓存/返回（内嵌缩略图本身
            // 已是转好的，不走这里）。缓存存校正后的图，全链统一。
            val corrected = applyExifOrientation(bytes, decoded)
            ThumbCache.put(url, targetPx, prefixOnly, corrected)
            // r614：降采样产物落盘（JPEG 72），回滚/下次启动不再走网络。
            if (!prefixOnly) {
                com.liangqing.photos.cache.NasThumbDiskCache.put(url, targetPx, corrected)
            }
            return@withPermit corrected
        }
    }
}

/** r729：按 JPEG EXIF orientation 旋转位图（BitmapFactory 不会自己做）。 */
internal fun applyExifOrientation(jpegBytes: ByteArray, bitmap: android.graphics.Bitmap): android.graphics.Bitmap {
    val orientation = runCatching {
        androidx.exifinterface.media.ExifInterface(java.io.ByteArrayInputStream(jpegBytes))
            .getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, 0)
    }.getOrDefault(0)
    val degrees = when (orientation) {
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return bitmap
    }
    val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
    return runCatching {
        android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
}

/** 量边界再降采样解码：整份与内嵌缩略图两条路共用。 */
private fun decodeDownsampled(bytes: ByteArray, targetPx: Int, config: Bitmap.Config): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        null
    } else {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetPx)
            inPreferredConfig = config
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
} catch (t: Throwable) {
    null
}

/** EXIF APP1 段永远在最前面，512 KB 足够覆盖绝大多数相机/手机 JPEG。 */
private const val EMBEDDED_THUMB_HEAD_BYTES = 512 * 1024

private fun looksLikeJpeg(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".jpg") || path.endsWith(".jpeg")
}

/**
 * 只取文件头 [limit] 字节。与 [fetchBytes] 的区别：服务器**忽略 Range**回整份时，
 * 这里宁可放弃也不把整份读进内存（缩略图不值得为此下载 2.7 MB）。
 */
/**
 * r651：牌堆卡片要读 NAS 图的 EXIF 坐标（与手机牌堆同一行「日期 · 地点」），
 * 只要文件头。与缩略图共用同一道并发闸门，别在牌堆里另开一条无限并发的取图链路。
 */
internal suspend fun fetchRemoteHeadBytes(url: String, authHeader: String, limit: Int): ByteArray? =
    withContext(Dispatchers.IO) { fetchGate.withPermit { fetchHeadBytes(url, authHeader, limit) } }

private fun fetchHeadBytes(url: String, authHeader: String, limit: Int): ByteArray? = try {
    val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = "GET"
        setRequestProperty("Authorization", authHeader)
        setRequestProperty("Range", "bytes=0-${limit - 1}")
        connectTimeout = 8_000
        readTimeout = 20_000
    }
    try {
        val code = connection.responseCode
        val declared = connection.contentLength
        if (code !in 200..299 || (code == 200 && declared > limit)) {
            null
        } else {
            connection.inputStream.use { input ->
                val buffer = ByteArray(if (declared in 1..limit) declared else limit)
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

/** 视频首帧。极空间支持 Range，`frameAtTime` 只拉需要的那几段，不会整段下载。 */
internal suspend fun loadVideoFrame(url: String, authHeader: String, targetPx: Int = 220): Bitmap? =
    withContext(Dispatchers.IO) {
        ThumbCache.get(url, targetPx, prefixOnly = false)?.let { return@withContext it }
        // r614（用户报障②）：视频帧同样走磁盘二级缓存。
        com.liangqing.photos.cache.NasThumbDiskCache.get(url, targetPx)?.let { disk ->
            ThumbCache.put(url, targetPx, prefixOnly = false, disk)
            return@withContext disk
        }
        fetchGate.withPermit {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(url, mapOf("Authorization" to authHeader))
                val frame = runCatching {
                    retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetPx, targetPx)
                }.getOrNull() ?: retriever.frameAtTime
                frame?.also {
                    ThumbCache.put(url, targetPx, prefixOnly = false, it)
                    // r614：视频帧同样落盘，回滚/下次启动不再重取帧。
                    com.liangqing.photos.cache.NasThumbDiskCache.put(url, targetPx, it)
                }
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
 * 原图。整份字节先量边界再降采样，**不**在这里做 Range —— 用户在查看器里要看的是细节，
 * 只要头部会缺掉画面下半部分。降采样用 [sampleSizeForCap] 硬封顶：最长边 <= maxPx，
 * 高分辨率原图也不会近全尺寸解码（3072 ARGB_8888 峰值 ≈ 28MB，内存有界）。
 */
internal suspend fun loadOriginalBitmap(url: String, authHeader: String, maxPx: Int = 2048): Bitmap? =
    withContext(Dispatchers.IO) {
        fetchGate.withPermit {
            val bytes = fetchBytes(url, authHeader, range = null) ?: return@withPermit null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withPermit null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeForCap(bounds.outWidth, bounds.outHeight, maxPx)
            }
            val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
                ?: return@withPermit null
            // r748（用户报障「NAS 牌堆竖图变横图」）：原图级此前**没做** EXIF 校正，
            // 会把 r729 已修正的缩略图又替换成横图。缩略图与原图统一走同一函数。
            applyExifOrientation(bytes, decoded)
        }
    }

/** 2 的幂降采样：解码器只认 2 的幂，取"不小于需求"的那一档。 */
internal fun sampleSizeFor(width: Int, height: Int, targetPx: Int): Int {
    var sample = 1
    while (width / (sample * 2) >= targetPx || height / (sample * 2) >= targetPx) sample *= 2
    return sample
}

/**
 * 硬封顶降采样：取**最小** 2 的幂使最长边 / sample <= maxPx，结果落在 (maxPx/2, maxPx]。
 * 与 [sampleSizeFor] 的软封顶 [target, 2target) 相反 —— 查看器原图级用它把内存钉死在
 * maxPx 量级（3072 ARGB_8888 ≈ 28MB），高分辨率原图不会近全尺寸解码把进程顶爆。
 */
internal fun sampleSizeForCap(width: Int, height: Int, maxPx: Int): Int {
    if (maxPx <= 0 || width <= 0 || height <= 0) return 1
    val longest = maxOf(width, height)
    var sample = 1
    while (longest / sample > maxPx) sample *= 2
    return sample
}

private const val MAX_THUMBNAIL_BYTES = 24 * 1024 * 1024

/** 头部窗口大小。JPEG/HEIC 的缩略图与起始段都在这个范围内。 */
private const val MAX_THUMB_HEAD_BYTES = 1536 * 1024

private fun fetchBytes(url: String, authHeader: String, range: String? = null): ByteArray? = try {
    val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = "GET"
        setRequestProperty("Authorization", authHeader)
        if (range != null) setRequestProperty("Range", range)
        connectTimeout = 8_000
        readTimeout = 20_000
    }
    try {
        val declared = connection.contentLength
        val code = connection.responseCode
        // 宁可这一格空着，也不能让一张意外的超大文件把进程顶爆。
        if (code >= 400 || declared > MAX_THUMBNAIL_BYTES) null
        else connection.inputStream.use { it.readBytes() }
    } finally {
        connection.disconnect()
    }
} catch (t: Throwable) {
    null
}
