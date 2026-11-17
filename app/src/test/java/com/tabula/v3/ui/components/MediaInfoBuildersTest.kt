package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 信息面板的拼装规则。全是纯函数，不需要 Robolectric。
 *
 * 最要紧的一条：**空字段不能变成"未知"**。EXIF 缺项太常见（截图、转存、NAS 旧文件都缺），
 * 一排"未知"会让用户以为应用读坏了。
 */
class MediaInfoBuildersTest {

    private val file = FileFacts(
        name = "IMG_20261030_100812.jpg",
        sizeBytes = 3_600_000,
        modifiedMillis = 1_790_000_000_000,
        mime = "image/jpeg",
        folder = "DCIM/Camera"
    )

    private fun labels(info: MediaInfo): List<String> =
        info.sections.flatMap { section -> section.rows.map { it.label } }

    @Test
    fun emptyExifStillProducesFileSectionOnly() {
        val info = MediaInfoBuilders.image(ExifSnapshot(), file)

        assertEquals(listOf("文件"), info.sections.map { it.title })
        assertTrue(labels(info).contains("大小"))
        assertTrue("不能凭空造出拍摄时间", labels(info).none { it == "拍摄时间" })
    }

    @Test
    fun cameraLabelDropsTheDuplicatedVendorPrefix() {
        assertEquals("Xiaomi 23127PN0CC", MediaInfoBuilders.cameraLabel("Xiaomi", "Xiaomi 23127PN0CC"))
        assertEquals("Apple", MediaInfoBuilders.cameraLabel("Apple", null))
        assertEquals("iPhone 15 Pro", MediaInfoBuilders.cameraLabel(null, "iPhone 15 Pro"))
        assertNull(MediaInfoBuilders.cameraLabel(null, null))
        assertNull(MediaInfoBuilders.cameraLabel("  ", " "))
    }

    @Test
    fun shootingRowsAppearOnlyWhenPresent() {
        val exif = ExifSnapshot(
            dateTimeOriginal = 1_790_000_000_000,
            make = "Xiaomi",
            model = "23127PN0CC",
            fNumber = 1.68f,
            exposureSeconds = 1.0 / 640,
            iso = 50,
            exposureBias = 0f
        )
        val info = MediaInfoBuilders.image(exif, file)

        assertEquals("拍摄", info.sections.first().title)
        val labels = labels(info)
        assertTrue(labels.contains("相机"))
        assertTrue(labels.contains("光圈"))
        assertTrue(labels.contains("快门"))
        assertTrue(labels.contains("ISO"))
        assertFalse("0 EV 是默认值，不该占一行", labels.contains("曝光补偿"))
    }

    @Test
    fun takenMillisFallbackIsNormalizedNotYear58847() {
        // r583 已知怪癖：repo 把已是毫秒的 DATE_TAKEN 再 ×1000。面板兜底必须过纠偏闸，
        // 否则缺 EXIF 时间的照片（截图/转存）在抽屉里显示成五万年。
        val ms = 1_794_890_292_000L
        val inflated = FileFacts(name = "shot.jpg", takenMillis = ms * 1000)
        val info = MediaInfoBuilders.image(ExifSnapshot(), inflated)
        val row = info.sections.first().rows.first { it.label == "拍摄时间" }
        assertEquals(MediaInfoBuilders.formatStamp(ms), row.value)

        val exifWins = MediaInfoBuilders.image(
            ExifSnapshot(dateTimeOriginal = 1_790_000_000_000),
            inflated
        )
        assertEquals(
            MediaInfoBuilders.formatStamp(1_790_000_000_000),
            exifWins.sections.first().rows.first { it.label == "拍摄时间" }.value
        )
    }

    @Test
    fun focalLengthRowAppearsOnlyWhenPresent() {
        val info = MediaInfoBuilders.image(ExifSnapshot(focalLengthMm = 24.0), file)
        val row = info.sections.first().rows.first { it.label == "焦距" }
        assertEquals("24 mm", row.value)
        assertTrue(row.mono)

        val decimal = MediaInfoBuilders.image(ExifSnapshot(focalLengthMm = 4.3), file)
        assertEquals("4.3 mm", decimal.sections.first().rows.first { it.label == "焦距" }.value)

        assertFalse(labels(MediaInfoBuilders.image(ExifSnapshot(), file)).contains("焦距"))
    }

    @Test
    fun coordinatesAreCopyableAndNeedBothAxes() {
        val withGps = MediaInfoBuilders.image(
            ExifSnapshot(latitude = 30.2741, longitude = 120.1551),
            file
        )
        val row = withGps.sections.last().rows.first { it.label == "坐标" }
        assertTrue(row.copyable)
        assertEquals("30.2741, 120.1551", row.value)

        val onlyLat = MediaInfoBuilders.image(ExifSnapshot(latitude = 30.2741, longitude = null), file)
        assertFalse(labels(onlyLat).contains("坐标"))
    }

