package com.tabula.v3.data.repository

import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.LocalImageRepository.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 图集里照片与视频混排的两条纯规则：瓦片上的「N 张」怎么算、两张表的结果怎么并成一列。
 *
 * 之所以单独抽出来测：r193 把混排做成了「池子和渲染改了、取条目的那条查询没改」，
 * 于是外面写 2 张、点进去还是 2 张照片，查看器翻不到视频。计数与条目必须同源，
 * 这两条规则各写一遍就会各错一遍。
 */
@RunWith(RobolectricTestRunner::class)
class BucketMediaTest {

    private fun media(
        id: Long,
        video: Boolean,
        name: String,
        at: Long,
        bytes: Long = 1000L,
        bucket: String? = "Camera",
        path: String = "DCIM/Camera/"
    ) = ImageFile(
        id = id,
        uri = Uri.parse(
            if (video) "content://media/external/video/media/$id"
            else "content://media/external/images/media/$id"
        ),
        displayName = name,
        dateModified = at,
        size = bytes,
        width = 1920,
        height = 1080,
        bucketDisplayName = bucket,
        isVideo = video,
        relativePath = path
    )

    private fun bucket(name: String, count: Int, cover: Long?) =
        LocalImageRepository.SystemBucket(name = name, imageCount = count, coverImageId = cover)

    // ===== 计数 =====

    @Test
    fun videoRowsAddToTheAlbumsThatAlreadyAppear() {
        val buckets = listOf(bucket("Camera", 2, 7L), bucket("Pictures", 1, 9L))
        val merged = BucketMedia.withVideoCounts(buckets, listOf("Camera", "Camera", "Pictures"))
        assertEquals(4, merged.first { it.name == "Camera" }.imageCount)
        assertEquals(2, merged.first { it.name == "Pictures" }.imageCount)
    }

    /** 纯视频的文件夹不因为补计数就冒成新图集：图集列表的成员规则和混排前一致。 */
    @Test
    fun videoOnlyFoldersDoNotBecomeAlbums() {
        val buckets = listOf(bucket("Camera", 2, 7L))
        val merged = BucketMedia.withVideoCounts(buckets, listOf("Movies", "Movies", "Camera"))
        assertEquals(listOf("Camera"), merged.map { it.name })
        assertEquals(3, merged.first().imageCount)
    }

    @Test
    fun coverAndPathStayThePhotoOnes() {
        val merged = BucketMedia.withVideoCounts(listOf(bucket("Camera", 1, 7L)), listOf("Camera"))
        assertEquals(7L, merged.first().coverImageId)
        assertEquals(2, merged.first().imageCount)
    }

    @Test
    fun noVideosLeavesTheListUntouched() {
        val buckets = listOf(bucket("Camera", 1, 7L))
        assertTrue(BucketMedia.withVideoCounts(buckets, emptyList()) === buckets)
    }

    // ===== 图集名解析（bucket_display_name 为 NULL） =====

    /**
     * `BUCKET_DISPLAY_NAME` 为 NULL 而路径在某个相册文件夹里：名字退回路径末段。
     * 以前两个补张数的地方各自 `filterNotNull()` 把这类行丢掉 —— 瓦片少一张、点进去也没有。
     */
    @Test
    fun nullBucketFallsBackToTheFolderName() {
        assertEquals("Camera", BucketMedia.bucketNameOf(null, "DCIM/Camera/"))
        assertEquals("Camera", BucketMedia.bucketNameOf(null, "DCIM/Camera"))
        assertEquals("Camera", BucketMedia.bucketNameOf("   ", "DCIM/Camera/"))
        assertEquals("Camera", BucketMedia.bucketNameOf("Camera", "/"))
    }

    /** 根目录没有图集可言：仍给 null，探针文件不能凭空冒出一个相册。 */
    @Test
    fun rootPathWithNullBucketStaysUnassigned() {
        assertNull(BucketMedia.bucketNameOf(null, "/"))
        assertNull(BucketMedia.bucketNameOf(null, ""))
        assertNull(BucketMedia.bucketNameOf(null, null))
    }

