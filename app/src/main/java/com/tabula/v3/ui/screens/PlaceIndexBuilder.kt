package com.tabula.v3.ui.screens

import android.content.Context
import androidx.core.content.edit
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.CardPlaceResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
        // r591（用户报障「退出宫格再进去就要重新解析」）：坐标也持久化。
        // 之前只有「桶→地名」有缓存，每张照片的 GPS 仍要读 EXIF 头 —— 2.7 万张 × 64KB，
        // 每次进图集都重来一遍。现在 key + size 命中就直接用，size 变了才重读。
        //
        // r592（用户报障「重新进入浏览器，地点解析还是会重新解析」）：r591 只缓存了
        // **读到坐标**的照片。九成照片本来就没有 GPS（截图/微信图/导出图），这些
        // 「确认无坐标」的结论没落盘，于是每次进图集仍要把它们的 EXIF 头重读一遍 ——
        // 用户看到的就是每次都在转。现在无坐标也写一行（hasCoord=false），size 没变即跳过。
        val cachedCoords = runCatching { PlaceCoordStore.of(context).all() }.getOrDefault(emptyMap())
        val coords = HashMap<String, Pair<Double, Double>>()
        val toWrite = ArrayList<PlaceCoordRow>()
        var cacheHits = 0
        var exifReads = 0
        images.forEachIndexed { i, img ->
            val hit = cachedCoords[img.key]
            if (PlaceCoordPolicy.isCacheHit(hit, img.size)) {
                PlaceCoordPolicy.coordOf(hit)?.let { coords[img.key] = it }
                cacheHits++
            } else {
                exifReads++
                val c = CardPlaceResolver.coordinatesFor(context, img.uri, BULK_HEAD_BYTES)
                if (c != null) coords[img.key] = c
                // 有坐标记坐标；没有也记一条「已确认无坐标」，下次不再读这张的 EXIF 头。
                toWrite += PlaceCoordRow(
                    key = img.key,
                    latitude = c?.first ?: 0.0,
                    longitude = c?.second ?: 0.0,
                    sizeBytes = img.size,
                    hasCoord = c != null
                )
                // r592：全命中时不发进度 —— 否则每次进图集都闪一下「正在解析地点 0/27000」，
                // 明明只是查了一下本地缓存。只有真要读 EXIF 才让用户看到进度。
                if (i % 25 == 0 || i == images.lastIndex) onProgress(i + 1, images.size)
            }
        }
        runCatching { PlaceCoordStore.of(context).saveAll(toWrite) }
            .onFailure { android.util.Log.w("LqPlace", "坐标缓存写入失败: " + it.message) }
        android.util.Log.i("LqPlace", "坐标缓存命中 $cacheHits / ${images.size}，重读 EXIF $exifReads 张")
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
        // r591：坐标缓存与桶标签同一条隐私语义（关掉「显示地点」就该一起清），
        // 用 IO 作用域异步清——这里可能在主线程被调，清表不能卡 UI。
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { PlaceCoordStore.of(context).clear() }
        }
    }
}
