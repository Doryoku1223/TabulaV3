package com.tabula.v3.ui.components

import com.tabula.v3.R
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
 *
 * task: mediainfo-i18n —— 文案已进 `strings_mediainfo.xml`，模型只存资源键，
 * 所以断言改成钉「资源键 + 参数/数值」，不再依赖中文（纯 JVM 没有 Context）。
 * 真正要守的契约（哪一行该出现、值算得对不对、顺序对不对）一条都没放松。
 */
class MediaInfoBuildersTest {

    private val file = FileFacts(
        name = "IMG_20261030_100812.jpg",
        sizeBytes = 3_600_000,
        modifiedMillis = 1_790_000_000_000,
        mime = "image/jpeg",
        folder = "DCIM/Camera"
    )

    private fun labels(info: MediaInfo): List<Int> =
        info.sections.flatMap { section -> section.rows.map { it.labelRes } }

    private fun sectionTitles(info: MediaInfo): List<Int> = info.sections.map { it.titleRes }

    /** 值只可能是字面量或资源键：字面量取原文，资源键取 id。 */
    private fun textOf(value: InfoText): String = (value as InfoText.Literal).text

    private fun resOf(value: InfoText): Int = (value as InfoText.Res).resId

    @Test
    fun emptyExifStillProducesFileSectionOnly() {
        val info = MediaInfoBuilders.image(ExifSnapshot(), file)

        assertEquals(listOf(R.string.mi_section_file), sectionTitles(info))
        assertTrue(labels(info).contains(R.string.mi_label_size))
        assertTrue("不能凭空造出拍摄时间", labels(info).none { it == R.string.mi_label_taken_at })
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

        assertEquals(R.string.mi_section_shooting, info.sections.first().titleRes)
        val labels = labels(info)
        assertTrue(labels.contains(R.string.mi_label_camera))
        assertTrue(labels.contains(R.string.mi_label_aperture))
        assertTrue(labels.contains(R.string.mi_label_shutter))
        assertTrue(labels.contains(R.string.mi_label_iso))
        assertFalse("0 EV 是默认值，不该占一行", labels.contains(R.string.mi_label_exposure_comp))
    }

    @Test
    fun takenMillisFallbackIsNormalizedNotYear58847() {
        // r583 已知怪癖：repo 把已是毫秒的 DATE_TAKEN 再 ×1000。面板兜底必须过纠偏闸，
        // 否则缺 EXIF 时间的照片（截图/转存）在抽屉里显示成五万年。
        val ms = 1_794_890_292_000L
        val inflated = FileFacts(name = "shot.jpg", takenMillis = ms * 1000)
        val info = MediaInfoBuilders.image(ExifSnapshot(), inflated)
        val row = info.sections.first().rows.first { it.labelRes == R.string.mi_label_taken_at }
        assertEquals(MediaInfoBuilders.formatStamp(ms), textOf(row.value))

        val exifWins = MediaInfoBuilders.image(
            ExifSnapshot(dateTimeOriginal = 1_790_000_000_000),
            inflated
        )
        assertEquals(
            MediaInfoBuilders.formatStamp(1_790_000_000_000),
            textOf(exifWins.sections.first().rows.first { it.labelRes == R.string.mi_label_taken_at }.value)
        )
    }

    @Test
    fun focalLengthRowAppearsOnlyWhenPresent() {
        val info = MediaInfoBuilders.image(ExifSnapshot(focalLengthMm = 24.0), file)
        val row = info.sections.first().rows.first { it.labelRes == R.string.mi_label_focal_length }
        assertEquals("24 mm", textOf(row.value))
        assertTrue(row.mono)

        val decimal = MediaInfoBuilders.image(ExifSnapshot(focalLengthMm = 4.3), file)
        assertEquals(
            "4.3 mm",
            textOf(decimal.sections.first().rows.first { it.labelRes == R.string.mi_label_focal_length }.value)
        )

        assertFalse(labels(MediaInfoBuilders.image(ExifSnapshot(), file)).contains(R.string.mi_label_focal_length))
    }

