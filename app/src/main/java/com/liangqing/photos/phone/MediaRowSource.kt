package com.liangqing.photos.phone

import com.liangqing.photos.sync.MediaType

enum class MediaTable {
    IMAGES,
    VIDEOS
}

data class MediaRow(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long?,
    val relativePath: String,
    val mediaType: MediaType,
    val isTrashed: Boolean,
    val isCloudPlaceholder: Boolean
)

interface MediaRowSource {
    /**
     * 故意**不**过滤 `IS_TRASHED`：系统回收站里的条目仍算"存在"，
     * 若在结果里消失就会被差集读成一次删除，进而镜像到 NAS。
     */
    fun query(table: MediaTable): List<MediaRow>
}
