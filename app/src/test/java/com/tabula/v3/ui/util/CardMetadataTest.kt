package com.tabula.v3.ui.util

import android.location.Address
import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.CardPlaceResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class CardMetadataTest {

    private fun image(dateTaken: Long?, dateModified: Long = 1_600_000_000_000L): ImageFile = ImageFile(
        id = 1L,
        uri = Uri.parse("content://media/external/images/media/1"),
        displayName = "IMG_1.jpg",
        dateModified = dateModified,
        size = 3_500_000L,
        width = 4000,
        height = 3000,
        bucketDisplayName = "Camera",
        dateTaken = dateTaken
    )

    @Test
    fun captureMillisPrefersDateTaken() {
        assertEquals(1_700_000_000_000L, CardMetadata.captureMillis(image(dateTaken = 1_700_000_000_000L)))
    }

    /** 截图与转存文件 DATE_TAKEN 常为 NULL，必须退回落盘时间而不是显示 1970。 */
    @Test
    fun captureMillisFallsBackToModifiedWhenDateTakenMissing() {
        assertEquals(1_600_000_000_000L, CardMetadata.captureMillis(image(dateTaken = null)))
    }

    @Test
    fun dateTextIsStableForAFixedZoneAndLocale() {
        val text = CardMetadata.dateText(
            millis = 1_710_000_000_000L,
            locale = Locale.US,
            zone = TimeZone.getTimeZone("UTC")
        )

        assertEquals("2024-03-09 16:00", text)
    }

    @Test
    fun line1OmitsThePlaceWhenItIsMissingOrBlank() {
        assertEquals("2024-03-09 14:20", CardMetadata.line1("2024-03-09 14:20", null))
        assertEquals("2024-03-09 14:20", CardMetadata.line1("2024-03-09 14:20", "   "))
        assertEquals("2024-03-09 14:20", CardMetadata.line1("2024-03-09 14:20", ""))
        assertEquals(
            "2024-03-09 14:20 · 上海 徐汇",
            CardMetadata.line1("2024-03-09 14:20", "上海 徐汇")
        )
    }

    @Test
    fun line2OmitsAlbumWhenUnknownButAlwaysShowsSize() {
        assertEquals("Camera · 3.5 MB", CardMetadata.line2("Camera", 3_500_000L))
        assertEquals("3.5 MB", CardMetadata.line2(null, 3_500_000L))
        assertEquals("3.5 MB", CardMetadata.line2("   ", 3_500_000L))
    }

    @Test
    fun formatSizeCoversTheRangesPhotosActuallyLandIn() {
        assertEquals("512 B", CardMetadata.formatSize(512L))
        assertEquals("20 KB", CardMetadata.formatSize(20_480L))
        assertEquals("3.5 MB", CardMetadata.formatSize(3_500_000L))
        assertEquals("1.2 GB", CardMetadata.formatSize(1_200_000_000L))
    }

    private fun address(
        locality: String? = null,
        subLocality: String? = null,
        subAdminArea: String? = null,
        adminArea: String? = null
    ): Address = Address(Locale.CHINA).apply {
        locality?.let { setLocality(it) }
        subLocality?.let { setSubLocality(it) }
        subAdminArea?.let { setSubAdminArea(it) }
        adminArea?.let { setAdminArea(it) }
    }

    @Test
    fun placeLabelCombinesCityAndDistrict() {
        assertEquals("上海 徐汇区", CardPlaceResolver.labelOf(address(locality = "上海", subLocality = "徐汇区")))
    }

    /** 市辖区常没有 subLocality，退回区县而不是整个不显示。 */
    @Test
    fun placeLabelFallsBackThroughAdminLevels() {
        assertEquals("上海", CardPlaceResolver.labelOf(address(locality = "上海")))
        assertEquals("闵行区", CardPlaceResolver.labelOf(address(subAdminArea = "闵行区")))
        assertEquals("广东省", CardPlaceResolver.labelOf(address(adminArea = "广东省")))
    }

    @Test
    fun placeLabelDeduplicatesRepeatedAdminNames() {
        assertEquals("北京", CardPlaceResolver.labelOf(address(locality = "北京", subLocality = "北京")))
    }

    @Test
    fun placeLabelReturnsNullWhenNothingUsable() {
        assertNull(CardPlaceResolver.labelOf(null))
        assertNull(CardPlaceResolver.labelOf(address()))
        assertNull(CardPlaceResolver.labelOf(address(locality = "  ", subLocality = " ")))
    }

    /** 关掉地点开关后，缓存里已解析出的位置字符串必须能被清掉。 */
    @Test
    fun clearingThePlaceCacheDoesNotThrowAndIsIdempotent() {
        clearCardPlaceCache()
        clearCardPlaceCache()
    }

    /**
     * 平台调用可能抛 Error 而不是 Exception —— 没有地理编码后端的机型上 Geocoder 抛
     * ServiceConfigurationError（继承 Error），大 HEIC 读 EXIF 可能抛 OutOfMemoryError。
     * `catch (Exception)` 拦不住它们，异常会一路逃进 LaunchedEffect 协程把进程打死，
     * 表现就是"打开显示地点开关闪退"。这里把这道闸钉死。
     */
    @Test
    fun guardSwallowsErrorNotJustExceptionAndRecordsTheReason() {
        CardPlaceResolver.lastFailure = null

        val result = CardPlaceResolver.guarding("反查地名") {
            throw java.util.ServiceConfigurationError("No backend service found")
        }

        assertNull("Error 也必须被吞掉，不能让它逃到调用方", result)
        assertEquals(
            "失败原因要留下，界面才能告诉用户这台机器解析不了，而不是静默什么都不显示",
            "java.util.ServiceConfigurationError",
            CardPlaceResolver.lastFailure?.substringBefore(":")
        )
    }

    @Test
    fun guardStillSwallowsOrdinaryException() {
        CardPlaceResolver.lastFailure = null

        assertNull(CardPlaceResolver.guarding("读取 EXIF") { throw IllegalArgumentException("bad GPS latitude") })
        assertEquals("java.lang.IllegalArgumentException", CardPlaceResolver.lastFailure?.substringBefore(":"))
    }

    /**
     * 成功时**不能**把 `lastFailure` 清掉：`readGps` 会在块内写明"停在哪一步"
     * （媒体库空 / 头部没有 EXIF / GPS 全是 0），这里再清一次会把那条结论抹掉，
     * 界面就永远只显示笼统的"没有 GPS 坐标"。清理交给 `resolve()` 在开头做。
     */
    @Test
    fun guardReturnsTheValueAndKeepsTheDetailWrittenInsideTheBlock() {
        CardPlaceResolver.lastFailure = null

        assertEquals("ok", CardPlaceResolver.guarding("读取 EXIF GPS") {
            CardPlaceResolver.lastFailure = "文件头部 1024 KB 里没有 EXIF 段"
            "ok"
        })
        assertEquals("文件头部 1024 KB 里没有 EXIF 段", CardPlaceResolver.lastFailure)
    }

    /**
     * 真机崩溃根因：ConcurrentHashMap 不接受 null 值，而「这张照片没有 GPS」恰恰是最常见的
     * 返回结果，于是每张无 GPS 的照片都会 NPE。缓存必须能表达「查过了，但没有地名」。
     */
    @Test
    fun cacheStoresAnAbsentPlaceWithoutThrowing() {
        clearCardPlaceCache()

        CardPlaceCache.put("content://a/11", null)

        assertTrue(
            "必须记住「已查过、无地名」，否则每次重组都重新打开文件读 EXIF",
            CardPlaceCache.has("content://a/11")
        )
        assertNull(CardPlaceCache.get("content://a/11"))
    }

    @Test
    fun cacheDistinguishesNeverResolvedFromResolvedButEmpty() {
        clearCardPlaceCache()

        assertEquals(false, CardPlaceCache.has("content://a/1"))
        CardPlaceCache.put("content://a/1", null)
        assertEquals(true, CardPlaceCache.has("content://a/1"))

        CardPlaceCache.put("content://a/2", "上海 徐汇")
        assertEquals("上海 徐汇", CardPlaceCache.get("content://a/2"))
        assertEquals("「无地名」和「有地名」各占一格，都不能丢", 2, CardPlaceCache.size())
    }
}