    @Test
    fun coordinatesAreCopyableAndNeedBothAxes() {
        val withGps = MediaInfoBuilders.image(
            ExifSnapshot(latitude = 30.2741, longitude = 120.1551),
            file
        )
        val row = withGps.sections.last().rows.first { it.labelRes == R.string.mi_label_coordinates }
        assertTrue(row.copyable)
        assertEquals("30.2741, 120.1551", textOf(row.value))

        val onlyLat = MediaInfoBuilders.image(ExifSnapshot(latitude = 30.2741, longitude = null), file)
        assertFalse(labels(onlyLat).contains(R.string.mi_label_coordinates))
    }

    @Test
    fun zeroZeroCoordinatesAreNotAPlace() {
        val info = MediaInfoBuilders.image(ExifSnapshot(latitude = 0.0, longitude = 0.0), file)

        assertFalse(labels(info).contains(R.string.mi_label_coordinates))
    }

    @Test
    fun placeNameIsTheAccentRow() {
        val info = MediaInfoBuilders.image(
            ExifSnapshot(latitude = 30.2741, longitude = 120.1551),
            file,
            placeName = "杭州 拱墅区"
        )
        val place = info.sections.last().rows.first { it.labelRes == R.string.mi_label_place }
        assertTrue(place.accent)
        assertEquals("杭州 拱墅区", textOf(place.value))
    }

    @Test
    fun placeDisabledExplainsItselfInsteadOfShowingBareCoordinates() {
        val info = MediaInfoBuilders.image(
            ExifSnapshot(latitude = 30.2741, longitude = 120.1551),
            file,
            placeDisabled = true
        )

        val place = info.sections.last().rows.first { it.labelRes == R.string.mi_label_place }
        assertEquals(R.string.mi_place_disabled, resOf(place.value))
    }

    @Test
    fun summaryCarriesPixelsSizeAndFormatInOrder() {
        val info = MediaInfoBuilders.image(
            ExifSnapshot(width = 4032, height = 3024),
            file
        )

        assertEquals(
            listOf("4032 × 3024", "3.6 MB", "JPEG"),
            info.summary!!.map { textOf(it) }
        )
    }

    @Test
    fun videoSummaryNeverEndsUpEmpty() {
        val info = MediaInfoBuilders.video(
            VideoSnapshot(),
            FileFacts(name = "clip.mp4", mime = "video/mp4")
        )

        val parts = info.summary!!
        assertTrue("没尺寸时摘要要带「视频」", parts.contains(InfoText.Res(R.string.mi_section_video)))
        assertTrue("摘要要带格式", parts.any { it is InfoText.Literal && it.text == "MP4" })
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
        assertTrue(labels.contains(R.string.mi_label_duration))
        assertTrue(labels.contains(R.string.mi_label_frame_rate))
        assertTrue(labels.contains(R.string.mi_label_bitrate))
        assertTrue(labels.contains(R.string.mi_label_codec))
        val codec = textOf(info.sections.first().rows.first { it.labelRes == R.string.mi_label_codec }.value)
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
        assertEquals("3.6 MB", MediaInfoBuilders.formatBytes(3_600_000))
        assertEquals("1.61 GB", MediaInfoBuilders.formatBytes(1_610_612_736))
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
        assertEquals(R.string.mi_orientation_normal, MediaInfoBuilders.orientationLabel(1))
        assertEquals(R.string.mi_orientation_90, MediaInfoBuilders.orientationLabel(6))
        assertEquals(R.string.mi_orientation_270, MediaInfoBuilders.orientationLabel(8))
        // EXIF 2/4/3 都带镜像；3 是 180°，2/4 是 0° —— 别退化成同一个键。
        assertEquals(R.string.mi_orientation_mirrored_0, MediaInfoBuilders.orientationLabel(2))
        assertEquals(R.string.mi_orientation_mirrored_180, MediaInfoBuilders.orientationLabel(3))
    }

    @Test
    fun trimDecimalDropsTrailingZeros() {
        assertEquals("3.43", MediaInfoBuilders.trimDecimal(3.4289))
        assertEquals("12", MediaInfoBuilders.trimDecimal(12.0))
        assertEquals("1.5", MediaInfoBuilders.trimDecimal(1.5))
    }
}
