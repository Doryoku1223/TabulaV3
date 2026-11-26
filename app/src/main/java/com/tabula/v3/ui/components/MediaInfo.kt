package com.tabula.v3.ui.components

import androidx.annotation.StringRes
import com.tabula.v3.R
import com.tabula.v3.ui.util.CardMetadata
import java.util.Locale

/**
 * 面板里的一段文字：字面量或资源键。
 *
 * 为什么不是 String：`MediaInfoBuilders` 是纯函数、拿不到 Context，而文案必须进资源。
 * 所以模型里只存「要显示什么」的引用，真正解析留给 Composable（`MediaInfoSheet`）。
 */
sealed interface InfoText {
    /** 设备名、路径、尺寸、大小这类不需要翻译的值。 */
    data class Literal(val text: String) : InfoText

    /** 需要按语言解析的文案。 */
    data class Res(@StringRes val resId: Int) : InfoText
}

/** 一行信息。`copyable` 的项（坐标）点击即复制。 */
data class InfoRow(
    @StringRes val labelRes: Int,
    val value: InfoText,
    val mono: Boolean = false,
    val accent: Boolean = false,
    val copyable: Boolean = false
) {
    /** 值不需要翻译时（设备名/路径/尺寸）少写一层包装。 */
    constructor(
        labelRes: Int,
        value: String,
        mono: Boolean = false,
        accent: Boolean = false,
        copyable: Boolean = false
    ) : this(labelRes, InfoText.Literal(value), mono, accent, copyable)
}

data class InfoSection(@StringRes val titleRes: Int, val rows: List<InfoRow>)

/**
 * 查看器里的「详细信息」。
 *
 * 空行一律不进模型：EXIF 缺项太常见（截图、转存、NAS 旧文件都缺），
 * 显示一排"未知"既难看，也会让人以为应用读坏了。
 */
