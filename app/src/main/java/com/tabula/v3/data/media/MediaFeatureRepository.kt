package com.tabula.v3.data.media

import android.content.Context
import com.liangqing.photos.index.MediaFeatureDatabase
import com.liangqing.photos.index.RoomMediaFeatureStore
import com.tabula.v3.data.model.MediaFeature
import com.tabula.v3.data.model.MediaFeatureLookup

/**
 * 深扫缓存的进程级入口。
 *
 * 一条库连接 + 一份内存映射就够：扫描是低频的，而筛选是高频的，所以读走内存、写才落库。
 */
class MediaFeatureRepository private constructor(
    private val store: RoomMediaFeatureStore,
    private val scanner: MediaFeatureScanner
) {

    val lookup: (String) -> MediaFeature? get() = { uri -> store.lookup.lookup(uri) }

    val lookupInterface: MediaFeatureLookup get() = store.lookup

    suspend fun warmUp() {
        store.reload()
    }

    /** NAS 内容探针的结论（合成键 → 是否实况）。筛选走这份内存映射，不碰 IO。 */
    val nasVerdicts: Map<String, Boolean> get() = store.nasVerdicts

    /** 落库并返回库里实际的条数（回执用）。 */
    suspend fun recordNasVerdicts(results: Map<String, Boolean>): Int = store.recordNasVerdicts(results)

    suspend fun meta(): MediaFeatureMeta? = store.meta()

    suspend fun scan(
        items: List<com.tabula.v3.data.model.ImageFile>,
        onProgress: (ScanProgress) -> Unit = {}
    ): MediaFeatureScanner.ScanOutcome = scanner.scan(items, onProgress)

    companion object {
        @Volatile
        private var instance: MediaFeatureRepository? = null

        fun get(context: Context): MediaFeatureRepository {
            return instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }
        }

        private fun build(context: Context): MediaFeatureRepository {
            val appContext = context.applicationContext
            val dao = MediaFeatureDatabase.create(appContext).features()
            val store = RoomMediaFeatureStore(dao)
            val probe = MediaStoreDeepProbe(appContext.contentResolver)
            return MediaFeatureRepository(store, MediaFeatureScanner(store, probe))
        }
    }
}

/** 扫描的界面状态。 */
data class FeatureScanUiState(
    val isScanning: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    /** 上一轮扫过多少项。> 0 就说明"扫过了"，哪怕一条都没命中。 */
    val scannedItems: Int = 0,
    /** 命中多少条实况 / 屏幕录制。 */
    val hits: Int = 0,
    /**
     * 一轮扫描完成的序号（r201）。整理范围页的筛选结果靠它重算：
     * 张数没变时 scannedItems 不会变，光拿它当 key，扫完的结果不会回填到已选中的 chip 上。
     */
    val scanVersion: Int = 0,
    /** 池子空 / 暂时扫不了时给界面一句话，别静默不扫也不提示。 */
    val note: String? = null
) {
    val hasData: Boolean get() = scannedItems > 0
    val progress: Float get() = if (total <= 0) 0f else done.toFloat() / total
}
