package com.tabula.v3.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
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
 * 注意：Android 10 起定位元数据是**受保护**的。没有 `ACCESS_MEDIA_LOCATION` 时，
 * MediaProvider 会把文件里的 GPS 抹成 `0/1,0/1,0/1` 再交给应用 —— 用 content URI、fd、
 * 甚至按 `_data` 直读都是抹过的副本；有权限也必须对 URI 调 `MediaStore.setRequireOriginal()`
 * 才拿得到原始字节。这就是"照片明明有坐标，应用里全是 0"的根因。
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

    /** 最近一次解析的逐级明细（媒体库坐标 / 头部大小 / 各解析器停点），只进诊断，不上界面。 */
    @Volatile
    var lastDetail: List<String>? = null
        internal set

    /** MediaStore 里记的原始经纬度（哪怕是 0），用于诊断系统到底看到没看到坐标。 */
    @Volatile
    private var mediaStoreRawLocation: String? = null

    /**
     * 平台调用的统一护栏。
     *
     * 必须抓 `Throwable` 而不是 `Exception`：没有地理编码后端的机型上 `Geocoder` 抛
     * `ServiceConfigurationError`，读大 HEIC 的 EXIF 可能抛 `OutOfMemoryError`，两者都继承
     * `Error`，`catch (Exception)` 拦不住，会一路逃进协程把进程打死。
     *
     * **成功时不在这里清 [lastFailure]**：调用方（`readGps`）会在块内写明"停在哪一步"，
     * 这里再清一次会把那条结论抹掉，界面于是永远显示"没有 GPS 坐标"。
     */
    internal fun <T> guarding(what: String, block: () -> T): T? = try {
        block()
    } catch (c: kotlinx.coroutines.CancellationException) {
        // 协程取消不是"失败"：卡片滑走时 LaunchedEffect 会被取消，记成失败会污染诊断。
        throw c
    } catch (t: Throwable) {
        lastFailure = "${t.javaClass.name}: ${t.message}"
        Log.e(TAG, "$what 失败", t)
        null
    }

    suspend fun resolve(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        lastFailure = null
        lastDetail = null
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

    /**
     * 一次扫描最近 [limit] 张照片，统计其中多少张带可用坐标，并给出第一张能出结果的例子。
     *
     * 这一次操作同时在回答两个问题：**这条链路在这台手机上通不通**，以及**这些照片本身有没有坐标**。
     * 用户不必再自己去相册里翻"到底哪张有定位"。
     */
    suspend fun probeRecentPhotos(context: Context, limit: Int = 30): String = withContext(Dispatchers.IO) {
        // 权限缺失时不管扫描多少张都只会看到 0 —— 直接说破，别让用户以为照片本身没坐标。
        if (!hasLocationPermission(context)) {
            lastOutcome = "没有「照片位置」权限（ACCESS_MEDIA_LOCATION）：系统会把所有照片的 GPS 抹成 0。先在设置页授权，再扫描。"
            return@withContext lastOutcome!!
        }
        val candidates = recentImageUris(context, limit)
        if (candidates.isEmpty()) {
            lastOutcome = "相册里没有可检测的照片"
            return@withContext lastOutcome!!
        }
        var withGps = 0
        var example: String? = null
        for ((uri, name) in candidates) {
            val coordinates = readGps(context, uri) ?: continue
            withGps++
            if (example == null) {
                val place = reverseGeocode(context, coordinates.first, coordinates.second)
                example = "$name：${place ?: formatCoordinates(coordinates.first, coordinates.second)}"
            }
        }
        val summary = if (withGps == 0) {
            "最近 ${candidates.size} 张照片的 EXIF 里都没有 GPS 坐标（相机可能没开位置记录）"
        } else {
            "最近 ${candidates.size} 张照片里 $withGps 张带 GPS；例：$example"
        }
        lastOutcome = summary
        summary
    }

    /** 最近 [limit] 张照片的 (uri, 文件名)，按修改时间倒序。 */
    private fun recentImageUris(context: Context, limit: Int): List<Pair<Uri, String>> = runCatching {
        val idColumn = android.provider.MediaStore.Images.Media._ID
        val nameColumn = android.provider.MediaStore.Images.Media.DISPLAY_NAME
        val out = mutableListOf<Pair<Uri, String>>()
        context.contentResolver.query(
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(idColumn, nameColumn),
            null,
            null,
            "${android.provider.MediaStore.Images.Media.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            while (cursor.moveToNext() && out.size < limit) {
                out += android.content.ContentUris.withAppendedId(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(0)
                ) to (cursor.getString(1) ?: "(未知文件名)")
            }
        }
        out
    }.getOrElse { emptyList() }

    internal fun formatCoordinates(latitude: Double, longitude: Double): String =
        String.format(java.util.Locale.US, "%.4f, %.4f", latitude, longitude)

    /** 有没有读取照片位置的系统权限；API 29 以下没有这个概念，视为有。 */
    fun hasLocationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 29 ||
            context.checkSelfPermission(android.Manifest.permission.ACCESS_MEDIA_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * 要原始字节的 URI。
     *
     * 持有 `ACCESS_MEDIA_LOCATION` 也**必须**显式调用：不调用 `setRequireOriginal` 时，
     * 系统返回的仍是被抹掉 GPS 的副本（官方文档的标准做法）。非 MediaStore URI 或
     * 权限未授予时会抛异常，退回原 URI 即可，后续分支会给出准确原因。
     */
    private fun originalUri(uri: Uri): Uri =
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { MediaStore.setRequireOriginal(uri) }.getOrElse { uri }
        } else {
            uri
        }

    /**
     * 只取坐标、不反查地名、不动 [lastOutcome]（r590 地点分组批量扫描用）。
     * [headBytes] 可缩小读取窗口：EXIF 单段 ≤64KB，批量扫几千张时用 64KB 就够，
     * 不必每张读 1MB。失败结论仍会写 [lastFailure]/[lastDetail]（只进诊断，不上界面）。
     */
    suspend fun coordinatesFor(context: Context, uri: Uri, headBytes: Int = EXIF_HEAD_BYTES): Pair<Double, Double>? =
        withContext(Dispatchers.IO) { readGps(context, uri, headBytes) }

    private fun readGps(context: Context, uri: Uri, headBytes: Int = EXIF_HEAD_BYTES): Pair<Double, Double>? = guarding("读取 EXIF GPS") {
        val details = mutableListOf<String>()
        lastDetail = details
        val locationGranted = hasLocationPermission(context)
        details += "位置权限=${if (locationGranted) "已授予" else "未授予"}"

        // 1) 先问系统：MediaStore 的 LATITUDE/LONGITUDE 是扫描时由系统自己从 EXIF 解出来的，
        //    不用读文件。云盘占位、共享存储受限、文件被"优化存储"换成占位符时，这一条仍然可能有值。
        readLocationFromMediaStore(context, uri)?.let { return@guarding it }
        details += "媒体库坐标=${mediaStoreRawLocation ?: "空"}"

        // 所有按字节读的分支都走 original，否则拿到的是系统抹过 GPS 的副本。
        val original = originalUri(uri)
        val head = readHead(context, original, headBytes)
        details += "头部=${head?.size?.div(1024) ?: 0}KB"
        details += "文件大小=${querySize(context, uri)?.toString() ?: "?"}"
        // 2) 自写解析器：`ExifInterface` 在个别真机上会把同一份字节的 GPS 读成 0/1（见 ExifGps 注释）。
        head?.let { ExifGps.read(it) }?.let { return@guarding it }
        details += "自写解析=${ExifGps.lastStage}"

        // 3) 兜底 `ExifInterface`：HEIC 等非 JPEG 容器不归自写解析器管。
        if (head != null) {
            val out = FloatArray(2)
            val exif = runCatching { ExifInterface(ByteArrayInputStream(head)) }.getOrNull()
            if (exif != null) {
                details += "ExifInterface lat=${exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE) ?: "-"}"
                if (exif.getLatLong(out) && isUsable(out[0].toDouble(), out[1].toDouble())) {
                    return@guarding Pair(out[0].toDouble(), out[1].toDouble())
                }
            }
        }

        // 4) 直接给 fd 再试一次（有的 ROM 只认 fd 这条路）。
        val out = FloatArray(2)
        val viaDescriptor = runCatching {
            context.contentResolver.openFileDescriptor(original, "r")?.use { pfd ->
                ExifInterface(pfd.fileDescriptor).getLatLong(out)
            }
        }.getOrNull()
        if (viaDescriptor == true && isUsable(out[0].toDouble(), out[1].toDouble())) {
            return@guarding Pair(out[0].toDouble(), out[1].toDouble())
        }

        // 5) 绕过 ContentProvider 直接从磁盘读同一个文件：实测过 content:// 读到的字节
        //    与磁盘文件不一致的机型，这时只有直读能拿到真实 EXIF。
        //    这里仍用原 URI 查 _data —— original 只是给 open* 用的查询参数。
        val diskHead = readHeadFromDisk(context, uri, headBytes)
        details += "磁盘直读=${diskHead?.size?.div(1024) ?: 0}KB"
        diskHead?.let { ExifGps.read(it) }?.let { return@guarding it }
        details += "直读解析=${ExifGps.lastStage}"

        // 6) GPS 只写在 XMP 里的文件（部分相机/编辑器）。ExifInterface 的 latLong 读不到这种。
        head?.let { readGpsFromXmp(it) }?.let { return@guarding it }

        // 7) 最后一层：系统媒体元数据里的 LOCATION 字段。
        readLocationViaRetriever(context, original)?.let { return@guarding it }

        lastFailure = describeGpsFailure(ExifGps.lastStage, head?.size, locationGranted)
        null
    }

    /**
     * 失败文案。**必须区分"照片真的没坐标"和"系统不让读坐标"** ——
     * 后者是权限问题，用户授权就能修好；前者只能换照片。曾经一律报"拍摄时没记录位置"，
     * 把用户引到完全错误的方向上。
     */
    internal fun describeGpsFailure(
        stage: String,
        headSize: Int?,
        hasLocationPermission: Boolean
    ): String = when {
        headSize == null || headSize == 0 -> "读不到文件内容（可能被系统冻结或权限不足）"
        stage.startsWith("no-tiff") -> "文件头部 ${headSize / 1024} KB 里没有 EXIF 段"
        stage == "zero" && !hasLocationPermission ->
            "EXIF 坐标被系统抹成 0（缺少「照片位置」权限 ACCESS_MEDIA_LOCATION）"
        stage == "zero" -> "EXIF 里的 GPS 全是 0（拍摄时没记录位置）"
        else -> "EXIF 解析停在 $stage，没有可用的 GPS"
    }

    /** 手机上这份文件的字节数：与 NAS 备份对照，就能判断手机端那份是不是被改写过。 */
    private fun querySize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.SIZE), null, null, null)
            ?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
    }.getOrNull()

    /** 直接按 MediaStore 记的绝对路径读文件头；拿不到路径或没有读权限时返回 null。 */
    private fun readHeadFromDisk(context: Context, uri: Uri, maxBytes: Int = EXIF_HEAD_BYTES): ByteArray? = runCatching {
        val path = context.contentResolver.query(uri, arrayOf("_data"), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: return@runCatching null
        java.io.File(path).takeIf { it.canRead() }?.let { file ->
            FileInputStream(file).use { readExactly(it, maxBytes) }
        }
    }.getOrNull()

    /**
     * XMP 里的 GPS（`exif:GPSLatitude="30,45,57.2"` 这种「度,分,秒」写法）。
     * 主流手机相册不这么存，但确实有相机/编辑器只写 XMP 不写 EXIF GPS IFD。
     */
    private fun readGpsFromXmp(head: ByteArray): Pair<Double, Double>? = runCatching {
        val text = String(head, Charsets.ISO_8859_1)
        if (!text.contains("xmpmeta", ignoreCase = true)) return@runCatching null
        fun value(tag: String): String? =
            Regex("""$tag="([^"]+)"""").find(text)?.groupValues?.get(1)
        fun dms(raw: String?): Double? = raw?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() }
            ?.takeIf { it.size >= 3 }
            ?.let { it[0] + it[1] / 60.0 + it[2] / 3600.0 }
        val lat = dms(value("GPSLatitude")) ?: return@runCatching null
        val lon = dms(value("GPSLongitude")) ?: return@runCatching null
        val signedLat = if (value("GPSLatitudeRef")?.startsWith("S") == true) -lat else lat
        val signedLon = if (value("GPSLongitudeRef")?.startsWith("W") == true) -lon else lon
        if (isUsable(signedLat, signedLon)) signedLat to signedLon else null
    }.getOrNull()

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
        mediaStoreRawLocation = "无此行"
        context.contentResolver.query(table, arrayOf(latColumn, lonColumn), "_id=?", arrayOf(id.toString()), null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val lat = if (cursor.isNull(0)) null else cursor.getDouble(0)
                    val lon = if (cursor.isNull(1)) null else cursor.getDouble(1)
                    mediaStoreRawLocation = if (lat == null || lon == null) "空" else "lat=$lat,lon=$lon"
                    if (lat != null && lon != null && isUsable(lat, lon)) found = lat to lon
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
     * 给信息面板用：把坐标反查成"城市 + 区县"。
     *
     * 与 [resolve] 不同，这里**不改** [lastOutcome] / [lastFailure] —— 它只是详情页里的一行，
     * 不该污染卡片地点的诊断结论。拿不到地名返回 null，界面就只显示坐标。
     */
    suspend fun placeNameFor(context: Context, latitude: Double, longitude: Double): String? =
        withContext(Dispatchers.IO) { reverseGeocode(context, latitude, longitude) }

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
