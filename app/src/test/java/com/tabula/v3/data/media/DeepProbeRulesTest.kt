package com.tabula.v3.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 探针里唯一会错的部分就是这两条判定，所以单独钉住：
 * 读不到列时必须返回 null（不知道），不能返回 false（不是）—— 后者会让"实况"筛选把整个未扫的库判成空。
 */
class DeepProbeRulesTest {

    @Test
    fun noBurstColumnsMeansUnknownNotFalse() {
        assertNull(DeepProbeRules.liveFromBurstIds(burstId = null, photoBurstIds = null))
    }

    @Test
    fun blankBurstIdsMeanNotLive() {
        assertEquals(false, DeepProbeRules.liveFromBurstIds(burstId = "", photoBurstIds = "  "))
    }

    @Test
    fun eitherBurstColumnBeingPresentMeansLive() {
        assertEquals(true, DeepProbeRules.liveFromBurstIds(burstId = "abc", photoBurstIds = null))
        assertEquals(true, DeepProbeRules.liveFromBurstIds(burstId = null, photoBurstIds = "a,b"))
    }

    @Test
    fun screenRecorderOwnersAreDetected() {
        assertTrue(DeepProbeRules.screenRecordingFromOwner("com.miui.screenrecorder") == true)
        assertTrue(DeepProbeRules.screenRecordingFromOwner("com.oppo.screenrecorder") == true)
        assertTrue(DeepProbeRules.screenRecordingFromOwner("com.android.screen.capture") == true)
    }

    @Test
    fun ordinaryCameraOwnersAreNotScreenRecorders() {
        assertFalse(DeepProbeRules.screenRecordingFromOwner("com.google.android.GoogleCamera") == true)
        assertFalse(DeepProbeRules.screenRecordingFromOwner("com.android.camera") == true)
    }

    /** 没有归属应用信息时只能说"不知道"，不能猜成"不是"。 */
    @Test
    fun missingOwnerIsUnknown() {
        assertNull(DeepProbeRules.screenRecordingFromOwner(null))
        assertNull(DeepProbeRules.screenRecordingFromOwner(""))
    }

    @Test
    fun pathHintsAreUsedForBothKinds() {
        assertTrue(
            "Google 相机的动态照片固定叫 MVIMG_*",
            CheapFeatureHints.isLive(
                com.tabula.v3.data.model.MediaSignals(
                    isVideo = false,
                    mimeType = "image/jpeg",
                    relativePath = "DCIM/Camera/",
                    displayName = "MVIMG_20261008_090000.jpg"
                )
            )
        )
        assertTrue(
            CheapFeatureHints.isLive(
                com.tabula.v3.data.model.MediaSignals(
                    isVideo = false,
                    mimeType = "image/heic",
                    relativePath = "DCIM/MotionPhotos/",
                    displayName = "IMG_1.heic"
                )
            )
        )
        assertTrue(
            CheapFeatureHints.isScreenRecording(
                com.tabula.v3.data.model.MediaSignals(
                    isVideo = true,
                    mimeType = "video/mp4",
                    relativePath = "Movies/ScreenRecords/",
                    displayName = "rec.mp4"
                )
            )
        )
        assertFalse(
            CheapFeatureHints.isScreenRecording(
                com.tabula.v3.data.model.MediaSignals(
                    isVideo = true,
                    mimeType = "video/mp4",
                    relativePath = "DCIM/Camera/",
                    displayName = "VID_1.mp4"
                )
            )
        )
    }
}
