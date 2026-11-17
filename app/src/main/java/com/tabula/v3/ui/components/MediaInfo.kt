package com.tabula.v3.ui.components

import com.tabula.v3.ui.util.CardMetadata
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 一行信息。`copyable` 的项（坐标）点击即复制。 */
data class InfoRow(
    val label: String,
    val value: String,
    val mono: Boolean = false,
    val accent: Boolean = false,
    val copyable: Boolean = false
)

data class InfoSection(val title: String, val rows: List<InfoRow>)

/**
 * 查看器里的「详细信息」。
 *
 * 空行一律不进模型：EXIF 缺项太常见（截图、转存、NAS 旧文件都缺），
 * 显示一排"未知"既难看，也会让人以为应用读坏了。
 */
data class MediaInfo(
    val title: String,
    val headline: String?,
    val sections: List<InfoSection>
) {
    val isEmpty: Boolean get() = sections.isEmpty()

    /** 收起态胶囊上那一行摘要；没有可显示的东西时返回 null，界面就不放胶囊。 */
    val summary: String?
        get() = headline
}

/** 照片 EXIF 的原始快照。字段全可空，缺失就是 null —— 由 [MediaInfoBuilders] 决定显不显示。 */
data class ExifSnapshot(
    val dateTimeOriginal: Long? = null,
    val make: String? = null,
    val model: String? = null,
    val lensModel: String? = null,
    val fNumber: Float? = null,
    val exposureSeconds: Double? = null,
    val iso: Int? = null,
    val exposureBias: Float? = null,
    val focalLengthMm: Double? = null,
    val width: Int? = null,
    val height: Int? = null,
    val orientation: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val software: String? = null
)

/** 文件层面的事实：本地与 NAS 都适用。 */
data class FileFacts(
    val name: String,
    val sizeBytes: Long? = null,
    val modifiedMillis: Long? = null,
    val mime: String? = null,
    val folder: String? = null,
    val path: String? = null,
    val takenMillis: Long? = null
)

/** 视频元数据快照。 */
data class VideoSnapshot(
    val width: Int? = null,
    val height: Int? = null,
    val durationMillis: Long? = null,
    val bitrateBps: Int? = null,
    val frameRate: Float? = null,
    val mime: String? = null,
    val rotation: Int? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val dateTakenMillis: Long? = null
)

/**
 * 把快照拼成分区。**纯函数**：没有 IO、没有 Android 依赖，单测直接钉。
 *
 * 规则：
 * - 空值不产生行；一个分区没有行就整块不出现；
 * - 相机厂商与型号相同（`Xiaomi Xiaomi 23127PN0CC`）时只写一次；
 * - 分辨率附上百万像素，方便判断"够不够用"；
 * - 坐标与地名分开：坐标来自 EXIF，地名要联网反查，后者只在开关打开时才有。
 */
object MediaInfoBuilders {

    fun image(
        exif: ExifSnapshot,
        file: FileFacts,
        placeName: String? = null,
        /** 地名解析开关是关的：有坐标却不出地名时，界面要说明原因，而不是只留一行坐标。 */
        placeDisabled: Boolean = false
    ): MediaInfo {
        val sections = buildList {
            val shooting = listOfNotNull(
                // r589：EXIF 缺时间退 MediaStore DATE_TAKEN；repo 层对已是毫秒的列再 ×1000
                // 是 r583 既定怪癖（repo 不动），消费侧必须过纠偏闸，否则截图/转存显示成五万年。
                formatStamp(exif.dateTimeOriginal ?: file.takenMillis?.let { CardMetadata.plausibleMillis(it) })
                    ?.let { InfoRow("拍摄时间", it, mono = true) },
                cameraLabel(exif.make, exif.model)?.let { InfoRow("相机", it) },
                exif.lensModel?.takeIf { it.isNotBlank() }?.let { InfoRow("镜头", it) },
                exif.focalLengthMm?.let { InfoRow("焦距", formatFocalLength(it), mono = true) },
                exif.fNumber?.let { InfoRow("光圈", formatFNumber(it), mono = true) },
                exif.exposureSeconds?.let { InfoRow("快门", formatShutter(it), mono = true) },
                exif.iso?.let { InfoRow("ISO", it.toString(), mono = true) },
                exif.exposureBias?.takeIf { it != 0f }?.let { InfoRow("曝光补偿", formatEv(it), mono = true) }
            )
            if (shooting.isNotEmpty()) add(InfoSection("拍摄", shooting))

            val pixels = pixelsRow(exif.width, exif.height)
            val imageRows = listOfNotNull(
                pixels,
                if (exif.orientation != 0 && exif.orientation != 1) InfoRow("方向", orientationLabel(exif.orientation)) else null,
                exif.software?.takeIf { it.isNotBlank() }?.let { InfoRow("处理软件", it) }
            )
            if (imageRows.isNotEmpty()) add(InfoSection("图像", imageRows))

            fileRows(file)?.let { add(InfoSection("文件", it)) }

            locationRows(exif.latitude, exif.longitude, placeName, placeDisabled)?.let { add(InfoSection("位置", it)) }
        }
        return MediaInfo(file.name, headlineOf(file, exif.width, exif.height, isVideo = false), sections)
    }