data class MediaInfo(
    val title: String,
    val headline: List<InfoText>,
    val sections: List<InfoSection>
) {
    val isEmpty: Boolean get() = sections.isEmpty()

    /** 收起态胶囊上那一行摘要；没有可显示的东西时返回 null，界面就不放胶囊。 */
    val summary: List<InfoText>?
        get() = headline.takeIf { it.isNotEmpty() }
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
                    ?.let { InfoRow(R.string.mi_label_taken_at, it, mono = true) },
                cameraLabel(exif.make, exif.model)?.let { InfoRow(R.string.mi_label_camera, it) },
                exif.lensModel?.takeIf { it.isNotBlank() }?.let { InfoRow(R.string.mi_label_lens, it) },
                exif.focalLengthMm?.let { InfoRow(R.string.mi_label_focal_length, formatFocalLength(it), mono = true) },
                exif.fNumber?.let { InfoRow(R.string.mi_label_aperture, formatFNumber(it), mono = true) },
                exif.exposureSeconds?.let { InfoRow(R.string.mi_label_shutter, formatShutter(it), mono = true) },
                exif.iso?.let { InfoRow(R.string.mi_label_iso, it.toString(), mono = true) },
                exif.exposureBias?.takeIf { it != 0f }?.let {
                    InfoRow(R.string.mi_label_exposure_comp, formatEv(it), mono = true)
                }
            )
            if (shooting.isNotEmpty()) add(InfoSection(R.string.mi_section_shooting, shooting))

            val pixels = pixelsRow(exif.width, exif.height)
            val imageRows = listOfNotNull(
                pixels,
                if (exif.orientation != 0 && exif.orientation != 1) {
                    InfoRow(R.string.mi_label_orientation, InfoText.Res(orientationLabel(exif.orientation)))
                } else {
                    null
                },
                exif.software?.takeIf { it.isNotBlank() }?.let { InfoRow(R.string.mi_label_software, it) }
            )
            if (imageRows.isNotEmpty()) add(InfoSection(R.string.mi_section_image, imageRows))

            fileRows(file)?.let { add(InfoSection(R.string.mi_section_file, it)) }

            locationRows(exif.latitude, exif.longitude, placeName, placeDisabled)
                ?.let { add(InfoSection(R.string.mi_section_location, it)) }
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
                snapshot.durationMillis?.let { InfoRow(R.string.mi_label_duration, formatDuration(it)!!, mono = true) },
                pixelsRow(snapshot.width, snapshot.height),
                snapshot.frameRate?.takeIf { it > 0f }?.let {
                    InfoRow(R.string.mi_label_frame_rate, formatFps(it), mono = true)
                },
                snapshot.bitrateBps?.takeIf { it > 0 }?.let {
                    InfoRow(R.string.mi_label_bitrate, formatBitrate(it), mono = true)
                },
                codecLabel(snapshot.mime)?.let { InfoRow(R.string.mi_label_codec, it) },
                snapshot.rotation?.takeIf { it != 0 }?.let { InfoRow(R.string.mi_label_rotation, "$it°") },
                formatStamp(snapshot.dateTakenMillis)?.let { InfoRow(R.string.mi_label_taken_at, it, mono = true) }
            )
            if (videoRows.isNotEmpty()) add(InfoSection(R.string.mi_section_video, videoRows))

            fileRows(file)?.let { add(InfoSection(R.string.mi_section_file, it)) }

            locationRows(snapshot.latitude, snapshot.longitude, placeName, placeDisabled)
                ?.let { add(InfoSection(R.string.mi_section_location, it)) }
        }
        return MediaInfo(file.name, headlineOf(file, snapshot.width, snapshot.height, isVideo = true), sections)
    }

    private fun headlineOf(file: FileFacts, width: Int?, height: Int?, isVideo: Boolean): List<InfoText> =
        buildList {
            if (isVideo && (width == null || height == null)) add(InfoText.Res(R.string.mi_section_video))
            if (width != null && height != null && width > 0 && height > 0) add(InfoText.Literal("$width × $height"))
            file.sizeBytes?.let { formatBytes(it) }?.let { add(InfoText.Literal(it)) }
            file.mime?.let { shortFormat(it) }?.let { add(InfoText.Literal(it)) }
        }

    private fun fileRows(file: FileFacts): List<InfoRow>? {
        val rows = listOfNotNull(
            file.sizeBytes?.let { formatBytes(it) }?.let { InfoRow(R.string.mi_label_size, it, mono = true) },
            file.mime?.let { shortFormat(it) }?.let { InfoRow(R.string.mi_label_format, it) },
            file.folder?.takeIf { it.isNotBlank() }?.let { InfoRow(R.string.mi_label_folder, it) },
            formatStamp(file.modifiedMillis)?.let { InfoRow(R.string.mi_label_modified, it, mono = true) },
            file.path?.takeIf { it.isNotBlank() }?.let { InfoRow(R.string.mi_label_path, it) }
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
            placeName?.takeIf { it.isNotBlank() }?.let { InfoRow(R.string.mi_label_place, it, accent = true) },
            // 有坐标却拿不到地名，且开关是关的：说清原因，否则用户只会觉得"只给坐标不方便"。
            // r532：detekt ComplexCondition——六条件是「有坐标但拿不到地名且开关关」的
            // 完整语义，拆分反而降低可读性，抑制留证。
            @Suppress("ComplexCondition")
            if (placeName == null && placeDisabled &&
                latitude != null && longitude != null && latitude != 0.0 && longitude != 0.0
            ) {
                InfoRow(R.string.mi_label_place, InfoText.Res(R.string.mi_place_disabled))
            } else {
                null
            },
            if (latitude != null && longitude != null && latitude != 0.0 && longitude != 0.0) {
                InfoRow(R.string.mi_label_coordinates, formatCoordinates(latitude, longitude), mono = true, copyable = true)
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
        return InfoRow(R.string.mi_label_resolution, "$width × $height$mpText", mono = true)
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

    /** 方向文案的资源键：界面按语种解析，函数本身不碰 Context。 */
    @StringRes
    internal fun orientationLabel(orientation: Int): Int = when (orientation) {
        2, 4 -> R.string.mi_orientation_mirrored_0
        3 -> R.string.mi_orientation_mirrored_180
        5, 6 -> R.string.mi_orientation_90
        7, 8 -> R.string.mi_orientation_270
        else -> R.string.mi_orientation_normal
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
        // r749：展示格式统一走 LqDateFormat（先前是本地 ThreadLocal SimpleDateFormat）
        return com.tabula.v3.ui.util.LqDateFormat.full(millis)
    }

    /**
     * r743：口径统一到 [LqSizeFormat]（1000 进制、最多两位小数）。
     * 以前这里是 1024 进制 + 去尾零，和相册列表/牌堆卡片对不上（同一张图两种数字）。
     */
    fun formatBytes(bytes: Long?): String? = com.tabula.v3.ui.util.LqSizeFormat.ofOrNull(bytes)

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
