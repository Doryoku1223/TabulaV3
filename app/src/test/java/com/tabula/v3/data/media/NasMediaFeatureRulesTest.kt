package com.tabula.v3.data.media

import com.liangqing.photos.nas.MotionPhotoTail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NAS 侧「实况 / 屏幕录制」判定的两条规则表：
 * 一半来自命名（零流量，实测这份 NAS 有 10183 张 `MVIMG_*`），
 * 一半留给内容探针（没测过时**必须**是 null，不能当成"不是"）。
 */
class NasMediaFeatureRulesTest {

    private val dcim = "/sata11/网盘备份/手机/diting/diting相册备份/DCIM/2025-07"

    // ===== 命名命中：零流量那一半 =====

    @Test
    fun googleMotionPhotoPrefixIsLiveWithoutAnyProbe() {
        assertTrue(NasMediaFeatureRules.live(dcim, "MVIMG_20250712_123456.jpg", contentVerdict = null) == true)
    }

    @Test
    fun motionPhotosDirectoryCountsAsLive() {
        assertTrue(
            NasMediaFeatureRules.live("/store/MotionPhotos/2024", "IMG_0012.jpg", contentVerdict = null) == true
        )
    }

    /** 命名说是就是：探针后到也不能翻案（同一条文件不该有两个结论）。 */
    @Test
    fun nameHitBeatsANegativeContentVerdict() {
        assertTrue(NasMediaFeatureRules.live(dcim, "MVIMG_20250712_123456.jpg", contentVerdict = false) == true)
    }

    // ===== 三态：不知道 ≠ 不是 =====

    @Test
    fun unprobedJpegIsUnknownNotFalse() {
        assertNull(NasMediaFeatureRules.live(dcim, "IMG_20250712_123456.jpg", contentVerdict = null))
    }

    @Test
    fun contentVerdictDecidesAnUnprobedLookingJpeg() {
        assertEquals(true, NasMediaFeatureRules.live(dcim, "IMG_1.jpg", contentVerdict = true))
        assertEquals(false, NasMediaFeatureRules.live(dcim, "IMG_1.jpg", contentVerdict = false))
    }

    /** png / 视频不可能"带内嵌视频的静态图"，这一档可以直接否掉，省下无谓的下载。 */
    @Test
    fun nonImageFormatsAreDefinitelyNotLive() {
        assertEquals(false, NasMediaFeatureRules.live(dcim, "scan.png", contentVerdict = null))
        assertEquals(false, NasMediaFeatureRules.live(dcim, "clip.mp4", contentVerdict = null))
    }

    // ===== 屏幕录制：远端没有归属应用列 =====

    @Test
    fun screenRecordingOnlyClaimsWhatNamingSupports() {
        assertTrue(NasMediaFeatureRules.screenRecording("/DCIM", "screenrecord_20250712.mp4") == true)
        assertTrue(NasMediaFeatureRules.screenRecording("/DCIM/录屏", "1.mp4") == true)
        // 认不出来时说"不知道"，不说"不是"
        assertNull(NasMediaFeatureRules.screenRecording("/DCIM", "VID_20250712_120000.mp4"))
    }

    // ===== 探针该不该跑 =====

    @Test
    fun probeGateKeepsSmallFilesAndVideosOut() {
        assertTrue(NasMediaFeatureRules.worthProbing("IMG_1.jpg", 2_000_000L))
        assertFalse(NasMediaFeatureRules.worthProbing("IMG_1.jpg", 500_000L))
        assertFalse(NasMediaFeatureRules.worthProbing("clip.mp4", 8_000_000L))
        assertFalse(NasMediaFeatureRules.worthProbing("IMG_1.jpg", null))
    }

    // ===== 尾部探针：喂合成字节 =====

    private fun jpegTail(): ByteArray {
        // 一段"正常 JPEG 的尾巴"：熵编码字节 + EOI，没有任何容器头
        val body = ByteArray(64) { (it * 31 % 251).toByte() }
        return body + byteArrayOf((-1).toByte(), (-39).toByte())
    }

    private fun mp4Header(brand: String): ByteArray =
        byteArrayOf(0, 0, 0, 24) + "ftyp".toByteArray() + brand.toByteArray() + ByteArray(8)

    @Test
    fun plainJpegTailHasNoVideo() {
        assertFalse(MotionPhotoTail.hasEmbeddedVideo(jpegTail()))
        assertFalse(MotionPhotoTail.hasEmbeddedVideo(ByteArray(0)))
    }

    @Test
    fun appendedMp4IsDetected() {
        val tail = jpegTail() + mp4Header("isom") + ByteArray(128)
        assertTrue(MotionPhotoTail.hasEmbeddedVideo(tail))
    }

    @Test
    fun quickTimeBrandAlsoCounts() {
        assertTrue(MotionPhotoTail.hasEmbeddedVideo(jpegTail() + mp4Header("qt  ")))
    }

    /** 认 brand：不是看到 ftyp 就说是视频，免得把别的容器/巧合字节当实况。 */
    @Test
    fun ftypWithAnUnknownBrandIsNotEnough() {
        assertFalse(MotionPhotoTail.hasEmbeddedVideo(jpegTail() + mp4Header("zzzz")))
    }

    @Test
    fun xmpMicroVideoMarkerIsEnough() {
        val withMarker = "<x:xmpmeta><Item:description:MicroVideo>1234</MicroVideo></x:xmpmeta>".toByteArray()
        assertTrue(MotionPhotoTail.hasEmbeddedVideo(jpegTail() + withMarker))
    }

    // ===== Range 窗口 =====

    @Test
    fun tailWindowTakesOnlyTheLastChunk() {
        assertEquals(3_000_000L - MotionPhotoTail.TAIL_BYTES to MotionPhotoTail.TAIL_BYTES.toLong(),
            MotionPhotoTail.tailWindow(3_000_000L))
        assertEquals(0L to 1_000L, MotionPhotoTail.tailWindow(1_000L))
        // 大小未知就别盲拉
        assertNull(MotionPhotoTail.tailWindow(null))
        assertNull(MotionPhotoTail.tailWindow(0L))
    }
}