    fun video(
        snapshot: VideoSnapshot,
        file: FileFacts,
        placeName: String? = null,
        placeDisabled: Boolean = false
    ): MediaInfo {
        val sections = buildList {
            val videoRows = listOfNotNull(
                snapshot.durationMillis?.let { InfoRow("时长", formatDuration(it)!!, mono = true) },
                pixelsRow(snapshot.width, snapshot.height),
                snapshot.frameRate?.takeIf { it > 0f }?.let { InfoRow("帧率", formatFps(it), mono = true) },
                snapshot.bitrateBps?.takeIf { it > 0 }?.let { InfoRow("码率", formatBitrate(it), mono = true) },
                codecLabel(snapshot.mime)?.let { InfoRow("编码", it) },
                snapshot.rotation?.takeIf { it != 0 }?.let { InfoRow("旋转", "$it°") },
                formatStamp(snapshot.dateTakenMillis)?.let { InfoRow("拍摄时间", it, mono = true) }
            )
            if (videoRows.isNotEmpty()) add(InfoSection("视频", videoRows))

            fileRows(file)?.let { add(InfoSection("文件", it)) }

            locationRows(snapshot.latitude, snapshot.longitude, placeName, placeDisabled)?.let { add(InfoSection("位置", it)) }
        }
        return MediaInfo(file.name, headlineOf(file, snapshot.width, snapshot.height, isVideo = true), sections)
    }

    private fun headlineOf(file: FileFacts, width: Int?, height: Int?, isVideo: Boolean): String? {
        val parts = buildList {
            if (isVideo && (width == null || height == null)) add("视频")
            if (width != null && height != null && width > 0 && height > 0) add("$width × $height")
            file.sizeBytes?.let { formatBytes(it) }?.let { add(it) }
            file.mime?.let { shortFormat(it) }?.let { add(it) }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun fileRows(file: FileFacts): List<InfoRow>? {
        val rows = listOfNotNull(
            file.sizeBytes?.let { formatBytes(it) }?.let { InfoRow("大小", it, mono = true) },
            file.mime?.let { shortFormat(it) }?.let { InfoRow("格式", it) },
            file.folder?.takeIf { it.isNotBlank() }?.let { InfoRow("位置", it) },
            formatStamp(file.modifiedMillis)?.let { InfoRow("修改时间", it, mono = true) },
            file.path?.takeIf { it.isNotBlank() }?.let { InfoRow("路径", it) }
        )
        return rows.takeIf { it.isNotEmpty() }
    }

    private fun locationRows(
        latitude: Double?,
        longitude: Double?,
        placeName: String?,
        placeDisabled: Boolean
    ): List<InfoRow>? {
        val rows = listOfNotNull(
            placeName?.takeIf { it.isNotBlank() }?.let { InfoRow("地名", it, accent = true) },
            // 有坐标却拿不到地名，且开关是关的：说清原因，否则用户只会觉得"只给坐标不方便"。
            // r532：detekt ComplexCondition——六条件是「有坐标但拿不到地名且开关关」的
            // 完整语义，拆分反而降低可读性，抑制留证。
            @Suppress("ComplexCondition")
            if (placeName == null && placeDisabled &&
                latitude != null && longitude != null && latitude != 0.0 && longitude != 0.0
            ) {
                InfoRow("地名", "已关闭（在「显示设置」里开启「元数据里显示地点」）")
            } else {
                null
            },
            if (latitude != null && longitude != null && latitude != 0.0 && longitude != 0.0) {
                InfoRow("坐标", formatCoordinates(latitude, longitude), mono = true, copyable = true)
            } else {
                null
            }
        )
        return rows.takeIf { it.isNotEmpty() }
    }

    private fun pixelsRow(width: Int?, height: Int?): InfoRow? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val mp = width.toLong() * height.toLong() / 1_000_000.0
        val mpText = if (mp >= 1.0) "（${trimDecimal(mp)} MP）" else ""
        return InfoRow("分辨率", "$width × $height$mpText", mono = true)
    }

    internal fun cameraLabel(make: String?, model: String?): String? {
        val m = make?.trim()?.takeIf { it.isNotEmpty() }
        val d = model?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            m == null && d == null -> null
            m == null -> d
            d == null -> m
            d.startsWith(m, ignoreCase = true) -> d
            m.startsWith(d, ignoreCase = true) -> m
            else -> "$m $d"
        }
    }

