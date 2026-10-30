package com.liangqing.photos.sync

data class ScanRun(
    val id: Long,
    val complete: Boolean,
    val failedPaths: List<String> = emptyList()
)
