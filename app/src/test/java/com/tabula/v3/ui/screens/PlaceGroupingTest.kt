package com.tabula.v3.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * r590 按地点分组的纯逻辑：坐标格桶 + 桶标签兜底。
 * 桶粒度 0.05°（约 5km）：同一地点拍的照片落同一桶，每桶只反查一个代表点，
 * 把几千张照片的 Geocoder 调用压到几十次。
 */
class PlaceGroupingTest {

    @Test fun `相近坐标落同一桶`() {
        assertEquals(
            PlaceGrouping.bucketKey(30.761, 104.131),
            PlaceGrouping.bucketKey(30.769, 104.139)
        )
    }

    @Test fun `跨格边界落不同桶`() {
        assertNotEquals(
            PlaceGrouping.bucketKey(30.76, 104.13),
            PlaceGrouping.bucketKey(30.80, 104.13)
        )
    }

    @Test fun `无坐标归未知地点`() {
        assertEquals(GalleryGrouping.UNKNOWN_PLACE, PlaceGrouping.labelFor(null, emptyMap()))
    }

    @Test fun `命中桶标签用地名`() {
        val coord = 30.7659 to 104.1342
        val labels = mapOf(PlaceGrouping.bucketKey(coord.first, coord.second) to "成都市 金牛区")
        assertEquals("成都市 金牛区", PlaceGrouping.labelFor(coord, labels))
    }

    @Test fun `桶标签缺失退回坐标不空手`() {
        val coord = 30.7659 to 104.1342
        assertEquals("30.7659, 104.1342", PlaceGrouping.labelFor(coord, emptyMap()))
    }
}