    internal fun orientationLabel(orientation: Int): String = when (orientation) {
        2, 3, 4 -> "旋转 ${if (orientation == 3) 180 else 0}°" + "（镜像）"
        5, 6 -> "旋转 90°"
        7, 8 -> "旋转 270°"
        else -> "正常"
    }

    internal fun codecLabel(mime: String?): String? = when (mime?.lowercase()) {
        null -> null
        "video/mp4", "video/avc", "video/x-h264" -> "H.264 / MP4"
        "video/hevc", "video/x-h265" -> "H.265 / HEVC"
        "video/x-msvideo" -> "AVI"
        "video/quicktime" -> "MOV"
        "video/webm" -> "WebM"
        "video/3gpp" -> "3GP"
        else -> mime.substringAfterLast('/').uppercase()
    }

    internal fun shortFormat(mime: String?): String? = when {
        mime == null -> null
        mime.equals("image/jpeg", true) -> "JPEG"
        mime.equals("image/png", true) -> "PNG"
        mime.equals("image/heic", true) || mime.equals("image/heif", true) -> "HEIC"
        mime.equals("image/webp", true) -> "WebP"
        mime.equals("image/gif", true) -> "GIF"
        mime.startsWith("video/") -> mime.substringAfterLast('/').uppercase()
        else -> mime.substringAfterLast('/').uppercase()
    }

    // ---------- 格式化 ----------

    /** 2026-10-30 10:08:12；0 与负数按"没有"处理（EXIF 里 0 是占位符）。 */
    fun formatStamp(millis: Long?): String? {
        if (millis == null || millis <= 0L) return null
        return stampFormat.get()!!.format(Date(millis))
    }

    private val stampFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    }

    fun formatBytes(bytes: Long?): String? {
        if (bytes == null || bytes < 0) return null
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "${trimDecimal(kb)} KB"
        val mb = kb / 1024.0
        if (mb < 1024) return "${trimDecimal(mb)} MB"
        return "${trimDecimal(mb / 1024.0)} GB"
    }

    /** 00:31 / 1:02:03；用于进度条两端，宁可短也不要挤。 */
    fun formatDuration(millis: Long?): String? {
        if (millis == null || millis < 0) return null
        val total = millis / 1000
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val seconds = total % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFNumber(fNumber: Float): String = "ƒ/${trimDecimal(fNumber.toDouble())}"

    fun formatFocalLength(mm: Double): String = "${trimDecimal(mm)} mm"

    fun formatShutter(seconds: Double): String {
        if (seconds <= 0) return "—"
        return if (seconds < 1.0) {
            "1/${Math.round(1.0 / seconds)} s"
        } else {
            "${trimDecimal(seconds)} s"
        }
    }

    fun formatEv(bias: Float): String {
        val sign = if (bias >= 0) "+" else ""
        return "$sign${trimDecimal(bias.toDouble())} EV"
    }

    fun formatFps(fps: Float): String = "${trimDecimal(fps.toDouble())} fps"

    fun formatBitrate(bps: Int): String {
        val kbps = bps / 1000.0
        return if (kbps < 1000) "${trimDecimal(kbps)} kbps" else "${trimDecimal(kbps / 1000.0)} Mbps"
    }

    fun formatCoordinates(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.4f, %.4f", latitude, longitude)

    /** 去掉多余的小数：3.4 而不是 3.40，12 而不是 12.0。 */
    internal fun trimDecimal(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == Math.floor(rounded) && rounded < 1e7) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }
}
