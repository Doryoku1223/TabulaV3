package com.liangqing.photos.index

import com.tabula.v3.data.media.MediaFeatureMeta
import com.tabula.v3.data.media.MediaFeatureRecord
import com.tabula.v3.data.media.MediaFeatureStore
import com.tabula.v3.data.model.MediaFeature
import com.tabula.v3.data.model.MediaFeatureLookup

/**
 * [MediaFeatureStore] 的 Room 实现。
 *
 * 表里只有命中项（实况 / 屏幕录制），所以整表通常只有几十到几百行 ——
 * 启动和每轮扫描后都能整表读进内存，筛选时同步查、不碰 IO。
 */
class RoomMediaFeatureStore(private val dao: MediaFeatureDao) : MediaFeatureStore {

    @Volatile
    private var cache: Map<String, MediaFeature> = emptyMap()

    /** NAS 内容探针的结论。表小（只有真测过的条目），跟本机那份一样整表进内存。 */
    @Volatile
    private var nasCache: Map<String, Boolean> = emptyMap()

    suspend fun reload() {
        cache = dao.all().associate { row ->
            row.uri to MediaFeature(row.isLive, row.isScreenRecording)
        }
        nasCache = dao.nasContentAll().associate { it.key to it.isLive }
    }

    /** NAS 内容探针结论（合成键 → 是否实况）。读走内存，写才落库。 */
    val nasVerdicts: Map<String, Boolean> get() = nasCache

    /**
     * 落库并读回条数。
     *
     * 返回值是**库里实际有多少条**，不是传进来多少条：r196 在模拟器上实测「命中 63 项」
     * 但 `nas_content_feature` 一直 0 行，回执必须能把这种"报了却没存"当场暴露出来。
     */
    suspend fun recordNasVerdicts(results: Map<String, Boolean>): Int {
        if (results.isEmpty()) return dao.nasContentCount()
        val now = System.currentTimeMillis()
        dao.upsertNasContent(results.map { (key, live) ->
            NasContentFeatureRow(key = key, isLive = live, probedAt = now)
        })
        nasCache = nasCache + results
        return dao.nasContentCount()
    }

    /** 库里实际存了多少条探针结论（回执用，不做缓存）。 */
    suspend fun nasVerdictCount(): Int = dao.nasContentCount()

    val lookup: MediaFeatureLookup = MediaFeatureLookup { uri -> cache[uri] }

    override suspend fun replaceAll(records: List<MediaFeatureRecord>) {
        val now = System.currentTimeMillis()
        dao.replaceAll(records.map { it.toRow(now) })
        cache = records.associate { it.uri to MediaFeature(it.isLive, it.isScreenRecording) }
    }

    override suspend fun count(): Int = dao.count()

    override suspend fun meta(): MediaFeatureMeta? = dao.meta()?.let {
        MediaFeatureMeta(scannedAt = it.scannedAt, scannedItems = it.scannedItems, hits = it.hits)
    }

    override suspend fun saveMeta(meta: MediaFeatureMeta) {
        dao.upsertMeta(
            ScanMetaRow(
                scannedAt = meta.scannedAt,
                scannedItems = meta.scannedItems,
                hits = meta.hits
            )
        )
    }

    private fun MediaFeatureRecord.toRow(scannedAt: Long) = MediaFeatureRow(
        uri = uri,
        isLive = isLive,
        isScreenRecording = isScreenRecording,
        scannedAt = scannedAt
    )
}
