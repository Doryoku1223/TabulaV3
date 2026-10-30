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
    val isTrashed: Boolean
)

data class NasEntry(
    val identity: Identity,
    val paths: Set<String>
)
