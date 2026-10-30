package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 拖选命中：算错一格就会勾上不该动的照片，所以逐项钉住。
 * 参数取"3 列、内边距 12px、间距 8px、格子 100px"这种整数，方便手算。
 */
class DragSelectHitTestTest {

    private fun hit(x: Float, y: Float, firstIndex: Int = 0, offset: Float = 0f, count: Int = 100): Int? =
        DragSelectHitTest.indexAt(
            x = x, y = y,
            viewportWidth = 3 * 100f + 2 * 8f + 2 * 12f, // 340
            columns = 3,
            paddingPx = 12f,
            spacingPx = 8f,
            firstVisibleIndex = firstIndex,
            firstVisibleOffset = offset,
            itemCount = count
        )

    @Test
    fun firstCellIsIndexZero() {
        assertEquals(0, hit(62f, 62f))
    }

    @Test
    fun secondColumnIsIndexOne() {
        assertEquals(1, hit(170f, 62f))
    }

    @Test
    fun thirdColumnIsIndexTwo() {
        assertEquals(2, hit(280f, 62f))
    }

    @Test
    fun secondRowIsIndexThree() {
        assertEquals(3, hit(62f, 170f))
    }

    @Test
    fun gapBetweenCellsStillHitsNearest() {
        // 第 0 与第 1 格的缝隙（x≈112..120，中线 116）：拖选时不该"没反应"，按最近格算。
        assertEquals(0, hit(114f, 62f))
        assertEquals(1, hit(118f, 62f))
    }

    @Test
    fun outsidePaddingReturnsNull() {
        assertNull(hit(4f, 62f))
        assertNull(hit(62f, 4f))
    }

    @Test
    fun beyondItemCountReturnsNull() {
        assertNull(hit(62f, 62f, count = 0))
    }

    @Test
    fun scrolledGridAccountsForFirstVisibleIndex() {
        // 首项索引 30、滚出半格：y 落在一行内时索引要加上 30。
        assertEquals(30, hit(62f, 62f, firstIndex = 30, offset = 0f))
    }

    @Test
    fun scrollOffsetShiftsRows() {
        // 滚出 108px（恰好一格高 + 间距）后，y=62 仍落在第一可见行，即 30 + 3 = 33。
        assertEquals(33, hit(62f, 62f, firstIndex = 30, offset = 108f))
    }
}
