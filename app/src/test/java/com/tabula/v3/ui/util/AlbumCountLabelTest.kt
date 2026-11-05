package com.tabula.v3.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 图集页副标题的写法：混进视频之后不能再写「N 张照片」—— 数字里含视频，名词却说照片，
 * 用户会以为筛选错了。纯照片时保持原写法不变。
 */
class AlbumCountLabelTest {

    @Test
    fun photoOnlyKeepsTheOldWording() {
        assertEquals("7 张照片", AlbumCountLabel.summary(photos = 7, videos = 0))
    }

    @Test
    fun videoOnlySaysVideos() {
        assertEquals("3 个视频", AlbumCountLabel.summary(photos = 0, videos = 3))
    }

    @Test
    fun mixedReportsBothHalves() {
        assertEquals("2 张照片 · 2 个视频", AlbumCountLabel.summary(photos = 2, videos = 2))
    }

    @Test
    fun emptyAlbumStillReadsLikeAnEmptyAlbum() {
        assertEquals("0 张照片", AlbumCountLabel.summary(photos = 0, videos = 0))
    }

    @Test
    fun filteredCountUsesTheSameUnitAsTheBatch() {
        assertEquals("筛出 1 / 共 4 张", AlbumCountLabel.filtered(shown = 1, total = 4, photos = 4, videos = 0))
        assertEquals("筛出 1 / 共 4 项", AlbumCountLabel.filtered(shown = 1, total = 4, photos = 2, videos = 2))
    }
}
