// task: viewer-split
package com.tabula.v3.ui.components

import android.content.Context
import com.tabula.v3.data.repository.MediaInfoReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * task: viewer-split —— 查看器里两条「与手势 / 渲染无关」的数据加载，从
 * `SwipeableViewerOverlay.kt` 原样搬出来。
 *
 * 为什么是这两条：它们是**纯读写**（MediaStore / 远端文件头 / Room OCR 索引），
 * 不持有任何 Compose 状态、不碰 `pointerInput` / `graphicsLayer`，搬移对观感零影响；
 * 留在 2073 行的查看器里则把「手势实现」和「文件头解析」搅在同一屏。
 *
 * 语义与搬移前逐字一致：
 * - 远端条目：视频读文件头快照、图片只拉文件头解析 EXIF —— **都不为面板整段下载**。
 * - 带 `localUri` 的远端条目（手机独有等）：直接读 MediaStore 原数据，不走网络。
 * - 本机行：读 MediaStore 原数据（`readImage`）。
 * - 两者都按 `MediaInfoReader.placeNameIfEnabled` 的开关决定是否附地名。
 */
internal object ViewerContentLoaders {

    /**
     * 当前条目的媒体信息。`item` 为 null 或两条支路都不命中时返回 null（面板不渲染）。
     *
     * 调用方在 `LaunchedEffect(currentKey)` 里把结果写回 `info`——状态仍归查看器持有，
     * 这里只负责「拿到事实」。
     */
    suspend fun mediaInfo(context: Context, item: ViewerItem?): MediaInfo? {
        val remote = item?.entryOrNull
        if (remote != null) {
            val facts = remote.facts ?: FileFacts(name = remote.displayName)
            if (remote.localUri != null) {
                // 本机条目：直接读 MediaStore 的原数据，不用网络。
                return if (remote.isViewerVideo()) {
                    val (snapshot, merged) = MediaInfoReader.readVideo(context, remote.localUri, facts)
                    val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                    MediaInfoBuilders.video(
                        snapshot, merged,
                        placeName = place,
                        placeDisabled = MediaInfoReader.placeNameDisabled(context)
                    )
                } else {
                    val (snapshot, merged) = MediaInfoReader.readImage(context, remote.localUri, facts)
                    val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                    MediaInfoBuilders.image(
                        snapshot, merged,
                        placeName = place,
                        placeDisabled = MediaInfoReader.placeNameDisabled(context)
                    )
                }
            }
            return if (remote.isViewerVideo()) {
                val snapshot = MediaInfoReader.readRemoteVideo(remote.url, remote.authHeader ?: "", facts)
                val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                MediaInfoBuilders.video(
                    snapshot, facts,
                    placeName = place,
                    placeDisabled = MediaInfoReader.placeNameDisabled(context)
                )
            } else {
                val snapshot = MediaInfoReader.readRemoteImage(remote.url, remote.authHeader ?: "")
                val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                MediaInfoBuilders.image(
                    snapshot, facts,
                    placeName = place,
                    placeDisabled = MediaInfoReader.placeNameDisabled(context)
                )
            }
        }

        val image = item?.imageOrNull ?: return null
        val facts = FileFacts(
            name = image.displayName,
            sizeBytes = image.size,
            modifiedMillis = image.dateModified,
            mime = image.mimeType,
            folder = image.relativePath.ifBlank { image.bucketDisplayName },
            takenMillis = image.dateTaken
        )
        val (snapshot, merged) = MediaInfoReader.readImage(context, image.uri, facts)
        val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
        return MediaInfoBuilders.image(
            snapshot, merged,
            placeName = place,
            placeDisabled = MediaInfoReader.placeNameDisabled(context)
        )
    }

    /**
     * 当前本机图的 OCR 文字（截图/照片里有什么字）。远端条目没有本地索引 ⇒ 调用方传 key = null。
     *
     * Room 查询走 IO；查询失败按「没有文字」处理（`getOrNull`），与搬移前一致。
     */
    suspend fun ocrText(context: Context, key: String?): String? {
        if (key == null) return null
        return runCatching {
            withContext(Dispatchers.IO) {
                com.liangqing.photos.ocr.OcrIndexRepository.of(context).textOf(key)
            }
        }.getOrNull()
    }
}
