package com.tabula.v3.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 视频卡片的封面帧。
 *
 * 只在"这一张是顶牌"时才取，且按 URI 缓存 —— 滑动列表来回经过同一张视频时，不该每次都重新解码。
 * 取不到帧返回 null，由界面退回占位图，绝不抛出去。
 *
 * **缓存必须按字节计量，帧必须降采样**：`frameAtTime` 返回的是**原始分辨率**的帧，
 * 4K 一帧就是 3840×2160×4 ≈ 33 MB；旧实现用 `LruCache<String, Bitmap>(12)`（按条数）
 * 意味着最多十二帧 ≈ 400 MB —— 真机上堆上限只有 256 MB，翻几张 4K 视频就被打穿，
 * 而崩溃会发生在最不相关的地方（实测栈里是无障碍遍历时的 80 字节分配失败）。
 */
object VideoPoster {

    /** 卡片最大显示尺寸；再大的帧只是浪费内存。 */
    private const val TARGET_WIDTH = 1080
    private const val TARGET_HEIGHT = 1440

    /** 缓存上限：堆的 1/8，且不超过 32 MB。 */
    private val maxCacheBytes: Int by lazy { cacheBudgetBytes(Runtime.getRuntime().maxMemory()).toInt() }

    /** 缓存预算：堆的 1/8，且不超过 32 MB。单测直接钉这个函数。 */
    internal fun cacheBudgetBytes(maxHeapBytes: Long): Long =
        minOf(maxHeapBytes / 8, 32L * 1024 * 1024)

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun peek(uri: Uri): Bitmap? = cache.get(uri.toString())

    suspend fun load(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val key = uri.toString()
        cache.get(key)?.let { return@withContext it }
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val frame = scaledFrame(retriever) ?: return@withContext null
            cache.put(key, frame)
            frame
        } catch (t: Throwable) {
            // 包括 OutOfMemoryError：取不到帧只影响这一张卡，不能连带整页。
            null
        } finally {
            try {
                retriever.release()
            } catch (t: Throwable) {
                // release 在个别机型上抛 IOException，与取帧结果无关。
            }
        }
    }

    /** 27 起有 `getScaledFrameAtTime`（直接解到目标尺寸）；更老的系统解完再缩放。 */
    private fun scaledFrame(retriever: MediaMetadataRetriever): Bitmap? {
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            runCatching {
                retriever.getScaledFrameAtTime(
                    -1,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TARGET_WIDTH,
                    TARGET_HEIGHT
                )
            }.getOrNull()?.let { return it }
        }
        val full = retriever.frameAtTime ?: return null
        if (full.width <= TARGET_WIDTH && full.height <= TARGET_HEIGHT) return full
        val scale = minOf(
            TARGET_WIDTH.toFloat() / full.width,
            TARGET_HEIGHT.toFloat() / full.height
        )
        val width = (full.width * scale).toInt().coerceAtLeast(1)
        val height = (full.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(full, width, height, true)
        if (scaled !== full) full.recycle()
        return scaled
    }

    /** 时长（毫秒）；取不到返回 null，卡片就不显示时长而不是显示 0:00。 */
    suspend fun durationMillis(context: Context, uri: Uri): Long? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (t: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (t: Throwable) {
                // 同上
            }
        }
    }

    fun formatDuration(millis: Long?): String? {
        millis ?: return null
        val total = millis / 1000
        val minutes = total / 60
        val seconds = total % 60
        return "%d:%02d".format(minutes, seconds)
    }
}
