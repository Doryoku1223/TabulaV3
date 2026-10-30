package com.tabula.v3.data.media

import android.content.ContentResolver
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.MediaFeature
import com.tabula.v3.data.model.toMediaSignals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 判定规则单独拆出来：这两条是整段探针里唯一会出错的部分，
 * 把它们做成纯函数就能在没有 MediaStore 的单测里钉住行为。
 */
object DeepProbeRules {

    /**
     * 实况/动态照片在系统里表现为"这条照片挂着连拍 ID"。
     *
     * 两个列都要看：`BURST_ID` 是 30 起的单值列，`PHOTO_BURST_IDS` 是 34 起的多值列。
     * 拿不到任何列（更老的系统、或该行查不到）时返回 null = 不知道，不能返回 false ——
     * 否则筛选「实况」会把整个未扫的库判成"没有实况"。
     */
    fun liveFromBurstIds(burstId: String?, photoBurstIds: String?): Boolean? {
        if (burstId == null && photoBurstIds == null) return null
        return burstId?.isNotBlank() == true || photoBurstIds?.isNotBlank() == true
    }

    /** 屏幕录制没有系统列，只能认归属应用；认不出来时同样返回 null 而不是猜。 */
    fun screenRecordingFromOwner(ownerPackage: String?): Boolean? {
        val owner = ownerPackage?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        return SCREEN_RECORDING_OWNERS.any { owner.contains(it) } ||
            (owner.contains("screen") && (owner.contains("record") || owner.contains("capture")))
    }

    private val SCREEN_RECORDING_OWNERS = listOf(
        "screenrecorder", "screen_recorder", "screenrecord", "screenshot", "recorder"
    )
}

/**
 * 真机探针：读 MediaStore 的行内列，回答"是不是实况 / 是不是屏幕录制"。
 *
 * **必须走批量**：一条媒体一次 query 在 2.8 万项的库上要跑八分钟（每次约 17ms），
 * 批量版把整张表两次游标读完（照片一次、视频一次），把 2.8 万次跨进程查询压成 2 次。
 */
class MediaStoreDeepProbe(
    private val resolver: ContentResolver,
    private val sdkInt: Int = Build.VERSION.SDK_INT
) : DeepMediaProbe {

    override suspend fun probe(image: ImageFile): MediaFeature =
        probeBatch(listOf(image))[image.key] ?: MediaFeature.UNKNOWN

    override suspend fun probeBatch(items: List<ImageFile>): Map<String, MediaFeature> =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext emptyMap()

            val liveByPhotoId = if (sdkInt >= Build.VERSION_CODES.R) burstIndex() else emptyMap()
            val ownerByVideoId = ownerIndex()

            items.associate { image ->
                val hints = image.toMediaSignals()
                val feature = if (image.isVideo) {
                    if (CheapFeatureHints.isScreenRecording(hints)) {
                        MediaFeature(isLive = false, isScreenRecording = true)
                    } else {
                        MediaFeature(
                            isLive = false,
                            isScreenRecording = DeepProbeRules.screenRecordingFromOwner(ownerByVideoId[image.id])
                        )
                    }
                } else {
                    if (CheapFeatureHints.isLive(hints)) {
                        MediaFeature(isLive = true, isScreenRecording = false)
                    } else {
                        MediaFeature(
                            isLive = DeepProbeRules.liveFromBurstIds(
                                burstId = liveByPhotoId[image.id],
                                photoBurstIds = liveByPhotoId[image.id]
                            ),
                            isScreenRecording = false
                        )
                    }
                }
                image.key to feature
            }
        }

    private var sessionBurstIndex: Map<Long, String?>? = null
    private var sessionOwnerIndex: Map<Long, String>? = null

    override fun beginSession() {
        sessionBurstIndex = null
        sessionOwnerIndex = null
    }

    private fun burstIndex(): Map<Long, String?> = sessionBurstIndex ?: buildBurstIndex().also { sessionBurstIndex = it }

    private fun ownerIndex(): Map<Long, String> = sessionOwnerIndex ?: buildOwnerIndex().also { sessionOwnerIndex = it }

    /**
     * 照片表扫一遍：id -> 连拍 ID（两列合成一个值，判定时只要"有没有"）。
     *
     * **必须逐级降级**：整条 projection 里只要有一列不存在，`query` 会整体抛
     * `no such column` —— 早期版本把它整个吞进 `runCatching`，结果 0 行、所有照片都被判成
     * "不知道"，而日志里只有一句 `burstIndex built: 0 rows`，看起来还像成功。
     */
    private fun buildBurstIndex(): Map<Long, String?> {
        val startedAt = System.currentTimeMillis()
        val attempts = buildList {
            if (sdkInt >= 34) add(listOf(MediaStore.Images.Media._ID, COLUMN_BURST_ID, COLUMN_PHOTO_BURST_IDS))
            add(listOf(MediaStore.Images.Media._ID, COLUMN_BURST_ID))
        }
        for (columns in attempts) {
            try {
                val result = readBurstIndex(columns)
                android.util.Log.d(
                    "MediaStoreDeepProbe",
                    "burstIndex built: ${result.size} rows in ${System.currentTimeMillis() - startedAt}ms " +
                        "columns=${columns.drop(1)}"
                )
                return result
            } catch (e: Exception) {
                android.util.Log.w("MediaStoreDeepProbe", "burst index query failed for ${columns.drop(1)}: ${e.message}")
            }
        }
        android.util.Log.w(
            "MediaStoreDeepProbe",
            "no burst column available; live photos fall back to name/path hints (MVIMG_ etc.)"
        )
        return emptyMap()
    }

    private fun readBurstIndex(columns: List<String>): Map<Long, String?> {
        val result = HashMap<Long, String?>()
        resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            columns.toTypedArray(),
            null, null, null
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val burstIndex = cursor.getColumnIndex(COLUMN_BURST_ID)
            val burstIdsIndex = cursor.getColumnIndex(COLUMN_PHOTO_BURST_IDS)
            while (cursor.moveToNext()) {
                val burst = burstIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }
                val burstIds = burstIdsIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }
                // 空串是"查到了这一行、确实没有连拍 ID"（= 不是实况）；
                // 表里查无此行才是 null（= 不知道）。两者绝不能混。
                result[cursor.getLong(idIndex)] =
                    burst?.takeIf { it.isNotBlank() } ?: burstIds?.takeIf { it.isNotBlank() } ?: ""
            }
        }
        return result
    }

    private fun buildOwnerIndex(): Map<Long, String> {
        val startedAt = System.currentTimeMillis()
        val result = HashMap<Long, String>()
        try {
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.OWNER_PACKAGE_NAME),
                null, null, null
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val ownerIndex = cursor.getColumnIndex(MediaStore.Video.Media.OWNER_PACKAGE_NAME)
                if (ownerIndex < 0) return result
                while (cursor.moveToNext()) {
                    if (cursor.isNull(ownerIndex)) continue
                    result[cursor.getLong(idIndex)] = cursor.getString(ownerIndex)
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("MediaStoreDeepProbe", "owner index query failed: ${e.message}")
        }
        android.util.Log.d("MediaStoreDeepProbe", "ownerIndex built: ${result.size} rows in ${System.currentTimeMillis() - startedAt}ms")
        return result
    }

    private companion object {
        /** 30 起存在，但常量没进公开 SDK —— 用列名读，读不到就是 null（= 不知道）。 */
        const val COLUMN_BURST_ID = "burst_id"
        const val COLUMN_PHOTO_BURST_IDS = "photo_burst_ids"
    }
}
