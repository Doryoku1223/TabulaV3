package com.tabula.v3.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.InputStream

/**
 * 从照片 EXIF 的 GPS 坐标解析一个简短地名，供卡片元数据显示。
 *
 * 原料只有 EXIF 坐标 —— MediaStore 的 LATITUDE/LONGITUDE 自 API 29 起对非本应用拥有的文件恒返回 0.0，
 * 系统相册算好的地名也没有任何对第三方开放的接口，所以"坐标→地名"这一步必须自己走。
 *
 * 隐私：[Geocoder] 的后端是设备相关的，多数实现会把坐标发给系统定位/地图服务。因此调用方必须把它
 * 放在一个默认关闭的开关后面，不能默认外发用户坐标。
 */
object CardPlaceResolver {

    private const val TAG = "CardPlaceResolver"

    /** 头部读取窗口：EXIF 单段 ≤64KB，多段 EXIF + XMP 也远小于 1MB。 */
    private const val EXIF_HEAD_BYTES = 1 shl 20

    /** 最近一次失败原因，供界面说明"这台机器解析不了地名"，而不是静默什么都不显示。 */
    var lastFailure: String? = null
        internal set

    /**
     * 最近一次解析的结论，直接显示在设置项下面。
     *
     * 必须是 Compose 状态：用户打开开关后如果一直不出地名，"什么都没发生"和"解析失败"
     * 在界面上长得一模一样，只能靠这行字区分。
     */
    var lastOutcome by mutableStateOf<String?>(null)
        internal set

    /**
     * 平台调用的统一护栏。
     *
     * 必须抓 `Throwable` 而不是 `Exception`：没有地理编码后端的机型上 `Geocoder` 抛
     * `ServiceConfigurationError`，读大 HEIC 的 EXIF 可能抛 `OutOfMemoryError`，两者都继承
     * `Error`，`catch (Exception)` 拦不住，会一路逃进协程把进程打死。
     */
    internal fun <T> guarding(what: String, block: () -> T): T? = try {
        block().also { lastFailure = null }
    } catch (t: Throwable) {
        lastFailure = "${t.javaClass.name}: ${t.message}"
        Log.e(TAG, "$what 失败", t)
        null
    }

    suspend fun resolve(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val coordinates = readGps(context, uri)
        if (coordinates == null) {
            lastOutcome = if (lastFailure != null) {
                "读不到 GPS：${lastFailure}"
            } else {
                "这张照片没有 GPS 坐标（截图、转发过的图片通常会被抹掉）"
            }
            return@withContext null
        }
        val place = reverseGeocode(context, coordinates.first, coordinates.second)
        lastOutcome = when {
            place != null -> "已解析：$place"
            lastFailure != null -> "有坐标，但系统没能给出地名（${lastFailure}）；卡片上改显示坐标"
            else -> "有坐标，但系统没有返回地名（这台设备可能没有可用的地理编码服务）；卡片上改显示坐标"
        }
        // 拿不到地名时退回坐标：用户打开开关是为了"看到位置"，
        // 而"什么都没有"既分不清是没 GPS 还是没地名服务，也不满足这个诉求。
        place ?: formatCoordinates(coordinates.first, coordinates.second)
    }

    internal fun formatCoordinates(latitude: Double, longitude: Double): String =
        String.format(java.util.Locale.US, "%.4f, %.4f", latitude, longitude)

