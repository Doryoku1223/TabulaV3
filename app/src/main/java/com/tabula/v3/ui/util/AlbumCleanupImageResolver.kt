package com.tabula.v3.ui.util

import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile

fun resolveAlbumCleanupImages(album: Album, allImagesForCleanup: List<ImageFile>): List<ImageFile> {
    val albumPath = album.systemAlbumPath?.trim('/') ?: return emptyList()
    if (albumPath.isBlank()) return emptyList()
    val bucketName = albumPath.substringAfterLast('/')
    return allImagesForCleanup.filter { image ->
        // 优先比完整相对路径：不同上级目录下的同名文件夹必须分开，
        // 否则"勾一个文件夹却把同名的另一个也整理了"。
        val path = image.relativePath.trim('/')
        if (path.isNotEmpty()) path == albumPath else image.bucketDisplayName == bucketName
    }
}
