package com.tabula.v3.data.repository

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 照片与视频在 MediaStore 里是两张表，`_ID` 各自自增 —— **id=42 的照片和 id=42 的视频会同时存在**。
 *
 * 混池前，回收站按裸 id 去重/移除，于是有两种丢数据方式：
 * ① 视频入站时被当成"已存在"静默丢弃，用户以为进了回收站，其实哪儿都没有；
 * ② 从回收站移除一条会连带删掉同号的另一条。
 * 这两条都有测试钉住，键改成 URI 之后才谈得上把视频并进整理池。
 */
@RunWith(RobolectricTestRunner::class)
class RecycleBinKeyIsolationTest {

    private lateinit var context: Context
    private lateinit var bin: RecycleBinManager

    private fun media(id: Long, video: Boolean, name: String) = ImageFile(
        id = id,
        uri = Uri.parse(
            if (video) "content://media/external/video/media/$id"
            else "content://media/external/images/media/$id"
        ),
        displayName = name,
        dateModified = 1_700_000_000_000L,
        size = 1000L,
        width = 1920,
        height = 1080,
        bucketDisplayName = "Camera",
        isVideo = video
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Application>()
        bin = RecycleBinManager(context)
        runBlocking { bin.clearRecycleBin() }
    }

    @Test
    fun sameIdPhotoAndVideoAreBothKept() = runBlocking {
        bin.addAllToRecycleBin(listOf(media(42, video = false, "IMG_42.jpg"), media(42, video = true, "VID_42.mp4")))

        val items = bin.loadRecycleBin()
        assertEquals("同号的照片与视频必须各占一条，不能被去重吃掉一个", 2, items.size)
        assertTrue(items.any { it.isVideo })
        assertTrue(items.any { !it.isVideo })
    }

    @Test
    fun removingOneDoesNotRemoveTheOther() = runBlocking {
        val photo = media(7, video = false, "IMG_7.jpg")
        val video = media(7, video = true, "VID_7.mp4")
        bin.addAllToRecycleBin(listOf(photo, video))

        bin.removeFromRecycleBin(video)

        val remaining = bin.loadRecycleBin()
        assertEquals(1, remaining.size)
        assertEquals("移除视频不能连带删掉同号照片", "IMG_7.jpg", remaining.first().displayName)
    }

    /** 回收站是 JSON 持久化的；不存 isVideo 的话，重启后视频会被当成照片，还原与彻底删除都会打到错的那张表。 */
    @Test
    fun videoFlagSurvivesPersistence() = runBlocking {
        bin.addToRecycleBin(media(99, video = true, "VID_99.mp4"))

        val reloaded = RecycleBinManager(context).loadRecycleBin()

        assertEquals(1, reloaded.size)
        assertTrue("重启后必须还认得它是视频", reloaded.first().isVideo)
    }

    /** 老数据没有 isVideo 字段，按照片读出 —— 与升级前的行为一致，不会凭空把照片当视频。 */
    @Test
    fun legacyEntriesWithoutTheFlagLoadAsPhotos() = runBlocking {
        java.io.File(context.filesDir, "recycle_bin.json").writeText(
            org.json.JSONArray()
                .put(
                    org.json.JSONObject()
                        .put("id", 5)
                        .put("uri", "content://media/external/images/media/5")
                        .put("displayName", "OLD.jpg")
                        .put("dateModified", 1_700_000_000_000L)
                        .put("size", 10L)
                        .put("width", 100)
                        .put("height", 100)
                        .put("bucketDisplayName", "Camera")
                        .put("deletedAt", 1L)
                )
                .toString()
        )

        val items = bin.loadRecycleBin()

        assertEquals(1, items.size)
        assertTrue(!items.first().isVideo)
    }
}
