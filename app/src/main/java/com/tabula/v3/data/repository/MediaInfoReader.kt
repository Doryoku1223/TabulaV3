package com.tabula.v3.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.tabula.v3.ui.components.ExifSnapshot
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.VideoSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 查看器「详细信息」的数据来源。
 *
 * 本机媒体：**必须**拿 `setRequireOriginal` 的字节，否则系统返回的是抹掉 GPS 的副本
 * （见 [CardPlaceResolver] 的注释）；坐标之外还要 EXIF 的机型、镜头、曝光。
 *
 * NAS 文件：只有 URL，没有 MediaStore。先取文件头（Range）解析 EXIF，再补已知的字节数与
 * 修改时间；拿不到就不显示，不写"未知"。
 *
 * 全部返回 null 而不是抛异常 —— 信息面板是附加功能，读失败不该影响看图。
 */
object MediaInfoReader {

    private const val HEAD_BYTES = 512 * 1024
    private const val MAX_VIDEO_BYTES_FOR_METADATA = 12L * 1024 * 1024

    suspend fun readImage(context: Context, uri: Uri, file: FileFacts): Pair<ExifSnapshot, FileFacts> =
        withContext(Dispatchers.IO) {
            val head = readHead(context, uri)
            val exif = head?.let(::parseExif) ?: ExifSnapshot()
            val facts = file.copy(
                sizeBytes = file.sizeBytes ?: querySize(context, uri),
                mime = file.mime ?: queryMime(context, uri),
                modifiedMillis = file.modifiedMillis ?: queryModified(context, uri),
                path = file.path ?: queryPath(context, uri)
            )
            exif.copy(
                // EXIF 没写拍摄时间时退回 MediaStore 的 DATE_TAKEN（系统已解析过）。
                dateTimeOriginal = exif.dateTimeOriginal ?: file.takenMillis,
                width = exif.width ?: boundsOf(head)?.first,
                height = exif.height ?: boundsOf(head)?.second
            ) to facts
        }

