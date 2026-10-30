package com.tabula.v3.ui.util

import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 现网真机照片暴露的两件事：
 * 1. 部分厂商把 DATE_TAKEN 写成**微秒**，直接格式化会显示成「56742-12-31」；
 * 2. 截图/转存文件的 DATE_TAKEN 为空，必须退回 DATE_MODIFIED。
 */
@RunWith(RobolectricTestRunner::class)
class CardMetadataTimeTest {

    private val now = 1_761_000_000_000L // 2025-10 左右

    @Test
    fun millisecondsAreLeftAlone() {
        val ms = 1_728_000_000_000L
        assertEquals(ms, CardMetadata.plausibleMillis(ms, now))
    }

    @Test
    fun microsecondsAreScaledDown() {
        val micros = 1_728_000_000_000_000L
        assertEquals(1_728_000_000_000L, CardMetadata.plausibleMillis(micros, now))
    }

    @Test
    fun secondsAreScaledUp() {
        val seconds = 1_728_000_000L
        assertEquals(1_728_000_000_000L, CardMetadata.plausibleMillis(seconds, now))
    }

    @Test
    fun futureTimestampsAreNotShown() {
        val future = now + 365L * 24 * 60 * 60 * 1000
        // 未来值一概不接受：宁可显示原值也不要把 56742 年当成拍摄时间
        assertEquals(future, CardMetadata.plausibleMillis(future, now))
        assertEquals(true, CardMetadata.plausibleMillis(future, now) > now + 24L * 60 * 60 * 1000)
    }

    @Test
    fun zeroAndGarbagePassThrough() {
        assertEquals(0L, CardMetadata.plausibleMillis(0L, now))
        assertEquals(-5L, CardMetadata.plausibleMillis(-5L, now))
    }

    @Test
    fun realPhotoWithMicrosecondTakenGetsASaneYear() {
        val image = ImageFile(
            id = 1,
            uri = android.net.Uri.parse("content://media/external/images/media/1"),
            displayName = "MVIMG_1.jpg",
            dateModified = 1_728_000_000_000L,
            size = 1L,
            width = 1,
            height = 1,
            bucketDisplayName = "Camera",
            dateTaken = 1_728_000_000_000_000L
        )
        val text = CardMetadata.dateText(CardMetadata.captureMillis(image))
        assertEquals(true, text.startsWith("2024-"))
    }
}
