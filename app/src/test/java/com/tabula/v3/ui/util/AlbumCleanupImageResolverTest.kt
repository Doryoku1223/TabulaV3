package com.tabula.v3.ui.util

import android.net.Uri
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 图集取图：**必须按完整相对路径认人**。
 *
 * 之前只比最后一级目录名，`TeslaCam/SavedClips` 与 `TeslaCamBig/SavedClips` 会被当成同一个相册 ——
 * 模拟器上实测"两个各 1 张的文件夹"合起来分析出 62 张，整理范围直接翻车。
 */
@RunWith(RobolectricTestRunner::class)
class AlbumCleanupImageResolverTest {

    private fun image(id: Long, path: String) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "$id.jpg",
        dateModified = 0L,
        size = 1L,
        width = 1,
        height = 1,
        bucketDisplayName = path.trimEnd('/').substringAfterLast('/'),
        relativePath = path
    )

    private fun album(path: String) = Album(id = "a", name = "x", systemAlbumPath = path)

    @Test
    fun sameNamedFoldersUnderDifferentParentsStaySeparate() {
        val pool = listOf(
            image(1, "TeslaCam/SavedClips/"),
            image(2, "TeslaCamBig/SavedClips/"),
            image(3, "TeslaCamBig2/SavedClips/")
        )
        val picked = resolveAlbumCleanupImages(album("TeslaCamBig/SavedClips"), pool)
        assertEquals("只能取到 TeslaCamBig 下的那一张", listOf(2L), picked.map { it.id })
    }

    @Test
    fun trailingSlashAndMissingSlashMeanTheSameFolder() {
        val pool = listOf(image(1, "DCIM/Camera/"))
        assertEquals(1, resolveAlbumCleanupImages(album("DCIM/Camera"), pool).size)
        assertEquals(1, resolveAlbumCleanupImages(album("/DCIM/Camera/"), pool).size)
    }

    @Test
    fun fallsBackToBucketNameOnlyWhenTheRowHasNoPath() {
        val pool = listOf(
            image(1, "DCIM/Camera/"),
            // 没有 RELATIVE_PATH 的旧行：只能按名字猜，仍要能取到
            image(2, "").copy(bucketDisplayName = "Camera")
        )
        val picked = resolveAlbumCleanupImages(album("DCIM/Camera"), pool)
        assertEquals(setOf(1L, 2L), picked.map { it.id }.toSet())
    }

    @Test
    fun albumWithoutPathYieldsNothing() {
        assertEquals(0, resolveAlbumCleanupImages(album(""), listOf(image(1, "DCIM/Camera/"))).size)
        assertEquals(
            0,
            resolveAlbumCleanupImages(Album(id = "a", name = "x", systemAlbumPath = null), listOf(image(1, "DCIM/Camera/"))).size
        )
    }

    /** 老用例：没有 RELATIVE_PATH 的行按 bucket 名也能取到，别被"按完整路径"改坏。 */
    @Test
    fun resolvesByBucketWhenRowsCarryNoPath() {
        val match = image(1, "").copy(bucketDisplayName = "Trip")
        val other = image(2, "").copy(bucketDisplayName = "Other")
        assertEquals(listOf(match), resolveAlbumCleanupImages(album("Pictures/Tabula/Trip"), listOf(match, other)))
    }
}
