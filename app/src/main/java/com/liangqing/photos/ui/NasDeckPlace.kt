package com.liangqing.photos.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.liangqing.photos.deck.DeckMedia
import com.tabula.v3.data.repository.CardPlaceResolver
import com.tabula.v3.data.repository.ExifGps
import java.util.concurrent.ConcurrentHashMap

/**
 * r651（用户报障「NAS 牌堆上面的照片不显示地理位置」）：远端卡片的地点行。
 *
 * 手机牌堆的地名来自 MediaStore + EXIF（见 `CardPlaceResolver`）；NAS 上没有 MediaStore 行，
 * 只能自己取字节读 EXIF。这里只拉**文件头**（EXIF 单段 ≤64KB），交给自写的
 * `ExifGps` 解析坐标，再走与手机完全同一条反查地名的口子 —— 两页写出来是同一行字。
 *
 * 与手机侧同样的隐私口径：只在「卡片显示地点」开关打开时才解析（开关由调用方控制），
 * 关掉时一声不响、不发请求、不碰 Geocoder。
 */
private object NasPlaceCache {
    private val cache = ConcurrentHashMap<String, String>()

    /** 「查过但没有」也要记住，否则每次重组都会重新拉一次头部。 */
    private val empty = ConcurrentHashMap<String, Boolean>()

    fun get(key: String): String? = cache[key]

    fun has(key: String): Boolean = cache.containsKey(key) || empty.containsKey(key)

    fun put(key: String, place: String?) {
        if (place.isNullOrBlank()) {
            empty[key] = true
        } else {
            cache[key] = place
        }
    }
}

/**
 * 当前 NAS 卡片的地点（如「成都市」）；解析不出 / 未开启 / 视频都返回 null。
 *
 * 视频的 GPS 在 moov 里，不在文件头 —— 为了不把整段视频拉下来，这里如实不给地点，
 * 查看器里仍能看到完整文件信息。
 */
@Composable
internal fun rememberNasPlace(
    item: DeckMedia,
    enabled: Boolean,
    urlFor: (String) -> String,
    authProvider: () -> String
): String? {
    val context = LocalContext.current
    // 回调参数直接进 LaunchedEffect 会被 detekt 判为不稳定依赖（重组换 lambda 会重启/读到旧闭包），
    // 这里按官方建议包一层 rememberUpdatedState，effect 内只读 State。
    val latestUrlFor by rememberUpdatedState(urlFor)
    val latestAuth by rememberUpdatedState(authProvider)
    var place by remember(item.key, enabled) {
        mutableStateOf(if (enabled) NasPlaceCache.get(item.key) else null)
    }

    LaunchedEffect(item.key, enabled) {
        if (!enabled || item.isVideo) {
            place = null
            return@LaunchedEffect
        }
        if (NasPlaceCache.has(item.key)) {
            place = NasPlaceCache.get(item.key)
            return@LaunchedEffect
        }
        val path = item.primaryNasPath ?: return@LaunchedEffect
        val resolved = runCatching {
            val url = latestUrlFor(path)
            val head = fetchRemoteHeadBytes(url, latestAuth(), EXIF_HEAD_BYTES)
            val coords = head?.let { ExifGps.read(it) } ?: return@runCatching null
            CardPlaceResolver.placeNameFor(context, coords.first, coords.second)
        }.getOrNull()
        NasPlaceCache.put(item.key, resolved)
        place = resolved
    }

    return place
}

/** 与手机侧读 EXIF 的窗口同量级：多段 EXIF + XMP 也都在这个范围内。 */
private const val EXIF_HEAD_BYTES = 256 * 1024
