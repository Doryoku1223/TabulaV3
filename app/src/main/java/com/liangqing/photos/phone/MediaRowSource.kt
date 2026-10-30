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
    val isCloudPlaceholder: Boolean,
    /**
     * 拍摄时间（毫秒）。`DATE_TAKEN` 缺失时退回 `DATE_MODIFIED`；两者都没有就是 null。
     * 只用于"按新旧筛选/排序"，**不参与身份键** —— 同一张照片在两侧的时间戳本来就可能不同。
     */
    val dateTakenMillis: Long? = null
)

interface MediaRowSource {
    /**
     * 故意**不**过滤 `IS_TRASHED`：系统回收站里的条目仍算"存在"，
     * 若在结果里消失就会被差集读成一次删除，进而镜像到 NAS。
     */
    fun query(table: MediaTable): List<MediaRow>
}