    /** 补张数必须用同一条解析规则，否则「瓦片 N 张」和「点进去张」又各数各的。 */
    @Test
    fun nullBucketVideosStillCountIntoTheirFolder() {
        val buckets = listOf(bucket("Camera", 29, 7L), bucket("Download", 1, 9L))
        val videos = listOf(
            media(1, true, "a.mp4", 10L),
            media(2, true, "b.mp4", 11L, bucket = null, path = "Download/")
        )
        val merged = BucketMedia.withVideoCounts(buckets, BucketMedia.bucketNamesOf(videos))
        assertEquals(30, merged.first { it.name == "Camera" }.imageCount)
        assertEquals(2, merged.first { it.name == "Download" }.imageCount)
    }

    // ===== 并列 =====

    /** 两张表同号是必然（照片 id=42 / 视频 id=42），并列时两条都得留下。 */
    @Test
    fun sameNumberedPhotoAndVideoBothSurvive() {
        val photos = listOf(media(42, video = false, "a.jpg", 10L))
        val videos = listOf(media(42, video = true, "b.mp4", 20L))
        val merged = BucketMedia.mergeOrdered(photos, videos, SortOrder.DATE_MODIFIED_DESC)
        assertEquals(listOf("b.mp4", "a.jpg"), merged.map { it.displayName })
        assertEquals(2, merged.map { it.key }.distinct().size)
    }

    @Test
    fun newestFirstAcrossBothTables() {
        val photos = listOf(media(1, false, "old.jpg", 1_000L), media(2, false, "new.jpg", 3_000L))
        val videos = listOf(media(3, true, "mid.mp4", 2_000L))
        val merged = BucketMedia.mergeOrdered(photos, videos, SortOrder.DATE_MODIFIED_DESC)
        assertEquals(listOf("new.jpg", "mid.mp4", "old.jpg"), merged.map { it.displayName })
    }

    @Test
    fun oldestFirstAndSizeOrders() {
        val photos = listOf(media(1, false, "big.jpg", 1L, bytes = 900L))
        val videos = listOf(media(2, true, "small.mp4", 2L, bytes = 100L))
        assertEquals(
            listOf("big.jpg", "small.mp4"),
            BucketMedia.mergeOrdered(photos, videos, SortOrder.DATE_MODIFIED_ASC).map { it.displayName }
        )
        assertEquals(
            listOf("big.jpg", "small.mp4"),
            BucketMedia.mergeOrdered(photos, videos, SortOrder.SIZE_DESC).map { it.displayName }
        )
        assertEquals(
            listOf("small.mp4", "big.jpg"),
            BucketMedia.mergeOrdered(photos, videos, SortOrder.SIZE_ASC).map { it.displayName }
        )
    }

    @Test
    fun nameOrderIgnoresCaseLikeMediaStoreDoes() {
        val photos = listOf(media(1, false, "b.jpg", 1L))
        val videos = listOf(media(2, true, "A.mp4", 2L))
        assertEquals(
            listOf("A.mp4", "b.jpg"),
            BucketMedia.mergeOrdered(photos, videos, SortOrder.NAME_ASC).map { it.displayName }
        )
    }

    /** 同值时照片在前：稳定归并，不让视频插到同一时刻的照片前面。 */
    @Test
    fun tiesKeepPhotosFirst() {
        val photos = listOf(media(1, false, "p1.jpg", 5L), media(2, false, "p2.jpg", 5L))
        val videos = listOf(media(3, true, "v1.mp4", 5L))
        assertEquals(
            listOf("p1.jpg", "p2.jpg", "v1.mp4"),
            BucketMedia.mergeOrdered(photos, videos, SortOrder.DATE_MODIFIED_DESC).map { it.displayName }
        )
    }

    @Test
    fun photoOnlyAlbumIsPassedThroughUnchanged() {
        val photos = listOf(media(1, false, "p.jpg", 5L))
        assertTrue(BucketMedia.mergeOrdered(photos, emptyList(), SortOrder.DATE_MODIFIED_DESC) === photos)
    }
}