    private fun readGps(context: Context, uri: Uri): Pair<Double, Double>? = guarding("读取 EXIF GPS") {
        // 1) 先问系统：MediaStore 的 LATITUDE/LONGITUDE 是扫描时由系统自己从 EXIF 解出来的，
        //    不用读文件。云盘占位、共享存储受限、文件被"优化存储"换成占位符时，这一条仍然可能有值。
        readLocationFromMediaStore(context, uri)?.let { return@guarding it }

        val head = readHead(context, uri, EXIF_HEAD_BYTES)
        // 2) 自写解析器：`ExifInterface` 在个别真机上会把同一份字节的 GPS 读成 0/1（见 ExifGps 注释）。
        head?.let { ExifGps.read(it) }?.let { return@guarding it }

        // 3) 兜底 `ExifInterface`：HEIC 等非 JPEG 容器不归自写解析器管。
        if (head != null) {
            val out = FloatArray(2)
            val exif = runCatching { ExifInterface(ByteArrayInputStream(head)) }.getOrNull()
            if (exif != null && exif.getLatLong(out) && isUsable(out[0].toDouble(), out[1].toDouble())) {
                return@guarding Pair(out[0].toDouble(), out[1].toDouble())
            }
        }

        // 4) 直接给 fd 再试一次（有的 ROM 只认 fd 这条路）。
        val out = FloatArray(2)
        val viaDescriptor = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                ExifInterface(pfd.fileDescriptor).getLatLong(out)
            }
        }.getOrNull()
        if (viaDescriptor == true && isUsable(out[0].toDouble(), out[1].toDouble())) {
            return@guarding Pair(out[0].toDouble(), out[1].toDouble())
        }

        // 5) 最后一层：系统媒体元数据里的 LOCATION 字段。
        readLocationViaRetriever(context, uri)?.let { return@guarding it }

        lastFailure = when {
            head == null || head.isEmpty() -> "读不到文件内容（可能被系统冻结或权限不足）"
            ExifGps.lastStage.startsWith("no-tiff") -> "文件头部 ${head.size / 1024} KB 里没有 EXIF 段"
            else -> "EXIF 解析停在 ${ExifGps.lastStage}，没有可用的 GPS"
        }
        null
    }

    /** 坐标是否可信：0,0 是"没有"，超出范围的是脏数据，都不该拿去反查地名。 */
    internal fun isUsable(latitude: Double, longitude: Double): Boolean =
        latitude in -90.0..90.0 && longitude in -180.0..180.0 && !(latitude == 0.0 && longitude == 0.0)

    /**
     * 系统媒体库里的坐标。**不用行级云标志**、也不要求文件可读 —— 系统扫描时就把 EXIF 里的
     * 经纬度写进了这两列，正好覆盖"文件字节读不到但系统解析过"的情况。
     */
    private fun readLocationFromMediaStore(context: Context, uri: Uri): Pair<Double, Double>? = guarding("读取媒体库坐标") {
        val id = android.content.ContentUris.parseId(uri)
        val isVideo = uri.path?.contains("/video/") == true
        val table = if (isVideo) {
            android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val latColumn = if (isVideo) {
            android.provider.MediaStore.Video.Media.LATITUDE
        } else {
            android.provider.MediaStore.Images.Media.LATITUDE
        }
        val lonColumn = if (isVideo) {
            android.provider.MediaStore.Video.Media.LONGITUDE
        } else {
            android.provider.MediaStore.Images.Media.LONGITUDE
        }

        var found: Pair<Double, Double>? = null
        context.contentResolver.query(table, arrayOf(latColumn, lonColumn), "_id=?", arrayOf(id.toString()), null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0) && !cursor.isNull(1)) {
                    val lat = cursor.getDouble(0)
                    val lon = cursor.getDouble(1)
                    if (isUsable(lat, lon)) found = lat to lon
                }
            }
        found
    }

    /** 系统媒体元数据里的 LOCATION 字段形如 "+30.7659+104.1342/"。 */
    private fun readLocationViaRetriever(context: Context, uri: Uri): Pair<Double, Double>? {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val raw = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_LOCATION)
                ?: return null
            parseLocationMetadata(raw)
        } catch (t: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * 解析 `METADATA_KEY_LOCATION`（形如 `+30.7659+104.1342/`）。
     *
     * 之前这里的正则少写了反斜杠（`\\d` 被写成 `d`），实际匹配的是字母 d，永远解析不出来 ——
     * 这一层等于从未生效过。正则单独拿出来，用单测钉死。
     */
    internal fun parseLocationMetadata(raw: String): Pair<Double, Double>? {
        val match = LOCATION_PATTERN.find(raw.trim()) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        return if (isUsable(lat, lon)) lat to lon else null
    }

    private val LOCATION_PATTERN = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")

    /**
     * 读文件头，最多 [maxBytes]。
     *
     * **必须优先走文件描述符**：实测这台真机上 `openInputStream` 读到的 1 MB 与磁盘文件的 md5
     * 不一致（后半段是零），于是 GPS IFD（在 10 KB 处）读出来全是 0 —— 这正是"打开了地点却什么都不显示"的原因。
     * `openFileDescriptor` 给出的真实 fd 读出来与文件逐字节一致。
     */
    private fun readHead(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
        val viaFd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { readExactly(it, maxBytes) }
            }
        }.getOrNull()
        if (viaFd != null && viaFd.isNotEmpty()) return viaFd

        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { readExactly(it, maxBytes) }
        }.getOrNull()
    }

    private fun readExactly(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArrayOutputStream(minOf(maxBytes, 1 shl 16))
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

    private fun reverseGeocode(context: Context, latitude: Double, longitude: Double): String? =
        guarding("反查地名") {
            val addresses: List<Address> = Geocoder(context).getFromLocation(latitude, longitude, 1)
                .orEmpty()
            labelOf(addresses.firstOrNull())
        }

    /**
     * 只取到「城市 + 区县」这一级。街道与门牌对"这张要不要留"没有决策价值，
     * 却是最具体的位置信息，没必要显示在一张会被截图分享的卡片上。
     */
    internal fun labelOf(address: Address?): String? {
        if (address == null) return null
        val parts = listOf(address.locality, address.subLocality)
            .map { it?.trim().orEmpty() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (parts.isNotEmpty()) return parts.joinToString(" ")

        // 小地方常没有 locality，退回区县，再退到省。
        return listOf(address.subAdminArea, address.adminArea)
            .map { it?.trim().orEmpty() }
            .firstOrNull { it.isNotEmpty() }
    }
}
