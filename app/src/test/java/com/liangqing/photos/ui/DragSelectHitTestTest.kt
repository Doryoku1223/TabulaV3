package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 拖选命中：算错一格就会勾上不该动的照片，所以逐项钉住。
 * 用的是"3 列、格子 100px、间距 8px、内边距 12px"这种整数布局，方便手算：
 * 第 0 格 [12,112]、第 1 格 [120,220]、第 2 格 [228,328]，第二行从 y=120 开始。
 */
class DragSelectHitTestTest {

    private val cells = listOf(
        CellBounds(0, left = 12f, top = 12f, right = 112f, bottom = 112f),
        CellBounds(1, left = 120f, top = 12f, right = 220f, bottom = 112f),
        CellBounds(2, left = 228f, top = 12f, right = 328f, bottom = 112f),
        CellBounds(3, left = 12f, top = 120f, right = 112f, bottom = 220f)
    )

    private fun hit(x: Float, y: Float, slack: Float = 5f): Int? =
        DragSelectHitTest.indexAt(x, y, cells, slack)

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
        // 第 0 与第 1 格的缝隙（x≈112..120）：拖选时不该"没反应"，按最近格算。
        assertEquals(0, hit(114f, 62f))
        assertEquals(1, hit(118f, 62f))
    }

    @Test
    fun outsidePaddingReturnsNull() {
        // 内边距里（离最近格子 8px）已经超出容差，宁可不动也不能猜。
        assertNull(hit(4f, 62f))
        assertNull(hit(62f, 4f))
    }

    @Test
    fun draggedPastTheLastItemReturnsNull() {
        // 手指拖到最后一格下方很远时，不能一直勾着最后一格。
        assertNull(hit(62f, 400f))
    }

    @Test
    fun edgeOfCellCountsAsHit() {
        assertEquals(0, hit(112f, 112f))
    }

    @Test
    fun zeroSlackStillHitsInsideCellsButNotGaps() {
        assertEquals(0, hit(62f, 62f, slack = 0f))
        assertNull(hit(116f, 62f, slack = 0f))
    }

    @Test
    fun emptyGridNeverSelects() {
        assertNull(DragSelectHitTest.indexAt(62f, 62f, emptyList(), slackPx = 5f))
    }
}
