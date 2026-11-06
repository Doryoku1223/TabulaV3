package com.tabula.v3.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r235：字号放大档的算术。这些数字要能解释"为什么这一档挂在这里、别处不挂"。
 */
class FontScalePolicyTest {

    @Test
    fun compactStartsAboveDefaultLargeSetting() {
        assertFalse(FontScalePolicy.isCompact(1.0f))
        assertFalse("1.15 是系统「大」档，默认排布还能容", FontScalePolicy.isCompact(1.15f))
        assertTrue(FontScalePolicy.isCompact(1.3f))
    }

    /** 与 r230 的实测口径一致：11sp 在 1.0× 下约 14.9dp。 */
    @Test
    fun textHeightUsesCjkLineSpacing() {
        assertEquals(14.85f, FontScalePolicy.textHeightDp(11f, 1.0f), 0.01f)
        assertEquals(19.3f, FontScalePolicy.textHeightDp(11f, 1.3f), 0.05f)
    }

    /**
     * 日格那一行在 1.3× 下必须仍留在封面之下：
     * 格高 58 − 贴底 3 − 文字高 > 封面 30，留出的间隙就是"不再压图"的余量。
     */
    @Test
    fun dayCellCountLineStillClearsCoverAtMaxScale() {
        val cellHeight = 58f
        val bottomPadding = 3f
        val coverHeight = 30f
        val lineTop = cellHeight - bottomPadding - FontScalePolicy.textHeightDp(11f, 1.3f)
        assertTrue("1.3× 下张数行顶边 $lineTop 必须高于封面底边 $coverHeight", lineTop > coverHeight)
    }

    @Test
    fun unitIsDroppedOnlyInCompactMode() {
        assertFalse(FontScalePolicy.dropCountUnit(1.0f))
        assertTrue(FontScalePolicy.dropCountUnit(1.3f))
    }
}
