package com.liangqing.photos.sync

enum class MediaType {
    IMAGE,
    VIDEO
}

data class PhoneEntry(
    val identity: Identity,
    val uri: String,
    val relativePath: String,
    val mediaType: MediaType,
    val isLocalEntity: Boolean,
    val isTrashed: Boolean,
    /** 拍摄时间（毫秒）；取不到就是 null，界面归入"时间未知"。 */
    val dateTakenMillis: Long? = null
)

data class NasEntry(
    val identity: Identity,
    val paths: Set<String>
)