    suspend fun readVideo(context: Context, uri: Uri, file: FileFacts): Pair<VideoSnapshot, FileFacts> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            val snapshot = try {
                retriever.setDataSource(context, originalUri(uri))
                fun meta(key: Int): String? = retriever.extractMetadata(key)
                val duration = meta(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val bitrate = meta(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                val width = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val height = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                val rotation = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
                val fps = if (Build.VERSION.SDK_INT >= 30) {
                    meta(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                } else null
                val location = meta(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                val coords = location?.let(CardPlaceResolver::parseLocationMetadata)
                VideoSnapshot(
                    width = if (rotation == 90 || rotation == 270) height else width,
                    height = if (rotation == 90 || rotation == 270) width else height,
                    durationMillis = duration,
                    bitrateBps = bitrate,
                    frameRate = fps,
                    mime = meta(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                    rotation = rotation,
                    latitude = coords?.first,
                    longitude = coords?.second,
                    dateTakenMillis = meta(MediaMetadataRetriever.METADATA_KEY_DATE)?.let(::parseMediaDate)
                )
            } catch (t: Throwable) {
                VideoSnapshot()
            } finally {
                runCatching { retriever.release() }
            }
            val facts = file.copy(
                sizeBytes = file.sizeBytes ?: querySize(context, uri),
                mime = file.mime ?: queryMime(context, uri),
                modifiedMillis = file.modifiedMillis ?: queryModified(context, uri),
                path = file.path ?: queryPath(context, uri)
            )
            snapshot to facts
        }

    /**
     * 远端（NAS）图片：只取头部字节。整份下载动辄几十 MB，而信息面板需要的 EXIF 全在前 512 KB。
     */
    suspend fun readRemoteImage(url: String, authHeader: String, file: FileFacts): ExifSnapshot =
        withContext(Dispatchers.IO) {
            val head = fetchHead(url, authHeader, HEAD_BYTES)
            val exif = head?.let(::parseExif) ?: ExifSnapshot()
            val bounds = boundsOf(head)
            exif.copy(
                width = exif.width ?: bounds?.first,
                height = exif.height ?: bounds?.second
            )
        }

    /**
     * 远端视频：MediaMetadataRetriever 走 URL + 认证头，靠 Range 只拉需要的段。
     * 超过 [MAX_VIDEO_BYTES_FOR_METADATA] 的文件不试 —— 个别实现会整段拉，代价太大。
     */
    suspend fun readRemoteVideo(
        url: String,
        authHeader: String,
        file: FileFacts
    ): VideoSnapshot = withContext(Dispatchers.IO) {
        if (file.sizeBytes != null && file.sizeBytes > MAX_VIDEO_BYTES_FOR_METADATA) return@withContext VideoSnapshot()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(url, mapOf("Authorization" to authHeader))
            fun meta(key: Int): String? = retriever.extractMetadata(key)
            val width = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val height = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
            val location = meta(MediaMetadataRetriever.METADATA_KEY_LOCATION)
            val coords = location?.let(CardPlaceResolver::parseLocationMetadata)
            VideoSnapshot(
                width = if (rotation == 90 || rotation == 270) height else width,
                height = if (rotation == 90 || rotation == 270) width else height,
                durationMillis = meta(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                bitrateBps = meta(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull(),
                frameRate = if (Build.VERSION.SDK_INT >= 30) {
                    meta(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                } else null,
                mime = meta(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                rotation = rotation,
                latitude = coords?.first,
                longitude = coords?.second,
                dateTakenMillis = meta(MediaMetadataRetriever.METADATA_KEY_DATE)?.let(::parseMediaDate)
            )
        } catch (t: Throwable) {
            VideoSnapshot()
        } finally {
            runCatching { retriever.release() }
        }
    }

    // ---------- EXIF ----------

    /**
     * 信息面板里的地名。**尊重「元数据里显示地点」开关**：关着就只显示坐标，不外发。
     * 与卡片那条链路不同，这里不写 [CardPlaceResolver.lastOutcome]，免得污染卡片诊断。
     */
    suspend fun placeNameIfEnabled(context: Context, latitude: Double?, longitude: Double?): String? {
        if (latitude == null || longitude == null) return null
        if (!com.tabula.v3.data.preferences.AppPreferences(context).showCardLocation) return null
        if (!CardPlaceResolver.isUsable(latitude, longitude)) return null
        return CardPlaceResolver.placeNameFor(context, latitude, longitude)
    }

    /** 地名解析是否被用户关掉了；关掉时界面要给一句"去哪儿打开"，而不是让坐标孤零零一行。 */
    fun placeNameDisabled(context: Context): Boolean =
        !com.tabula.v3.data.preferences.AppPreferences(context).showCardLocation

    internal fun parseExif(bytes: ByteArray): ExifSnapshot = runCatching {
        val exif = ExifInterface(ByteArrayInputStream(bytes))
        val out = FloatArray(2)
        val hasGps = exif.getLatLong(out) && CardPlaceResolver.isUsable(out[0].toDouble(), out[1].toDouble())
        ExifSnapshot(
            dateTimeOriginal = parseExifDate(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)),
            make = exif.getAttribute(ExifInterface.TAG_MAKE),
            model = exif.getAttribute(ExifInterface.TAG_MODEL),
            lensModel = exif.getAttribute(ExifInterface.TAG_LENS_MODEL),
            fNumber = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0)
                .takeIf { it > 0 }?.toFloat(),
            exposureSeconds = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
                .takeIf { it > 0 },
            iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0)
                .takeIf { it > 0 },
            exposureBias = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_BIAS_VALUE, 0.0).toFloat(),
            focalLengthMm = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0)
                .takeIf { it > 0 },
            width = exif.getAttributeInt(ExifInterface.TAG_PIXEL_X_DIMENSION, 0).takeIf { it > 0 },
            height = exif.getAttributeInt(ExifInterface.TAG_PIXEL_Y_DIMENSION, 0).takeIf { it > 0 },
            orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL),
            latitude = if (hasGps) out[0].toDouble() else null,
            longitude = if (hasGps) out[1].toDouble() else null,
            software = exif.getAttribute(ExifInterface.TAG_SOFTWARE)
        )
    }.getOrElse { ExifSnapshot() }

    /** EXIF 时间没有时区，按本地时间解释（相机就是按本地时钟写的）。 */
    internal fun parseExifDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val pattern = when {
            raw.length >= 19 -> "yyyy:MM:dd HH:mm:ss"
            raw.length >= 10 -> "yyyy:MM:dd"
            else -> return null
        }
        val text = raw.trim().substring(0, minOf(raw.trim().length, pattern.length))
        // **必须关掉 lenient**：EXIF 里常见 `0000:00:00 00:00:00`、`2026:13:45 25:61:61`
        // 这类脏值，宽松模式会把它们"进位"成荒谬日期（甚至公元 1 年），
        // 界面上就显示成"年份是一串数字"。宁可不出这一行，也不显示错的时间。
        val millis = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(text)?.time
        }.getOrNull() ?: return null
        // 再兜一层：解析成功但年份离谱（早于 1970 或晚于 2100）同样丢弃。
        val year = runCatching {
            java.util.Calendar.getInstance().apply { timeInMillis = millis }.get(java.util.Calendar.YEAR)
        }.getOrDefault(0)
        return if (year in 1970..2100) millis else null
    }

    internal fun parseMediaDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (format in formats) {
            val parsed = runCatching {
                SimpleDateFormat(format, Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                    .parse(raw)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    // ---------- 本机读取 ----------

    private fun readHead(context: Context, uri: Uri): ByteArray? {
        val original = originalUri(uri)
        val viaFd = runCatching {
            context.contentResolver.openFileDescriptor(original, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { readExactly(it, HEAD_BYTES) }
            }
        }.getOrNull()
        if (viaFd != null && viaFd.isNotEmpty()) return viaFd
        return runCatching {
            context.contentResolver.openInputStream(original)?.use { readExactly(it, HEAD_BYTES) }
        }.getOrNull()
    }

    private fun originalUri(uri: Uri): Uri =
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { MediaStore.setRequireOriginal(uri) }.getOrElse { uri }
        } else {
            uri
        }

    private fun readExactly(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = java.io.ByteArrayOutputStream(minOf(maxBytes, 1 shl 16))
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(chunk, 0, minOf(chunk.size, maxBytes - total))
            if (read <= 0) break
            buffer.write(chunk, 0, read)
            total += read
        }
        return buffer.toByteArray()
    }

    private fun boundsOf(head: ByteArray?): Pair<Int, Int>? {
        head ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(head, 0, head.size, options) }
        return if (options.outWidth > 0 && options.outHeight > 0) options.outWidth to options.outHeight else null
    }

    private fun querySize(context: Context, uri: Uri): Long? = queryLong(context, uri, MediaStore.MediaColumns.SIZE)

    private fun queryModified(context: Context, uri: Uri): Long? =
        queryLong(context, uri, MediaStore.MediaColumns.DATE_MODIFIED)?.let { it * 1000 }

    private fun queryLong(context: Context, uri: Uri, column: String): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        }
    }.getOrNull()

    private fun queryMime(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.getType(uri)
    }.getOrNull()

    private fun queryPath(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    // ---------- 远端 ----------

    private fun fetchHead(url: String, authHeader: String, maxBytes: Int): ByteArray? = runCatching {
        val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", authHeader)
            setRequestProperty("Range", "bytes=0-${maxBytes - 1}")
            connectTimeout = 8_000
            readTimeout = 20_000
        }
        try {
            if (connection.responseCode >= 400) return@runCatching null
            connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (total < maxBytes) {
                    val read = input.read(chunk, 0, minOf(chunk.size, maxBytes - total))
                    if (read <= 0) break
                    out.write(chunk, 0, read)
                    total += read
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
