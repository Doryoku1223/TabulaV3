package com.tabula.v3.ui.util

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 图集页副标题的写法：混进视频之后不能再写「N 张照片」—— 数字里含视频，名词却说照片，
 * 用户会以为筛选错了。纯照片时保持原写法不变。
 *
 * task: i18n-batch —— 文案已迁 `strings_i18n_tail4.xml`，本测试钉「选哪条键、用哪个数量取单复数、
 * 带几个参数」；中文原文由资源文件承载（成对性由 I18nResourceParityTest 守）。
 */
class AlbumCountLabelTest {

    @Test
    fun photoOnlyKeepsTheOldWording() {
        assertEquals(
            listOf(AlbumCountLabel.CountText(R.plurals.acnt_photos, 7, listOf(7))),
            AlbumCountLabel.summary(photos = 7, videos = 0)
        )
    }

    @Test
    fun videoOnlySaysVideos() {
        assertEquals(
            listOf(AlbumCountLabel.CountText(R.plurals.acnt_videos, 3, listOf(3))),
            AlbumCountLabel.summary(photos = 0, videos = 3)
        )
    }

    @Test
    fun mixedReportsBothHalves() {
        // 两段各自按自己的数量取单复数，调用点用「 · 」拼 —— 否则英文会出现「2 photos · 1 videos」。
        assertEquals(
            listOf(
                AlbumCountLabel.CountText(R.plurals.acnt_photos, 2, listOf(2)),
                AlbumCountLabel.CountText(R.plurals.acnt_videos, 2, listOf(2))
            ),
            AlbumCountLabel.summary(photos = 2, videos = 2)
        )
    }

    @Test
    fun emptyAlbumStillReadsLikeAnEmptyAlbum() {
        assertEquals(
            listOf(AlbumCountLabel.CountText(R.plurals.acnt_photos, 0, listOf(0))),
            AlbumCountLabel.summary(photos = 0, videos = 0)
        )
    }

    @Test
    fun filteredCountUsesTheSameUnitAsTheBatch() {
        // 单复数取「总数」而不是「筛出数」：10 张里筛出 1 张，英文该说 photos。
        assertEquals(
            AlbumCountLabel.CountText(R.plurals.acnt_filtered_photo, 4, listOf(1, 4)),
            AlbumCountLabel.filtered(shown = 1, total = 4, videos = 0)
        )
        assertEquals(
            AlbumCountLabel.CountText(R.plurals.acnt_filtered_item, 4, listOf(1, 4)),
            AlbumCountLabel.filtered(shown = 1, total = 4, videos = 2)
        )
    }
}
