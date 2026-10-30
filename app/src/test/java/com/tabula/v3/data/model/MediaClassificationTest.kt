package com.tabula.v3.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 类型判定的纯函数层。
 *
 * 这里锁的是"哪些判断是可信的、哪些只是猜" —— 参考图那种九宫格类型筛选，
 * 把猜出来的和查出来的混在一起显示，用户就会拿着一个错的结果去删照片。
 */
class MediaClassificationTest {

    private fun signals(
        isVideo: Boolean = false,
        mime: String? = "image/jpeg",
        path: String = "DCIM/Camera",
        name: String = "IMG_1.jpg"
    ) = MediaSignals(isVideo = isVideo, mimeType = mime, relativePath = path, displayName = name)

    @Test
    fun photoAndVideoAreMutuallyExclusive() {
        assertTrue(MediaClassification.matches(signals(), MediaFilter.PHOTO))
        assertFalse(MediaClassification.matches(signals(), MediaFilter.VIDEO))
        assertTrue(MediaClassification.matches(signals(isVideo = true, mime = "video/mp4"), MediaFilter.VIDEO))
        assertFalse(MediaClassification.matches(signals(isVideo = true, mime = "video/mp4"), MediaFilter.PHOTO))
    }

    @Test
    fun gifAndRawComeFromTheMimeColumn() {
        assertTrue(MediaClassification.matches(signals(mime = "image/gif"), MediaFilter.GIF))
        assertFalse(MediaClassification.matches(signals(mime = "image/jpeg"), MediaFilter.GIF))
        assertTrue(MediaClassification.matches(signals(mime = "image/dng"), MediaFilter.RAW))
        assertTrue(MediaClassification.matches(signals(mime = "image/x-adobe-dng"), MediaFilter.RAW))
        // HEIC 也是 image/x- 开头，绝不能被当成 RAW
        assertFalse(MediaClassification.matches(signals(mime = "image/x-heic"), MediaFilter.RAW))
    }

    /** 截图/全景只能靠路径与前缀 —— 命中算数，没命中不能反过来说"不是"。 */
    @Test
    fun pathHintsMatchButNeverReprove() {
        assertTrue(MediaClassification.matches(signals(path = "Pictures/Screenshots", name = "x.png"), MediaFilter.SCREENSHOT))
        assertTrue(MediaClassification.matches(signals(path = "DCIM/Camera", name = "Screenshot_2024.jpg"), MediaFilter.SCREENSHOT))
        assertTrue(MediaClassification.matches(signals(path = "DCIM/Panorama", name = "x.jpg"), MediaFilter.PANORAMA))

        // 微信里转发的截图查不出来：这里"不匹配"是**未知**，界面必须说明可能不全，不能当排除依据
        assertFalse(MediaClassification.matches(signals(path = "Pictures/WeiXin", name = "mmexport1.jpg"), MediaFilter.SCREENSHOT))
    }

    /** 没扫过的东西一律不算实况 —— 宁可漏，也不要把普通照片混进"实况"里让人误删。 */
    @Test
    fun expensiveFiltersDefaultToUnknownNotFalsePositive() {
        val s = signals()
        assertTrue("查询期没有 XMP 信号，不能猜它是实况", !MediaClassification.matches(s, MediaFilter.LIVE))
        assertTrue(!MediaClassification.matches(s, MediaFilter.SCREEN_RECORDING))
    }

    @Test
    fun allFilterAdmitsEverythingIncludingVideos() {
        assertTrue(MediaClassification.matches(signals(), MediaFilter.ALL))
        assertTrue(MediaClassification.matches(signals(isVideo = true, mime = "video/mp4"), MediaFilter.ALL))
    }

    /** 只有实况与屏幕录制需要扫库；其余必须能在一次查询里定完，否则整理范围每次切换都要重扫全库。 */
    @Test
    fun onlyLiveAndScreenRecordingNeedTheScan() {
        listOf(
            MediaFilter.ALL, MediaFilter.PHOTO, MediaFilter.VIDEO,
            MediaFilter.GIF, MediaFilter.RAW, MediaFilter.SCREENSHOT, MediaFilter.PANORAMA
        ).forEach { assertTrue("$it 不该触发扫描", it.isCheap) }

        assertFalse(MediaFilter.LIVE.isCheap)
        assertFalse(MediaFilter.SCREEN_RECORDING.isCheap)
    }
}
