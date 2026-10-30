package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 捏合改列数：步子太大会"一下跳三档"，太小会"捏了没反应"。档位与边界逐条钉住。
 */
class GridZoomTest {

    @Test
    fun pinchOutMakesTilesBigger() {
        assertEquals(2, GridZoom.columnsAfter(3, 1.4f))
    }

    @Test
    fun pinchInMakesTilesSmaller() {
        assertEquals(4, GridZoom.columnsAfter(3, 0.7f))
    }

    @Test
    fun smallPinchKeepsTheSameGrid() {
        assertEquals(3, GridZoom.columnsAfter(3, 1.2f))
        assertEquals(3, GridZoom.columnsAfter(3, 0.9f))
    }

    @Test
    fun neverGoesBeyondTheEdges() {
        assertEquals(GridZoom.MAX_COLUMNS, GridZoom.columnsAfter(GridZoom.MAX_COLUMNS, 0.5f))
        assertEquals(GridZoom.MIN_COLUMNS, GridZoom.columnsAfter(GridZoom.MIN_COLUMNS, 2f))
    }

    @Test
    fun stepIsCrossedExactlyAtTheThreshold() {
        assertTrue(GridZoom.crossedStep(1.35f))
        assertTrue(GridZoom.crossedStep(1f / 1.35f))
        assertFalse(GridZoom.crossedStep(1.2f))
    }
}
