package com.tabula.v3.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 媒体库的「代数」—— 用来判断 App 开着的时候相册有没有变过。
 *
 * 为什么需要它（r925，P1-9）：`MainActivity.allImages` 只在「权限变化 / 显式刷新 /
 * ON_RESUME 且列表为空」三条路上重载。用户拍完照回到 App 时列表非空 ⇒ 不重载 ⇒
 * **新照片在图库和搜索里都看不到，要杀进程重开**（r924 查 OCR 时顺带撞出来的）。
 *
 * 只取 `MAX(_id)` 而不是全表 COUNT：
 * - MediaStore 的 `_id` 单调递增，新增照片必然让最大值变大；
 * - 一条 `LIMIT 1 + ORDER BY _id DESC` 走索引，毫秒级；全表 COUNT 在 2.7 万张上要百余毫秒。
 *
 * **已知边界**：只覆盖「新增」。在系统相册里**删除**照片不会改变 `MAX(_id)`，
 * 回到 App 可能还留着已删的那几张（下拉刷新/重启可恢复）。删除路径要另找信号，
 * 不做进这里是为了保住这条检查的「零成本」。
 */
data class MediaLibraryStamp(val maxImageId: Long)

object MediaLibraryRefresh {

    /**
     * 上一次的代数与当前不同 ⇒ 该重载。
     *
     * 首次（[previous] 为 null）**不算变化** —— 启动时本来就会加载一次，
     * 这里再踢一脚只会把首屏多刷一遍。
     */
    fun shouldReload(previous: MediaLibraryStamp?, current: MediaLibraryStamp?): Boolean =
        previous != null && current != null && previous != current

    /**
     * 读当前的代数。查询失败返回 null（调用方保持旧值，宁可少刷也不要把一次 IO 失败
     * 变成"每次 resume 都全量重载"）。
     */
    suspend fun read(context: Context): MediaLibraryStamp? = withContext(Dispatchers.IO) {
        runCatching {
            val args = Bundle().apply {
                putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
                putStringArray(
                    ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(MediaStore.Images.Media._ID)
                )
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                )
            }
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                args,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) MediaLibraryStamp(cursor.getLong(0)) else MediaLibraryStamp(0L)
            }
        }.getOrNull()
    }

    /** 测试与调试用：直接给一个 URI 读（默认就是外部图片表）。 */
    internal suspend fun readFrom(resolver: ContentResolver, uri: Uri): MediaLibraryStamp? =
        withContext(Dispatchers.IO) {
            runCatching {
                val args = Bundle().apply {
                    putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
                    putStringArray(
                        ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Images.Media._ID)
                    )
                    putInt(
                        ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                    )
                }
                resolver.query(uri, arrayOf(MediaStore.Images.Media._ID), args, null)?.use { cursor ->
                    if (cursor.moveToFirst()) MediaLibraryStamp(cursor.getLong(0)) else MediaLibraryStamp(0L)
                }
            }.getOrNull()
        }
}
