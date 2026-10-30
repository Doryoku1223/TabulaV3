package com.liangqing.photos.phone

import com.liangqing.photos.sync.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 用户只把部分文件夹备份到 NAS。不收窄手机侧范围的话，没备份过的那一半会永远算作
 * "手机独有"，匹配率被拉低，甚至被当成"NAS 上删过"的来源 —— 这条钉住范围过滤本身。
 */
class PhoneScopeTest {

    private fun row(name: String, path: String, size: Long = 100, video: Boolean = false) = MediaRow(
        uri = "content://media/external/${if (video) "video" else "images"}/media/${name.hashCode()}",
        displayName = name,
        sizeBytes = size,
        relativePath = path,
        mediaType = if (video) MediaType.VIDEO else MediaType.IMAGE,
        isTrashed = false,
        isCloudPlaceholder = false
    )

    private class FakeSource(private val rows: List<MediaRow>) : MediaRowSource {
        override fun query(table: MediaTable): List<MediaRow> =
            rows.filter { (it.mediaType == MediaType.VIDEO) == (table == MediaTable.VIDEOS) }
    }

    private val rows = listOf(
        row("v1.mp4", "TeslaCam/RecentClips/2026-10-08_09-00-00/", video = true),
        row("v2.mp4", "TeslaCam/RecentClips/2026-10-08_09-06-00/", video = true),
        row("a.jpg", "DCIM/Camera/"),
        row("b.jpg", "DCIM/Camera/"),
        row("v.mp4", "DCIM/Camera/", video = true),
        row("w.jpg", "Pictures/WeiXin/"),
        row("x.jpg", "Download/")
    )

    @Test
    fun emptyScopeMeansEverything() {
        val snapshot = PhoneMediaSource(FakeSource(rows)).snapshot()
        assertEquals(7, snapshot.rowsRead)
        assertEquals(7, snapshot.totalEntries)
    }

    @Test
    fun scopeKeepsOnlyTheChosenFolders() {
        val snapshot = PhoneMediaSource(FakeSource(rows)).snapshot(setOf("DCIM/Camera/"))
        assertEquals("只统计 Camera 下的 3 项", 3, snapshot.rowsRead)
        assertEquals(3, snapshot.totalEntries)
    }

    @Test
    fun multipleFoldersAreUnioned() {
        val snapshot = PhoneMediaSource(FakeSource(rows))
            .snapshot(setOf("DCIM/Camera/", "Pictures/WeiXin/"))
        assertEquals(4, snapshot.rowsRead)
    }

    @Test
    fun folderListReportsCountsAndSorts() {
        val folders = PhoneMediaSource(FakeSource(rows)).folders()
        assertEquals(listOf("DCIM/Camera/", "Download/", "Pictures/WeiXin/", "TeslaCam/RecentClips/"), folders.map { it.relativePath })
        assertEquals(3, folders.first().itemCount)
        assertTrue("Camera 里有视频，要在选择页标出来", folders.first().hasVideo)
        assertEquals("两个片段目录必须归并成一条", 2, folders.last().itemCount)
    }

    /** `DCIM/Camera` 与 `DCIM/Camera/` 必须归一成同一个文件夹，否则勾选会"点了没反应"。 */
    @Test
    fun folderPathIsNormalized() {
        assertEquals("DCIM/Camera/", PhoneMediaSource.normalizeFolder("DCIM/Camera"))
        assertEquals("DCIM/Camera/", PhoneMediaSource.normalizeFolder("/DCIM/Camera/"))
        assertEquals("", PhoneMediaSource.normalizeFolder(""))
    }

    @Test
    fun urisForIdentitiesFindsLocalCopies() {
        val source = PhoneMediaSource(FakeSource(rows))
        val snapshot = source.snapshot()
        val someKey = snapshot.entriesByIdentity.keys.first()
        val found = source.urisForIdentities(listOf(someKey))
        assertEquals(1, found.size)
        assertTrue(found[someKey]!!.isNotEmpty())
    }

    /** 范围是前缀匹配：选中父级就等于选中其下所有子目录（归并后的条目靠它生效）。 */
    @Test
    fun scopeMatchesByPrefix() {
        val snapshot = PhoneMediaSource(FakeSource(rows)).snapshot(setOf("TeslaCam/RecentClips/"))
        assertEquals(2, snapshot.rowsRead)
    }

    @Test
    fun deepFoldersAreGroupedIntoTwoLevels() {
        assertEquals("TeslaCam/RecentClips/", PhoneMediaSource.groupKeyOf("TeslaCam/RecentClips/2026-10-08_09-00-00/"))
        assertEquals("DCIM/Camera/", PhoneMediaSource.groupKeyOf("DCIM/Camera/"))
        assertEquals("Download/", PhoneMediaSource.groupKeyOf("Download/"))
    }

    /**
     * 没有 RELATIVE_PATH 的记录不能被列成一个"文件夹"：空串当初缀会匹配整个库，
     * 勾了它看起来像缩小了范围，实际上一条都没排除。
     */
    @Test
    fun rowsWithoutRelativePathDoNotBecomeAFolder() {
        val source = PhoneMediaSource(FakeSource(rows + row("orphan.jpg", "")))
        val folders = source.folders()
        assertTrue("不能出现空路径的条目", folders.none { it.relativePath.isEmpty() })
        assertEquals(4, folders.size)
        assertEquals("这些记录仍然在库里、仍然会参与扫描", 8, source.snapshot().rowsRead)
    }
}
