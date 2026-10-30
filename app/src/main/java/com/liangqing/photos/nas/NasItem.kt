package com.liangqing.photos.nas

data class NasItem(
    val path: NasPath,
    val displayName: String,
    val sizeBytes: Long?,
    val isCollection: Boolean,
    val lastModified: String?
)

sealed interface DirListing {

    data class Found(val entries: List<NasItem>) : DirListing

    data object NotFound : DirListing

    data class Failed(val attempts: Int, val lastError: String) : DirListing
}

sealed interface NasOutcome {

    data object Success : NasOutcome

    data class Failed(val attempts: Int, val lastError: String) : NasOutcome
}