    @Test
    fun zeroZeroCoordinatesAreNotAPlace() {
        val info = MediaInfoBuilders.image(ExifSnapshot(latitude = 0.0, longitude = 0.0), file)

        assertFalse(labels(info).contains("坐标"))
    }

    @Test
    fun placeNameIsTheAccentRow() {
        val info = MediaInfoBuilders.image(
            ExifSnapshot(latitude = 30.2741, longitude = 120.1551),
            file,
            placeName = "杭州 拱墅区"
        )
        val place = info.sections.last().rows.first { it.label == "地名" }
        assertTrue(place.accent)
    }

    @Test
    fun summaryCarriesPixelsSizeAndFormat() {
        val info = MediaInfoBuilders.image(
            ExifSnapshot(width = 4032, height = 3024),
            file
        )

        assertEquals("4032 × 3024 · 3.43 MB · JPEG", info.summary)
    }

    @Test
    fun videoSummaryNeverEndsUpEmpty() {
        val info = MediaInfoBuilders.video(
            VideoSnapshot(),
            FileFacts(name = "clip.mp4", mime = "video/mp4")
        )

        assertTrue(info.summary!!.contains("视频"))
        assertTrue(info.summary!!.contains("MP4"))
    }

    @Test
    fun videoRowsIncludeDurationFrameRateAndBitrate() {
        val info = MediaInfoBuilders.video(
            VideoSnapshot(
                width = 1920,
                height = 1080,
                durationMillis = 31_000,
                bitrateBps = 8_200_000,
                frameRate = 29.97f,
                mime = "video/hevc"
            ),
            FileFacts(name = "clip.mp4", sizeBytes = 32_000_000)
        )

        val labels = labels(info)
        assertTrue(labels.contains("时长"))
        assertTrue(labels.contains("帧率"))
        assertTrue(labels.contains("码率"))
        assertTrue(labels.contains("编码"))
        val codec = info.sections.first().rows.first { it.label == "编码" }.value
        assertEquals("H.265 / HEVC", codec)
    }

    // ---------- 格式化 ----------

    @Test
    fun durationSwitchesToHoursOnlyWhenNeeded() {
        assertEquals("00:31", MediaInfoBuilders.formatDuration(31_000))
        assertEquals("1:02:03", MediaInfoBuilders.formatDuration(3_723_000))
        assertNull(MediaInfoBuilders.formatDuration(null))
        assertNull(MediaInfoBuilders.formatDuration(-1))
    }

    @Test
    fun bytesUseReadableUnits() {
        assertEquals("512 B", MediaInfoBuilders.formatBytes(512))
        assertEquals("3.43 MB", MediaInfoBuilders.formatBytes(3_600_000))
        assertEquals("1.5 GB", MediaInfoBuilders.formatBytes(1_610_612_736))
        assertNull(MediaInfoBuilders.formatBytes(null))
    }

    @Test
    fun shutterAndApertureReadLikeACamera() {
        assertEquals("ƒ/1.68", MediaInfoBuilders.formatFNumber(1.68f))
        assertEquals("1/640 s", MediaInfoBuilders.formatShutter(1.0 / 640))
        assertEquals("2 s", MediaInfoBuilders.formatShutter(2.0))
        assertEquals("+1 EV", MediaInfoBuilders.formatEv(1f))
        assertEquals("-0.5 EV", MediaInfoBuilders.formatEv(-0.5f))
    }

    @Test
    fun timestampsRejectZeroAndNegative() {
        assertNull(MediaInfoBuilders.formatStamp(0))
        assertNull(MediaInfoBuilders.formatStamp(null))
        assertTrue(MediaInfoBuilders.formatStamp(1_790_000_000_000)!!.startsWith("2026-"))
    }

    @Test
    fun orientationLabelsMatchExifValues() {
        assertEquals("正常", MediaInfoBuilders.orientationLabel(1))
        assertEquals("旋转 90°", MediaInfoBuilders.orientationLabel(6))
        assertEquals("旋转 270°", MediaInfoBuilders.orientationLabel(8))
    }

    @Test
    fun trimDecimalDropsTrailingZeros() {
        assertEquals("3.43", MediaInfoBuilders.trimDecimal(3.4289))
        assertEquals("12", MediaInfoBuilders.trimDecimal(12.0))
        assertEquals("1.5", MediaInfoBuilders.trimDecimal(1.5))
    }
}
