package com.tabula.v3.ui.screens

import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r556：全库搜索排序。
 *
 * 钉死两件事（都是用户拍板的）：
 * ① 照片文字命中排在文件名命中前面（否则搜 `IMG` 会被一万多张 `IMG_` 文件名埋掉）；
 * ② 组序也跟着文字命中走，组内按时间倒序。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhotoSearchRankingTest {

    private fun image(
        id: Long,
        name: String,
        album: String = "Camera",
        time: Long = 1_000L
    ) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = name,
        dateModified = time,
        size = 100L,
        width = 10,
        height = 10,
        bucketDisplayName = album,
        relativePath = "DCIM/$album/",
        dateTaken = time
    )

    @Test
    fun bothTextHitsKeepTimeOrderWithinTheirTier() {
        val newer = image(1, "IMG_20261116_1.jpg", time = 9_000L)
        val older = image(2, "票据_扫描件.jpg", time = 1_000L)
        val hitKeys = setOf(older.key, newer.key)

        // 两张都是文字命中 ⇒ 同一档，按时间倒序（不能因为都命中就乱序）
        assertEquals(
            listOf("IMG_20261116_1.jpg", "票据_扫描件.jpg"),
            PhotoSearchRanking.rank(listOf(older, newer), "IMG", hitKeys).map { it.displayName }
        )
    }

    @Test
    fun textHitBeatsNewerFileNameHit() {
        val oldText = image(1, "合同.jpg", album = "Document", time = 1_000L)
        val newByName = image(2, "IMG_2026.jpg", album = "Camera", time = 9_000L)

        // 两张都进结果：一张文字命中（更旧）、一张文件名命中（更新）
        val ranked = PhotoSearchRanking.rank(
            listOf(newByName, oldText),
            "IMG",
            setOf(oldText.key)
        )
        // oldText 不含 IMG，所以它靠 hitKeys 进；newByName 靠文件名进。文字命中必须排第一。
        assertEquals(listOf("合同.jpg", "IMG_2026.jpg"), ranked.map { it.displayName })
    }

    @Test
    fun groupsFollowTextHitsThenRecency() {
        val textHit = image(1, "发票.jpg", album = "Document", time = 1_000L)
        val newerFileName = image(2, "IMG_9.jpg", album = "Camera", time = 9_000L)
        val otherFile = image(3, "IMG_8.jpg", album = "Camera", time = 8_000L)

        val ranked = PhotoSearchRanking.rank(
            listOf(newerFileName, otherFile, textHit),
            "IMG",
            setOf(textHit.key)
        )
        val groups = PhotoSearchRanking.groupByAlbum(ranked, setOf(textHit.key))

        // Document 只有一张但从文字命中来，必须排在 Camera 前面
        assertEquals(listOf("Document", "Camera"), groups.map { it.first })
        // Camera 组内按时间倒序
        assertEquals(listOf("IMG_9.jpg", "IMG_8.jpg"), groups[1].second.map { it.displayName })
    }

    @Test
    fun videosNeverAppear() {
        val photo = image(1, "IMG_1.jpg")
        val video = image(2, "IMG_VID.mp4").copy(isVideo = true)
        val ranked = PhotoSearchRanking.rank(listOf(photo, video), "IMG", emptySet())
        assertEquals(listOf("IMG_1.jpg"), ranked.map { it.displayName })
    }

    @Test
    fun blankQueryReturnsNothing() {
        val photo = image(1, "IMG_1.jpg")
        assertEquals(emptyList<ImageFile>(), PhotoSearchRanking.rank(listOf(photo), "   ", emptySet()))
    }
}
