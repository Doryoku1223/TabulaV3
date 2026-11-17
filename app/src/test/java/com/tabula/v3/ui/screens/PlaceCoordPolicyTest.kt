package com.tabula.v3.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r592 地点坐标缓存的命中规则。
 *
 * 用户报障「重新进入浏览器，地点解析还是会重新解析」的根因就在这里：
 * r591 只缓存「读到了坐标」的照片，于是九成没有 GPS 的照片（截图/微信图/导出图）
 * 每次进图集都要重读 64KB EXIF 头才能确认「确实没有」，缓存等于白做。
 *
 * 这几条钉死「确认无坐标也是一条有效结论」。
 */
class PlaceCoordPolicyTest {

    private fun row(hasCoord: Boolean, size: Long = 100L) = PlaceCoordRow(
        key = "content://media/external/images/media/1",
        latitude = if (hasCoord) 30.2741 else 0.0,
        longitude = if (hasCoord) 120.1551 else 0.0,
        sizeBytes = size,
        hasCoord = hasCoord
    )

    @Test fun `有坐标且大小没变即命中`() {
        assertTrue(PlaceCoordPolicy.isCacheHit(row(true), 100L))
    }

    @Test fun `确认无坐标同样算命中`() {
        // 关键一条：没有 GPS 的照片不能每次重读 EXIF
        assertTrue(PlaceCoordPolicy.isCacheHit(row(false), 100L))
    }

    @Test fun `文件大小变了即失效`() {
        assertFalse(PlaceCoordPolicy.isCacheHit(row(true), 200L))
        assertFalse(PlaceCoordPolicy.isCacheHit(row(false), 200L))
    }

    @Test fun `没有缓存行不算命中`() {
        assertFalse(PlaceCoordPolicy.isCacheHit(null, 100L))
    }

    @Test fun `命中且有坐标时取出坐标`() {
        assertEquals(30.2741 to 120.1551, PlaceCoordPolicy.coordOf(row(true)))
    }

    @Test fun `命中但确认无坐标时取不出坐标`() {
        assertNull(PlaceCoordPolicy.coordOf(row(false)))
    }
}
