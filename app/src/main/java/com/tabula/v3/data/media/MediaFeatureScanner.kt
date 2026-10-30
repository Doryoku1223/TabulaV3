package com.tabula.v3.data.media

import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.MediaFeature
import com.tabula.v3.data.model.MediaSignals
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** 写口。Room 实现见 `RoomMediaFeatureStore`。 */
interface MediaFeatureStore {
    /** 全量替换命中集合。 */
    suspend fun replaceAll(records: List<MediaFeatureRecord>)
    suspend fun count(): Int
    suspend fun meta(): MediaFeatureMeta?
    suspend fun saveMeta(meta: MediaFeatureMeta)
}

data class MediaFeatureRecord(
    val uri: String,
    val isLive: Boolean,
    val isScreenRecording: Boolean
)

/** 上一轮扫描的概况；面板据此显示"扫了多少 / 命中多少"。 */
data class MediaFeatureMeta(
    val scannedAt: Long,
    val scannedItems: Int,
    val hits: Int
)

/**
 * 深探针：读系统列或文件内嵌元数据，回答"这条是不是实况 / 屏幕录制"。
 *
 * 刻意做成接口：单测里给一个假探针就能验证流程与进度，不必拉起 MediaStore。
 */
interface DeepMediaProbe {
    suspend fun probe(image: ImageFile): MediaFeature

    /**
     * 批量版本。默认逐条调 [probe]；真机实现会覆盖它，把整表查询压成一两次游标。
     * 默认实现是为了让测试与假探针只写一个方法。
     */
    suspend fun probeBatch(items: List<ImageFile>): Map<String, MediaFeature> =
        items.associate { it.key to probe(it) }

    /** 一轮扫描开始时调一次：让实现有机会丢掉上一轮的表快照。 */
    fun beginSession() {}
}

data class ScanProgress(val done: Int, val total: Int)

/**
 * 全库深扫。
 *
 * 它**每轮都全量重探**，只把命中项落库：
 * - 探针实测 1.4 秒（2.8 万项，整表两次游标），比"增量记账"更便宜，也不会因为时间戳判断失误漏扫；
 * - 落库只写命中的那几条，零命中的库几乎不碰磁盘 ——
 *   这是把实测 15.6 秒压到 1.5 秒的关键（原来每条媒体写一行，28k 行光写库就 13.9 秒）。
 *
 * 硬要求：**有进度**（2.8 万项不能看起来像卡死）、**可中断**（每批之间检查取消；
 * 中途取消只是这一轮不算数，下一轮重扫即可 —— 落库在最后一次性完成，不存在写坏的半成品）。
 */
class MediaFeatureScanner(
    private val store: MediaFeatureStore,
    private val probe: DeepMediaProbe,
    private val batchSize: Int = 2000
) {

    suspend fun scan(
        items: List<ImageFile>,
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanOutcome {
        val startedAt = System.currentTimeMillis()
        if (items.isEmpty()) {
            store.replaceAll(emptyList())
            store.saveMeta(MediaFeatureMeta(System.currentTimeMillis(), 0, 0))
            return ScanOutcome(scanned = 0, hits = 0, total = 0)
        }

        probe.beginSession()
        onProgress(ScanProgress(0, items.size))

        val hits = ArrayList<MediaFeatureRecord>()
        var done = 0
        for (chunk in items.chunked(batchSize)) {
            coroutineContext.ensureActive()
            val features = probe.probeBatch(chunk)
            chunk.forEach { item ->
                val feature = features[item.key] ?: return@forEach
                if (feature.isLive == true || feature.isScreenRecording == true) {
                    hits += MediaFeatureRecord(
                        uri = item.key,
                        isLive = feature.isLive == true,
                        isScreenRecording = feature.isScreenRecording == true
                    )
                }
            }
            done += chunk.size
            onProgress(ScanProgress(done, items.size))
        }

        store.replaceAll(hits)
        store.saveMeta(MediaFeatureMeta(System.currentTimeMillis(), items.size, hits.size))
        android.util.Log.d(
            "MediaFeatureScanner",
            "scan done in ${System.currentTimeMillis() - startedAt}ms (items=${items.size} hits=${hits.size})"
        )
        return ScanOutcome(scanned = items.size, hits = hits.size, total = items.size)
    }

    data class ScanOutcome(val scanned: Int, val hits: Int, val total: Int)
}

/**
 * 查询时就能定的那部分结论（路径/文件名提示）。
 *
 * 只做"命中即真"：路径里没有提示词不代表不是，那种情况交给探针。
 */
object CheapFeatureHints {

    /**
     * 实况/动态照片的**主**信号。
     *
     * 实测（Android 13/API 36）：照片表上 `burst_id` / `photo_burst_ids` 都不是合法列，
     * 查询会直接报 `Invalid column` —— 即系统压根没把"这是动态照片"暴露成一列。
     * 能可靠拿到的只有媒体自己的命名与所在目录：
     * - `MVIMG_*` 是 Google 相机动态照片的固定前缀（motion video image）；
     * - 部分厂商放在 `MotionPhotos/` 目录里。
     */
    private val LIVE_HINTS = listOf(
        "mvimg_", "motionphoto", "motion_photos", "motion-photos", "livephoto", "live_photo"
    )
    private val SCREEN_RECORDING_HINTS = listOf(
        "screenrecord", "screen_record", "screen-recording", "screen_recording", "screencap", "屏幕录制", "录屏"
    )

    fun isLive(signals: MediaSignals): Boolean = hits(signals, LIVE_HINTS)

    fun isScreenRecording(signals: MediaSignals): Boolean = hits(signals, SCREEN_RECORDING_HINTS)

    private fun hits(signals: MediaSignals, hints: List<String>): Boolean {
        val haystack = (signals.relativePath + "/" + signals.displayName).lowercase()
        return hints.any { haystack.contains(it) }
    }
}
