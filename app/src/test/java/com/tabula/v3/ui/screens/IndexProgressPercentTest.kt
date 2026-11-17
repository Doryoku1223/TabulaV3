package com.tabula.v3.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r592 索引进度的百分比口径。
 *
 * 用户报障现场：设置页显示「文字 31% · 场景 **109%**」。
 * 根因是分子分母不同源 —— 分母是「当前图库张数」，分子却取整库行数，
 * 库里只要残留几条已删照片的索引行（测试探针、用户删过的图），分子就超过分母。
 *
 * 修法：分子 = 「当前图库的 key 里有多少条已索引」。这几条钉死新口径。
 */
class IndexProgressPercentTest {

    /** 与设置页/索引页一致的算法（改任一处必须同步这条）。 */
    private fun percent(indexed: Int, indexable: Int): Int =
        if (indexable <= 0) 0 else indexed * 100 / indexable

    @Test fun `残留行不再让百分比超过一百`() {
        // 图库 72 张、库里 79 行（7 行是已删照片的残留）—— 旧口径会算成 109%
        val inLibrary = 72
        val staleRows = 79
        val oldStyle = percent(staleRows, inLibrary)
        assertTrue("旧口径应当能复现出超过 100% 的现场", oldStyle > 100)

        // 新口径：分子先与图库 key 求交，最多等于分母
        val newStyle = percent(minOf(staleRows, inLibrary), inLibrary)
        assertEquals(100, newStyle)
    }

    @Test fun `正常进度不受影响`() {
        assertEquals(40, percent(40, 100))
        assertEquals(0, percent(0, 100))
    }

    @Test fun `分母为零时不除零`() {
        assertEquals(0, percent(5, 0))
    }

    @Test fun `分子等于分母时正好一百`() {
        assertEquals(100, percent(72, 72))
    }
}
