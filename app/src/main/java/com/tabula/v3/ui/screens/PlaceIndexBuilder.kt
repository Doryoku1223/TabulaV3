package com.tabula.v3.ui.screens

import android.content.Context
import androidx.core.content.edit
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.CardPlaceResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * r590 按地点分组的索引构建：整本图集批量读 GPS → 0.05° 格桶聚合 →
 * 每桶只反查一个代表点（城市+区县）→ 桶→地名持久化缓存。
 *
 * 隐私与开关：调用方必须在「元数据里显示地点」打开时才调这里（Geocoder 会外发坐标）；
 * 缺 ACCESS_MEDIA_LOCATION 时直接返回空索引（全归「未知地点」），不做几千次注定失败的读取。
 * 关闭开关时调用方调 [clearCache]，与卡片地名缓存同一语义。
 */
object PlaceIndexBuilder {

    /** EXIF 单段 ≤64KB：批量扫描用小窗口，不必每张读 1MB。 */
    private const val BULK_HEAD_BYTES = 64 * 1024

    private const val PREFS_NAME = "lq-place-buckets"

    /**
     * 返回 image.key → 组标签（地名；解析不出退坐标；无 GPS 归「未知地点」）。
     * [onProgress] 在 IO 线程回调（每 25 张与末张），供界面显示解析进度。
     */
    suspend fun build(
        context: Context,
        images: List<ImageFile>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Map<String, String> = withContext(Dispatchers.IO) {
        if (!CardPlaceResolver.hasLocationPermission(context)) return@withContext emptyMap()
        val coords = HashMap<String, Pair<Double, Double>>()
        images.forEachIndexed { i, img ->
            CardPlaceResolver.coordinatesFor(context, img.uri, BULK_HEAD_BYTES)?.let { coords[img.key] = it }
            if (i % 25 == 0 || i == images.lastIndex) onProgress(i + 1, images.size)
        }
        // 桶 → 代表点（遇到的第一个坐标）。几千张照片通常只有几十个桶。
        val reps = LinkedHashMap<String, Pair<Double, Double>>()
        for (c in coords.values) reps.putIfAbsent(PlaceGrouping.bucketKey(c.first, c.second), c)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val bucketLabels = HashMap<String, String>()
        for ((key, rep) in reps) {
            // 缓存里存的是最终标签（地名或坐标兜底），非空即「查过」，失败结论也不重查。
            val label = prefs.getString(key, null) ?: run {
                val place = CardPlaceResolver.placeNameFor(context, rep.first, rep.second)
                    ?: CardPlaceResolver.formatCoordinates(rep.first, rep.second)
                prefs.edit { putString(key, place) }
                place
            }
            bucketLabels[key] = label
        }
        images.associate { it.key to PlaceGrouping.labelFor(coords[it.key], bucketLabels) }
    }

    /** 关闭地点开关时清掉桶缓存（与 clearCardPlaceCache 同一隐私语义）。 */
    fun clearCache(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { clear() }
    }
}
