package com.tabula.v3.ui.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.CardPlaceResolver
import java.util.concurrent.ConcurrentHashMap

/**
 * 卡片底部元数据的取值与拼接。刻意做成不依赖 Compose / Android 的纯函数，
 * 因为"哪些字段该出现、缺了怎么退"正是最容易写错、又最该被测试钉住的部分。
 */
object CardMetadata {

    /** 拍摄时间优先用 MediaStore 解析好的 DATE_TAKEN；截图/转存文件该列为 NULL，退回落盘时间。 */
    fun captureMillis(image: ImageFile): Long = plausibleMillis(image.dateTaken ?: image.dateModified)

    /**
     * 把不可能的时间戳拉回合理区间。
     *
     * 实测（现网 NAS 上的真机照片）：部分厂商把 `DATE_TAKEN` 写成**微秒**，
     * 直接当毫秒格式化会显示成「56742-12-31」这种年份。这里按 毫秒/秒/微秒 三种单位各试一次，
     * 取第一个落在 2000 年之后、且不在未来的值；都不靠谱就退回落盘时间。
     */
    fun plausibleMillis(raw: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        if (raw <= 0L) return raw
        val floor = 946_684_800_000L // 2000-01-01
        val ceiling = nowMillis + 24L * 60 * 60 * 1000
        val candidates = listOf(raw, raw * 1000, raw / 1000)
        return candidates.firstOrNull { it in floor..ceiling } ?: raw
    }

    /**
     * 用固定的 `yyyy-MM-dd HH:mm` 而不是系统短日期格式：卡片上要横向比较的正是"哪个月"，
     * 格式稳定才不会因为设备 locale 变化而忽长忽短。时区/日历都显式可注入，便于测试。
     */
    fun dateText(
        millis: Long,
        locale: java.util.Locale = java.util.Locale.getDefault(),
        zone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", locale)
        .apply { timeZone = zone }
        .format(java.util.Date(millis))

    fun line1(dateText: String, place: String?): String {
        val trimmed = place?.trim().orEmpty()
        return if (trimmed.isEmpty()) dateText else "$dateText · $trimmed"
    }

    fun line2(album: String?, sizeBytes: Long): String =
        listOfNotNull(album?.trim()?.takeIf { it.isNotEmpty() }, formatSize(sizeBytes))
            .joinToString(" · ")

    fun formatSize(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1e9)
        bytes >= 1_000_000 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1e6)
        bytes >= 1_000 -> "${bytes / 1000} KB"
        else -> "$bytes B"
    }
}

/**
 * 地名缓存。必须缓存"解析不出来"这个结论 —— 否则每次重组都会重新打开文件读 EXIF，
 * 而绝大多数照片根本没有 GPS 段。
 *
 * 注意不能直接用 `ConcurrentHashMap<Long, String?>`：它**不接受 null 值**，
 * 而"没有 GPS"正是最常见的返回，真机上就是每张无定位的照片都 NPE 崩在主线程。
 * 所以用一层包装把"没查过"和"查过但没有"区分开。
 */
internal object CardPlaceCache {
    private class Entry(val place: String?)

    private val resolved = ConcurrentHashMap<String, Entry>()

    /** 键必须是 URI（image.key）：照片与视频的 _ID 各自自增、必然重号，用数字 id 会串到另一条媒体上。 */
    fun has(key: String) = resolved.containsKey(key)

    fun get(key: String): String? = resolved[key]?.place

    fun put(key: String, place: String?) {
        resolved[key] = Entry(place)
    }

    fun size(): Int = resolved.size

    fun clear() = resolved.clear()
}

/**
 * 解析当前照片的地名。[enabled] 为 false 时完全不读 EXIF、不碰 Geocoder。
 *
 * 与 `rememberImageFeatures` 同构：先取缓存避免闪烁，再在 LaunchedEffect 里解析
 * （`CardPlaceResolver` 内部已切到 IO 线程，EXIF 与地理编码都不许落在主线程上）。
 */
@Composable
fun rememberCardPlace(image: ImageFile, enabled: Boolean): String? {
    val context: Context = LocalContext.current

    var place by remember(image.key, enabled) {
        mutableStateOf(if (enabled) CardPlaceCache.get(image.key) else null)
    }

    LaunchedEffect(image.key, enabled) {
        if (!enabled) {
            place = null
            return@LaunchedEffect
        }
        if (CardPlaceCache.has(image.key)) {
            place = CardPlaceCache.get(image.key)
            return@LaunchedEffect
        }
        // 第二层护栏：解析内部已经吞掉 Throwable，这里再兜一次，因为一旦有别的逃逸路径，
        // LaunchedEffect 的未捕获异常会直接打死进程（表现就是"打开地点开关闪退"）。
        val resolved = try {
            CardPlaceResolver.resolve(context, image.uri)
        } catch (c: kotlinx.coroutines.CancellationException) {
            // 卡片滑走导致的取消：不算失败，交给 Compose 正常结束这次组合。
            throw c
        } catch (t: Throwable) {
            CardPlaceResolver.lastFailure = "${t.javaClass.name}: ${t.message}"
            null
        }
        CardPlaceCache.put(image.key, resolved)
        place = resolved
    }

    return place
}

/**
 * 关掉地点开关时调用。功能上并非必需（`enabled = false` 时根本不会读缓存），
 * 但把已经解析出的位置字符串留在静态内存里，对一个隐私敏感项来说不该如此。
 */
fun clearCardPlaceCache() = CardPlaceCache.clear()
