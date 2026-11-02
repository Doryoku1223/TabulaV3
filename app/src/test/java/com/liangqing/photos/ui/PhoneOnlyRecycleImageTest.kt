package com.liangqing.photos.ui

import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.PhoneOnlyItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 手机独有 → 回收站记账条目的构造规则（r124 引入，r125 抽成纯函数）。
 * 相册名取段写反过一次（DCIM/Camera 取成了 DCIM），用单测钉住。
 * Uri.parse 需要安卓框架 —— 与项目其他触碰 Uri 的单测一致走 Robolectric。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneOnlyRecycleImageTest {

    private fun item(
        uri: String = "content://media/external/images/media/123",
        key: String = "IMG_1.jpg@2048",
        paths: List<String> = listOf("DCIM/Camera/"),
        mediaType: MediaType = MediaType.IMAGE,
        taken: Long? = 1700000000000L
    ) = PhoneOnlyItem(
        identity = Identity(key),
        uris = listOf(uri),
        relativePaths = paths,
        mediaType = mediaType,
        takenAtMillis = taken
    )

    @Test fun `相册名取路径最后一段`() {
        assertEquals("Camera", item(paths = listOf("DCIM/Camera/")).toRecycleImageFile()!!.bucketDisplayName)
    }

    @Test fun `单段路径整段就是相册名`() {
        assertEquals("Pictures", item(paths = listOf("Pictures/")).toRecycleImageFile()!!.bucketDisplayName)
    }

    @Test fun `无路径的项相册名为空`() {
        assertNull(item(paths = emptyList()).toRecycleImageFile()!!.bucketDisplayName)
    }

    @Test fun `显示名取身份键的文件名部分`() {
        assertEquals("IMG_1.jpg", item().toRecycleImageFile()!!.displayName)
    }

    @Test fun `URI 解不出数字id时返回null`() {
        assertNull(item(uri = "content://media/external/images/media/notanumber").toRecycleImageFile())
        assertNull(item(uri = "").toRecycleImageFile())
    }

    @Test fun `视频标记跟随媒体类型`() {
        assertEquals(true, item(mediaType = MediaType.VIDEO).toRecycleImageFile()!!.isVideo)
        assertEquals(false, item(mediaType = MediaType.IMAGE).toRecycleImageFile()!!.isVideo)
    }
}
